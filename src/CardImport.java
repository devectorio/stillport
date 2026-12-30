package dev.stillport;

import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.media.ExifInterface;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.*;

/** Optional recovery when the camera itself only serves a reduced JPEG over
 * Wi-Fi. Grant lasts for the picker selection. No tree or card write access. */
final class CardImport {
    static final int PICK=354;
    static void help(Home h){
        Home.Sheet s=h.new Sheet("Recover from card",
            "Use this if your camera keeps sending smaller copies. Auto Transfer stays on.\n\n"+
            "Connect a USB-C card reader with the Lumix card. In Files, open the card’s DCIM folder and select the original JPEGs. You can select several at once.\n\n"+
            "Only matches for pending photos are saved. The card stays untouched. Keep the reader connected until the check finishes.");
        s.add("Choose original JPEGs",true,()->{
            try{
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("image/jpeg").putExtra(Intent.EXTRA_LOCAL_ONLY,true)
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                h.a.startActivityForResult(pick,PICK);
            }catch(ActivityNotFoundException unavailable){h.toast("Android Files is unavailable.");}
        });
        s.add("Cancel",false,()->{});s.show();
    }
    static void picked(Home h,int result,Intent data){
        if(result!=Activity.RESULT_OK||data==null)return;
        Set<Uri> files=new LinkedHashSet<>();
        if(data.getData()!=null)files.add(data.getData());
        ClipData batch=data.getClipData();
        if(batch!=null)for(int i=0;i<batch.getItemCount();i++){
            Uri u=batch.getItemAt(i).getUri();
            if(u!=null)files.add(u);
        }
        if(files.isEmpty())return;
        Home.Sheet s=h.new Sheet("Check "+files.size()+(files.size()==1?" JPEG?":" JPEGs?"),
            "Stillport compares the Lumix file number, capture time and byte length with the missing originals. Exact matches go to Pictures/Lumix without changes. Unmatched files are skipped.");
        s.add("Recover matching originals",true,()->run(h,files));s.add("Cancel",false,()->{});s.show();
    }
    static void run(Home h,Set<Uri> files){
        Main a=h.a;
        Home.Sheet progress=h.new Sheet("Checking card","Keep this screen open and the reader connected.");
        android.widget.TextView label=a.label(progress.body,"",16,Main.mint,12);
        java.util.concurrent.atomic.AtomicBoolean stop=new java.util.concurrent.atomic.AtomicBoolean();
        progress.dialog.setCancelable(false);
        android.widget.Button cancel=a.button(progress.body,"Stop after this photo",false,()->stop.set(true));
        progress.show();
        a.worker.execute(()->{
            Album album=new Album(a);
            int done=0,skipped=0,errors=0;
            for(Uri u:files){
                if(Thread.currentThread().isInterrupted()||stop.get()||album.missingOriginals()==0)break;
                int current=done+skipped+errors+1;
                a.ui.post(()->{label.setText("Photo "+current+" of "+files.size());cancel.setEnabled(!stop.get());});
                try{if(recover(album,u))done++;else skipped++;}catch(Exception e){errors++;}
            }
            if(done>0)album.prefs.edit().putLong("lastTime",System.currentTimeMillis()).putString("last",done+" from card")
                .putString("newGps",album.gpsReport()).apply();
            int left=album.missingOriginals();
            boolean needsTags=album.jpegSaved>album.tagged;
            String outcome=done==0?"No new originals":done==1?"1 original saved":done+" originals saved";
            String detail=(done>0?album.gpsReport()+"\n\n":"")+
                (left==0?"All known originals are on the phone.":left+" still pending. Keep the originals on the card.")+
                (skipped>0?"\n"+skipped+" did not match a pending photo.":"")+
                (errors>0?"\n"+errors+" could not be verified.":"");
            a.ui.post(()->{
                if(a.isDestroyed()||a.isFinishing())return;
                progress.dialog.dismiss();h.refresh();
                Home.Sheet finished=h.new Sheet(outcome,detail);
                if(needsTags)finished.add("Review missing GPS",false,()->GpsReview.start(h));
                finished.add("Done",true,()->{});finished.show();
            });
        });
    }
    static Camera offline(){
        return new Camera("",url->{throw new IOException();});
    }
    static boolean recover(Album a,Uri u)throws Exception{
        if(!ContentResolver.SCHEME_CONTENT.equals(u.getScheme()))return false;
        String name;long length;
        try(Cursor row=a.db.query(u,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){
            if(row==null||!row.moveToFirst())throw new IOException();
            name=row.getString(0);length=row.getLong(1);
        }
        if(CardOriginal.number(name)==null||length<128||length>268435456)return false;
        Camera cam=offline();cam.framing=new Jpeg();
        File file=File.createTempFile("card-",".part",a.cache);
        try{
            try(InputStream in=a.db.openInputStream(u);FileOutputStream out=new FileOutputStream(file)){
                if(in==null)throw new IOException();
                byte[] data=new byte[65536];int n;
                while((n=in.read(data))!=-1){
                    if(Thread.currentThread().isInterrupted()||n==0||cam.received+n>length)throw new IOException();
                    cam.framing.accept(data,n);out.write(data,0,n);cam.received+=n;
                }
                out.getFD().sync();
            }
            if(cam.received!=length||file.length()!=length)throw new IOException();
            cam.framing.finish(cam.received,length);
            ExifInterface x=new ExifInterface(file);
            Set<String> ids=CardOriginal.identities(name,length,x.getAttribute("DateTimeOriginal"),
                x.getAttribute("OffsetTimeOriginal"),x.getAttribute("Make"),x.getAttribute("Model"));
            String key=null;
            for(String identity:ids){
                String candidate=a.key(identity);
                if(!a.prefs.contains("missing32."+candidate))continue;
                if(key!=null)return false;
                key=candidate;
            }
            if(key==null)return false;
            Camera.Photo p=new Camera.Photo();p.name=name;p.size=length;
            if(a.skip(key,p))return false;
            Album.checkJpeg(file,cam);
            if(Thread.currentThread().isInterrupted()||!a.prefs.contains("missing32."+key))return false;
            a.publish(key,p,cam,file,false);
            return true;
        }finally{file.delete();}
    }
}
