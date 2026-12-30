package dev.stillport;
import java.util.*;
import java.io.*;
import org.w3c.dom.*;

final class ShotQueue {
    interface Store {
        boolean published(Camera.Photo p)throws Exception;
        default boolean removed(Camera.Photo p)throws Exception{return false;}
        default boolean pending(Camera.Photo p)throws Exception{return false;}
        void publish(Camera.Photo p)throws Exception;
    }
    volatile long sequence;
    volatile boolean closed;
    long handled,watched=-1;
    int leftOff;
    String directory;
    String detail="Queue unopened";
    boolean conflict,retried,localOnly,checkedGallery;
    static final class OriginalMissing extends IOException{
        OriginalMissing(IOException error){super(error);}
    }
    void publishOriginal(Camera c,Store store,Camera.Photo p,long event)throws Exception{
        p.full.nativeCopy=!p.raw&&"CAM_ORG".equals(p.kind);
        // Learn only from a validated 206 on this exact camera session.
        p.full.retry=c.rangeWorked&&!c.rangeRefused&&!p.full.noRange;
        try{store.publish(p);if(p.full.retry&&c.downloadStatus==206)c.rangeWorked=true;return;}
        catch(IOException problem){
            if(!"CAM_ORG".equals(p.kind)||p.raw||c.downloadStatus==403||c.downloadStatus==401)throw problem;
            boolean reduced="Validate original".equals(c.stage)&&
                ("smaller JPEG than listed".equals(c.issue)||"converted representation".equals(c.issue)||
                 "different dimensions than listed".equals(c.issue));
            if(!reduced&&!p.full.retry)throw problem;
            if(!reduced&&!(c.downloadStatus==416||"invalid byte range".equals(c.issue)))throw problem;
        }
        // A queue entry can disappear after the first GET. Keep its authorized URL
        // only in memory. No guessed paths, no gallery switch and no range assembly.
        String before=" • first response "+c.downloadStatus+" / "+c.received+" bytes"+c.sizeHint();
        // A complete smaller JPEG whose own server header names that smaller
        // length is an intentional rendition. No range can restore those pixels.
        if(!p.full.retry&&c.received>0&&c.received<p.size&&c.offered==c.received&&
            "smaller JPEG than listed".equals(c.issue)){
            c.alternate=" • camera supplied smaller file";throw new OriginalMissing(new IOException());
        }
        // An unsatisfiable range is evidence about this server session.
        // Do not wait, retry the same URL, or issue a 416 for every other shot.
        if(c.rangeRefused&&!p.full.retry&&(!c.passiveImport||c.lookups>=4)){
            c.alternate=before+" • range already declined";throw new OriginalMissing(new IOException());
        }
        retried=true;
        if(!c.rangeRefused)Recovery.delay(c,850);
        if(closed||sequence!=event)throw new InterruptedIOException();
        if(store.published(p)||store.removed(p))return;
        if(c.passiveImport){
            // A fresh single-item URL, if available, costs no extra media download.
            boolean alternate=c.alternateOriginal(p);
            before+=" • metadata "+c.resourceCheck;
            if(!alternate&&!p.full.retry&&(p.full.noRange||c.rangeRefused)){
                c.alternate=before;throw new OriginalMissing(new IOException());
            }
            if(!Recovery.ready(c))throw new Camera.LeftPlayback();
        }
        if(closed||sequence!=event)throw new InterruptedIOException();
        if(p.full.retry)c.rangeWorked=false;
        p.full.retry=!p.full.retry&&!p.full.noRange&&!c.rangeRefused;
        try{store.publish(p);if(p.full.retry&&c.downloadStatus==206)c.rangeWorked=true;}
        catch(IOException error){
            if(c.downloadStatus==401||c.downloadStatus==403||c.denied(c.state)||error instanceof Camera.LeftPlayback)throw error;
            throw new OriginalMissing(error);
        }finally{c.alternate=before;}
    }
    static String directory(Element root)throws IOException{
        if(root==null)throw new IOException();
        NodeList info=root.getElementsByTagNameNS("*","autouploaddirinfo");
        if(info.getLength()!=1)throw new IOException();
        Element e=(Element)info.item(0);
        for(String name:new String[]{"autouploaddirlist","dir","dir"}){
            Element next=null;
            for(Node n=e.getFirstChild();n!=null;n=n.getNextSibling())
                if(n instanceof Element&&name.equals(n.getLocalName())){
                    if(next!=null&&!name.equals("dir"))throw new IOException();
                    next=(Element)n;
                    if(e.getLocalName().equals("autouploaddirlist"))break;
                }
            if(next==null)throw new IOException();
            e=next;
        }
        String id=e.getAttribute("object_id");
        if(!id.matches("[A-Za-z0-9_-]{1,80}")||id.equals("0")||id.equalsIgnoreCase("dir_id_mark_list"))throw new IOException();
        return id;
    }
    Map<String,Camera.Photo> snapshot(Camera c)throws Exception{
        c.stage="Auto Transfer count";
        Element response=Camera.parse(c.text("/cam.cgi?mode=get_content_info&value="+directory,null)).getDocumentElement();
        String result=Camera.safe(Camera.field(response,"result").replace('-','_'));
        String value=Camera.field(response,"total_content_number");
        int hint=value.matches("[0-9]{1,8}")?Integer.parseInt(value):-1;
        detail="Queue count "+result+" • "+(hint<0?"absent":hint);
        // Only the camera-selected transfer directory. No root browse or mode change.
        if(!result.matches("ok|err_param|err_non_support|err_unsupported")){
            if(c.denied(result))c.stage="Session lost";
            throw new IOException();
        }
        if(!result.equals("ok"))hint=-1;
        Map<String,Camera.Photo> files=new LinkedHashMap<>();
        int total=-1;
        do{
            c.check();
            c.stage="Auto Transfer directory browse";
            int offset=files.size(),limit=total<0?50:Math.min(50,total-offset);
            Element page;
            try{page=c.browse(offset,limit,false,directory);}
            catch(Camera.BrowseFailure failure){
                detail+=" • "+failure.summary;
                if(failure.http==401||failure.http==403||c.denied(failure.summary))c.stage="Session lost";
                throw failure;
            }
            int count=Integer.parseInt(Camera.field(page,"NumberReturned"));
            int matches=Integer.parseInt(Camera.field(page,"TotalMatches"));
            if(total<0){
                total=matches;
                detail+=" • directory "+total+" • returned "+count;
                if(hint>0&&hint!=total)conflict=true;
            }
            if(total==0&&count==0&&hint<=0)return files;
            if(total<1||total>10000||matches!=total||count<1||count>limit||offset+count>total)throw new IOException();
            c.stage="Auto Transfer original selection";
            c.originals(page,count,offset,false,files,true);
        }while(files.size()<total);
        return files;
    }
    // A manual check never confirms camera delivery on behalf of a BLE event.
    String backfill(Camera c,Store store,long event,boolean manual)throws Exception{
        return backfill(c,store,event,manual,false);
    }
    String backfill(Camera c,Store store,long event,boolean manual,boolean previouslyReduced)throws Exception{
        return backfill(c,store,event,manual,previouslyReduced,false);
    }
    String backfill(Camera c,Store store,long event,boolean manual,boolean previouslyReduced,boolean sizeTest)throws Exception{
        checkedGallery=false;detail="Checking queue";
        boolean gallery=false;
        if(manual){
            boolean ready=Recovery.ready(c);
            if(c.denied(c.state)||!"ok".equals(c.state)||c.shooting||!"off".equals(c.sd))throw new IOException();
            gallery=ready&&Recovery.idleTwice(c,1200);
            if(!gallery&&!c.mode.equalsIgnoreCase("rec"))throw new IOException();
        }
        if(sizeTest&&(!gallery||previouslyReduced))throw new Camera.LeftPlayback();
        int saved=0,checked=0,failed=0,keptOut=0;
        try{
            Collection<Camera.Photo> photos;
            if(gallery){
                c.passiveImport=true;
                c.items=c.jpeg=c.raw=0;
                detail="Full card";
                c.lookups=0;
                List<Camera.Photo> priority=new ArrayList<>(),rest=new ArrayList<>();
                // The direct path's Playback initialization, on the SAME native
                // connection, only after two idle play observations and one final
                // getstate at the command boundary. Never switch out of rec.
                boolean initialize=previouslyReduced&&c.registered&&!c.existing&&"off".equals(c.playResult)
                    &&!c.shooting&&Signals.idle(c.model,c.mode,c.sd);
                if(closed||sequence!=event)throw new InterruptedIOException();
                if(initialize)detail+=" • idle Playback initialization";
                for(Camera.Photo file:c.list(false,initialize,()->!closed&&sequence==event)){
                    c.check();
                    if(sequence!=event||closed)throw new InterruptedIOException();
                    (store.pending(file)?priority:rest).add(file);
                }
                detail+=" • "+priority.size()+" previously pending";
                // A size trial never downloads unrelated files. Stop after
                // the first unresolved original if it is still reduced.
                if(!sizeTest)priority.addAll(rest);
                photos=priority;
                checkedGallery=true;
            }else photos=snapshot(c).values();
            if(!gallery&&photos.isEmpty())return "No queued photos • full card not checked";
            for(Camera.Photo p:photos){
                c.check();
                if(sequence!=event||closed)throw new InterruptedIOException();
                if(!store.published(p)){
                    if(store.removed(p)){checked++;keptOut++;continue;}
                    if(gallery&&!Recovery.ready(c))throw new Camera.LeftPlayback();
                    try{
                        if(sizeTest){
                            if(closed||sequence!=event)throw new InterruptedIOException();
                            p.full.nativeCopy=true;
                            p.full.retry=false;
                            store.publish(p);
                        }else publishOriginal(c,store,p,event);
                    }
                    catch(IOException error){
                        c.check();
                        if((!gallery&&!(error instanceof OriginalMissing))||c.status==401||c.status==403||c.denied(c.state)||c.stage.equals("Session lost")||error instanceof Camera.LeftPlayback)throw error;
                        if(!(error instanceof OriginalMissing)&&!("Validate original".equals(c.stage)||"Decode check".equals(c.stage)))throw error;
                        if(++failed<=2)detail+=" • item "+(p.index+1)+" • "+c.stats();
                        checked++;
                        if(sizeTest||failed>=8)break;
                        continue;
                    }
                    if(!store.published(p))throw new IOException();
                    saved++;
                }
                checked++;
            }
            return (sizeTest?"Size test":gallery?"Card":"Transfer queue")+" • "+checked+" checked • "+saved+" new"+
                (keptOut>0?" • "+keptOut+" left off phone":"")+
                (failed>0?" • "+failed+" invalid • "+(photos.size()-checked)+" unchecked":"");
        }finally{c.passiveImport=false;}
    }
    // One BLE event may expose a stream of single-entry pages. Bound work per
    // service turn, retain no URLs across turns, and never receipt a moving page.
    static final int SLICE=12;
    boolean more;
    int advanced;
    private long streamEvent=Long.MIN_VALUE;
    private final Set<String> seen=new HashSet<>();

    void receive(Camera c,Store store,long event)throws Exception{
        leftOff=0;more=retried=localOnly=conflict=false;detail="Queue count requested";
        if(event!=streamEvent){streamEvent=event;seen.clear();}
        advanced=0;
        Map<String,Camera.Photo> batch=snapshot(c);
        if(batch.isEmpty()){c.stage="Queue not populated";throw new IOException();}
        while(true){
            if(closed||sequence!=event)return;
            boolean wrote=false;
            OriginalMissing missing=null;
            int failures=0;
            for(Camera.Photo p:batch.values()){
                c.check();
                if(closed||sequence!=event)return;
                if(!store.published(p)){
                    if(store.removed(p)){leftOff++;continue;}
                    try{publishOriginal(c,store,p,event);wrote=true;}
                    catch(OriginalMissing problem){
                        if(missing==null){missing=problem;detail+=" • unresolved "+c.stats();}
                        if(++failures==8)break;
                    }
                }
            }
            c.check();
            if(missing!=null)throw missing;
            if(leftOff>0){detail+=" • "+leftOff+" left off phone";return;}
            if(closed||sequence!=event)return;
            Map<String,Camera.Photo> next=snapshot(c);
            c.check();
            if(closed||sequence!=event)return;
            if(conflict){c.stage="Queue totals changed";throw new IOException();}
            // A fetch alone is not proof of publication. Reopen the local file
            // through the ledger before following a replacement or issuing a receipt.
            for(Camera.Photo p:batch.values())if(!store.published(p)){
                c.stage="Verify phone copy";throw new IOException();
            }
            if(closed||sequence!=event)return;
            if(next.isEmpty()){localOnly=true;return;}
            if(batch.keySet().equals(next.keySet())){
                c.stage="Auto Transfer confirmation";
                c.check();
                if(closed||sequence!=event)return;
                if(!"ok".equals(c.cmd("notify&type=transfer&value=ok&value2="+directory)))throw new IOException();
                return;
            }
            c.stage="Queue changed";
            if(!wrote||batch.size()!=1||next.size()!=1)throw new IOException();
            seen.add(batch.keySet().iterator().next());
            if(seen.contains(next.keySet().iterator().next())||seen.size()>=10000){
                c.stage="Queue did not advance";throw new IOException();
            }
            if(++advanced>=SLICE){more=true;return;}
            batch=next;
        }
    }
}
