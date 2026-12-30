package dev.stillport;

import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.SystemClock;
import android.widget.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import static dev.stillport.Main.*;

/** An explicit foreground review on the authenticated Auto Transfer link.
 * A review never authorizes future restores. No card changes are implemented. */
final class CardReview {
    final Home h;
    final Main a;
    final Album album;
    final List<Entry> removed=new ArrayList<>(), phone=new ArrayList<>();
    int other;
    volatile boolean cancelled;
    static final int PAGE=10;
    static final class Entry {
        final String identity, label;
        final long bytes;
        Entry(Camera.Photo p){
            identity=p.identity();
            label=ImportHistory.number(p.name)+"     "+ImportHistory.stamp(p.date);
            bytes=p.size;
        }
    }
    final int generation;
    CardReview(Home h){this.h=h;a=h.a;album=new Album(a);generation=h.cardGeneration;}
    void show(Home.Sheet sheet){
        if(!foreground())return;
        h.cardResult=sheet.dialog;
        sheet.dialog.setOnDismissListener(d->{if(h.cardResult==d)h.cardResult=null;});
        sheet.show();
    }
    static void open(Home h){
        Home.Sheet s=h.new Sheet("Memory card",
            "Once imported, photos stay off your phone if you remove them. Restore individual photos here, or verify phone copies before clearing space on the camera.\n\nLeave Auto Transfer on and press Playback. Stillport never deletes card files.");
        Link l=Link.live;
        if(l!=null&&l.shots&&!l.pair&&!l.restore){
            s.add("Review card",true,()->new CardReview(h).start());
        }else s.add("Set up Auto Transfer",true,h::transferHelp);
        s.add("Done",false,()->{});s.show();
    }
    boolean foreground(){return h.cardGeneration==generation&&a.visible&&!a.isDestroyed()&&!a.isFinishing()&&!cancelled;}
    boolean available(){
        Transfer t=Transfer.live;Link l=Link.live;
        return Home.idle(t)&&t.running&&!t.ending&&t.linked&&t.bleLost26==0&&l!=null&&l.shots&&l.eligible
            &&t.shots==l.queue&&!t.shots.closed&&t.shots.sequence==t.shots.handled&&t.cam!=null;
    }
    void start(){
        if(available()){run(null,false);return;}
        Link l=Link.live;
        if(l!=null&&l.shots&&l.eligible&&l.requestedShot&&!l.launched)l.expediteShot();
        Home.Sheet s=h.new Sheet("Waiting for your Lumix","Keep this screen open and the camera in Playback. Review starts when the camera connects and any current transfer finishes.");
        s.add("Cancel",false,()->cancelled=true);
        s.dialog.setOnCancelListener(d->cancelled=true);
        show(s);
        long end=SystemClock.elapsedRealtime()+90000;
        a.ui.post(new Runnable(){
            public void run(){
                if(!foreground()||!s.dialog.isShowing()){s.dialog.dismiss();return;}
                if(available()){s.dialog.dismiss();runReview();return;}
                if(SystemClock.elapsedRealtime()>=end){
                    s.dialog.dismiss();h.toast("Waiting stopped. Check Auto Transfer and try again.");return;
                }
                a.ui.postDelayed(this,600);
            }
        });
    }
    void runReview(){run(null,false);}
    void problem(String message){
        Home.Sheet s=h.new Sheet("Review paused",message+"\n\nYour card is unchanged. Completed saves stay on the phone.");
        s.add("Review again",true,()->new CardReview(h).start());
        s.add("Done",false,()->{});show(s);
    }
    void run(List<Entry> chosen,boolean restore){
        if(!foreground())return;
        if(!available()){problem("The camera connection changed.");return;}
        Transfer t=Transfer.live;
        ShotQueue q=t.shots;Camera c=t.cam;
        CardAudit audit=new CardAudit(c,q,()->foreground()&&!t.ending&&!t.routeLost&&t.bleLost26==0);
        String title=chosen==null?"Reading memory card":restore?"Restoring originals":"Verifying phone copies";
        Home.Sheet wait=h.new Sheet(title,"Keep the camera in Playback. A new shot pauses this review.");
        TextView phase=a.label(wait.body,"Checking the camera…",15,mint,16);
        wait.add("Cancel",false,()->cancelled=true);
        wait.dialog.setOnCancelListener(d->cancelled=true);
        show(wait);
        t.receiving=true;t.holdForSession();
        t.update("●   MEMORY CARD",title,"Keep the camera in Playback.");
        Transfer.worker.execute(()->{
            List<Entry> passed=new ArrayList<>();
            String issue="";
            boolean passive=c.passiveImport;
            c.passiveImport=true;
            try{
                Map<String,Camera.Photo> list=audit.read();
                if(chosen==null){
                    other=Math.max(0,c.items-list.size());
                    for(Camera.Photo p:list.values()){
                        audit.guard();
                        String k=album.key(p.identity());
                        if(album.done(k,p))phone.add(new Entry(p));
                        else if(album.removed(k))removed.add(new Entry(p));
                        else other++;
                    }
                    Comparator<Entry> latest=(x,y)->y.label.substring(8).compareTo(x.label.substring(8));
                    phone.sort(latest);removed.sort(latest);
                }else{
                    // Never use a prior URL, a list position or a filename alone.
                    int i=0;
                    for(Entry e:chosen){
                        audit.guard();
                        String step=(++i)+" of "+chosen.size()+"    ·    "+e.label.substring(0,8);
                        a.ui.post(()->phase.setText(step));
                        Camera.Photo p=list.get(e.identity);
                        if(p==null)continue;
                        String k=album.key(e.identity);
                        if(restore){
                            if(album.done(k,p)||!album.removed(k))continue;
                            audit.idle();
                            p.full.nativeCopy=true;
                            album.save(k,p,c,(bytes,total)->audit.guard(),true,audit::current);
                            if(!album.done(k,p))throw new IOException();
                            album.prefs.edit().putString("last","Original restored").putLong("lastTime",System.currentTimeMillis())
                                    .putString("newGps",album.gpsReport()).putLong("success18",System.currentTimeMillis()).apply();
                        }else if(!verified(audit,k,p))continue;
                        passed.add(e);
                    }
                    if(!restore){
                        // Exclude items trashed or moved while another item was being read.
                        for(Iterator<Entry> it=passed.iterator();it.hasNext();){
                            Entry e=it.next();Camera.Photo p=list.get(e.identity);
                            if(!album.done(album.key(e.identity),p))it.remove();
                        }
                    }
                }
                audit.guard();
            }catch(Camera.LeftPlayback e){issue="Press Playback on your Lumix and wait for the card to finish writing.";}
             catch(InterruptedIOException e){issue="The camera or transfer changed. Wait for a steady connection.";}
             catch(Exception e){issue="Couldn’t verify the full original. Check the connection and the camera’s send size.";}
            finally{c.passiveImport=passive;}
            final String message=issue;
            a.ui.post(()->{
                if(!a.isDestroyed())wait.dialog.dismiss();
                boolean same=t==Transfer.live&&t.running&&t.shots==q&&t.cam==c&&!t.ending;
                if(same){
                    t.receiving=false;t.releaseSession();
                    if("Session lost".equals(c.stage)||c.status==401||c.status==403)
                        t.end("Session ended","Check camera authorization.");
                    else if(q.sequence!=q.handled)t.pump();
                    else{
                        t.update("●   AUTO TRANSFER","Ready for photos","Card unchanged. Auto Transfer is on.");
                        if(Link.live!=null&&Link.live.checkQueued())t.checkBacklog(true);
                    }
                }
                if(!foreground())return;
                if(!message.isEmpty()||!same||!audit.current()){
                    problem(message.isEmpty()?"The camera connection changed.":message);return;
                }
                if(chosen==null)overview();else results(passed,chosen.size(),restore);
            });
        });
    }
    boolean verified(CardAudit audit,String k,Camera.Photo p)throws Exception{
        if(!album.done(k,p))return false;
        String path=album.prefs.getString(k,"");
        if(path.isEmpty())return false;
        String proof=album.prefs.getString("proof38."+k,"");
        long bytes=album.prefs.getLong("len."+k,-1);
        if(bytes<128||bytes>268435456||proof.isEmpty()&&bytes!=p.size)return false;
        if(proof.isEmpty()){
            String fingerprint=audit.originalDigest(p);
            proof="exact:"+fingerprint;
        }
        MessageDigest local=MessageDigest.getInstance("SHA-256");
        Jpeg jpeg=new Jpeg();
        long total=0;
        try(InputStream in=album.db.openInputStream(Uri.parse(path))){
            if(in==null)return false;
            byte[] data=new byte[65536];int n;
            while((n=in.read(data))>0){
                audit.guard();
                if((total+=n)>bytes)return false;
                local.update(data,0,n);jpeg.accept(data,n);
            }
            jpeg.finish(total,bytes);
        }catch(FileNotFoundException|SecurityException e){return false;}
        String encoded=Base64.getEncoder().encodeToString(local.digest());
        if(total!=bytes||!p.full.matches(jpeg.width,jpeg.height)||!CardAudit.proofMatches(proof,encoded,total,p.size))return false;
        if(!path.equals(album.prefs.getString(k,""))||!album.done(k,p))return false;
        if(!album.prefs.contains("proof38."+k))album.prefs.edit().putString("proof38."+k,proof).apply();
        return true;
    }
    void overview(){
        Home.Sheet s=h.new Sheet("Memory card",phone.size()+" on this phone   ·   "+removed.size()+" removed\n"+
            (other==0?"":other+" other or unverified items left on the card.\n")+
            "\nRestore only the originals you choose. For cleanup, check the phone files first. No Google Photos access is required.");
        if(!removed.isEmpty())s.add("Restore removed photos",true,()->choose(removed,0,true));
        if(!phone.isEmpty())s.add("Review for cleanup",removed.isEmpty(),()->choose(phone,0,false));
        s.add("Done",false,()->{});show(s);
    }
    void choose(List<Entry> group,int start,boolean restore){
        int end=Math.min(start+PAGE,group.size());
        Home.Sheet s=h.new Sheet(restore?"Restore from camera":"Check before cleanup",
            (start+1)+"–"+end+" of "+group.size()+"   ·   Camera number and time\n\n"+
            (restore?"Choose the originals to save again. This creates new phone copies. Any copies in Trash stay there.":
            "Select individual JPEGs. Stillport checks each full-size phone file. Older imports may need to be read again over Wi-Fi. Nothing is deleted."));
        List<Entry> selection=new ArrayList<>();
        List<CheckBox> boxes=new ArrayList<>();
        Button go=a.button(s.body,"Select photos",true,()->{
            if(selection.isEmpty())return;
            s.dialog.dismiss();
            if(restore)confirm(new ArrayList<>(selection));else run(new ArrayList<>(selection),false);
        });
        s.body.removeView(go);go.setEnabled(false);go.setAlpha(.5f);
        if(!restore&&end-start>1)a.button(s.body,"Select this page",false,()->{for(CheckBox box:boxes)box.setChecked(true);});
        for(int i=start;i<end;i++){
            Entry e=group.get(i);
            CheckBox box=a.add(s.body,new CheckBox(a),4,android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            box.setMinHeight(h.dp(49));box.setTextSize(15);box.setTextColor(white);
            box.setButtonTintList(ColorStateList.valueOf(mint));boxes.add(box);
            box.setText(e.label);
            box.setOnCheckedChangeListener((b,yes)->{
                if(yes)selection.add(e);else selection.remove(e);
                go.setEnabled(!selection.isEmpty());go.setAlpha(selection.isEmpty()?.5f:1);
                go.setText(selection.isEmpty()?"Select photos":(restore?"Restore ":"Verify ")+selection.size()+" selected");
            });
            h.divider(s.body);
        }
        s.body.addView(go);
        if(end<group.size())s.add("Next photos",false,()->choose(group,end,restore));
        if(start>0)s.add("Previous photos",false,()->choose(group,start-PAGE,restore));
        s.add("Back",false,this::overview);show(s);
    }
    void confirm(List<Entry> selected){
        Home.Sheet s=h.new Sheet(selected.size()==1?"Restore this original?":"Restore "+selected.size()+" originals?",
            "Stillport will save these photos to Pictures/Lumix once. Google Photos may back them up again. Everything else you removed will stay off the phone.");
        s.add("Restore once",true,()->run(selected,true));
        s.add("Cancel",false,this::overview);show(s);
    }
    void results(List<Entry> passed,int count,boolean restore){
        String summary=passed.isEmpty()?"No selected files passed the check. Keep them on the card.":restore?"Saved to Pictures/Lumix. Other removed photos stay off the phone.":
                "Verified full-size copies in Pictures/Lumix at the time of this check. Cloud backup is unknown.";
        if(!passed.isEmpty()&&passed.size()!=count)summary+="\n\n"+(count-passed.size())+" unavailable or changed. Keep those on the card.";
        Home.Sheet s=h.new Sheet(passed.size()+" of "+count+(restore?" restored":" verified"),summary);
        long size=0;
        for(Entry e:passed){size+=e.bytes;a.label(s.body,e.label,15,mint,9);}
        if(!passed.isEmpty()&&!restore){
            a.label(s.body,String.format(Locale.ROOT,"%.1f MB of JPEGs",size/1e6),14,gray,12);
            a.label(s.body,"On the camera, match each number and time in Playback. Use Delete Multi only for the matching single JPEGs. Skip groups, RAW pairs and anything uncertain. Never use Delete All.",15,white,14);
            a.label(s.body,"Deleting from the card may leave your phone as the only copy. Stillport never deletes photos.",14,amber,10);
        }
        s.add("Done",true,()->{});show(s);
    }
}
