package dev.stillport;

import android.content.ContentUris;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.util.Size;
import android.widget.*;
import java.io.*;
import java.text.DateFormat;
import java.util.*;
import static android.provider.MediaStore.MediaColumns.*;

/** Android 14+. A user selects one previously published Stillport photo, then
 * separately confirms. No automatic exports, imports, phone scans or uploads. */
final class PhoneHdr {
    static final String FOLDER="Pictures/Lumix HDR/";
    static final String[] COLUMNS={_ID,DISPLAY_NAME,DATE_TAKEN,WIDTH,HEIGHT,SIZE,GENERATION_MODIFIED,RELATIVE_PATH};
    static final String WHERE=OWNER_PACKAGE_NAME+"=? AND ("+RELATIVE_PATH+"=? OR "+RELATIVE_PATH+"=?) AND "+
        IS_TRASHED+"=0 AND "+IS_PENDING+"=0 AND "+MIME_TYPE+"=?";
    final Home h;final Main a;final Album db;
    final List<Entry> photos=new ArrayList<>();
    final String[] filter;
    PhoneHdr(Home h){
        this.h=h;a=h.a;db=a.album;
        filter=new String[]{db.owner,"Pictures/Lumix/",GpsRepair.OUT,"image/jpeg"};
    }
    static final class Entry{
        final String key,name;final Uri uri;final int w,h;final long when,size,generation;
        Entry(String k,Uri u,Cursor row){
            key=k;uri=u;name=row.getString(1);when=row.getLong(2);w=row.getInt(3);h=row.getInt(4);
            size=row.getLong(5);generation=row.getLong(6);
        }
        String caption(){
            return name+"\n"+(when>0?DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.MEDIUM).format(new Date(when))+"  ·  ":"")+w+" × "+h;
        }
        boolean same(Entry item){
            return generation==item.generation&&size==item.size&&name.equals(item.name)&&
                w==item.w&&h==item.h&&when==item.when;
        }
    }
    void start(){
        if(Build.VERSION.SDK_INT<34)return;
        Home.Sheet sheet=h.new Sheet("Ultra HDR copy","Make bright areas stand out on HDR displays. Choose a full-size JPEG with highlights and shadows. Clipped detail can’t be recovered.\n\nYour original stays untouched. Copies go to Pictures/Lumix HDR.");
        sheet.add("Choose photo",true,this::list);sheet.add("Cancel",false,()->{});sheet.show();
    }
    boolean active(Home.Sheet s){return a.visible&&!a.isFinishing()&&!a.isDestroyed()&&s.dialog.isShowing();}
    void list(){
        Home.Sheet wait=h.new Sheet("Your photos","Finding full-size Stillport imports on this phone…");
        wait.show();
        a.worker.execute(()->{
            boolean failed=false;
            try{
                Map<String,String> index=new HashMap<>();
                for(Map.Entry<String,?> e:db.prefs.getAll().entrySet()){
                    if(e.getValue() instanceof String&&((String)e.getValue()).startsWith(db.images.toString()+"/")&&
                      (db.prefs.contains("len."+e.getKey())||e.getKey().startsWith("gpsCopy35.")))
                        index.put((String)e.getValue(),e.getKey());
                }
                try(Cursor rows=db.db.query(db.images,COLUMNS,WHERE,filter,DATE_TAKEN+" DESC, "+_ID+" DESC")){
                    if(rows==null)throw new IOException();
                    while(rows.moveToNext()){
                        Uri u=ContentUris.withAppendedId(db.images,rows.getLong(0));
                        String key=index.get(u.toString());
                        if(key==null||rows.isNull(1)||rows.isNull(6))continue;
                        Entry e=new Entry(key,u,rows);
                        if(e.w>0&&e.h>0&&(long)e.w*e.h<=50000000&&e.size>=128&&e.size<=134217728&&
                           e.size==db.prefs.getLong(key.startsWith("gpsCopy35.")?"gpsSize35."+key.substring(10):"len."+key,-1))
                            photos.add(e);
                    }
                }
            }catch(Exception skip){failed=true;}
            boolean problem=failed;
            a.ui.post(()->{
                if(!active(wait)){wait.dialog.dismiss();return;}
                wait.dialog.dismiss();
                if(problem||photos.isEmpty()){h.toast(problem?"Couldn’t read this album":"Import an original JPEG first.");return;}
                page(0);
            });
        });
    }
    void page(int first){
        int end=Math.min(photos.size(),first+5);
        Home.Sheet s=h.new Sheet("Choose a photo","On this phone   ·   "+(first+1)+"–"+end+" of "+photos.size());
        for(int i=first;i<end;i++){
            Entry e=photos.get(i);
            LinearLayout row=h.line(s.body,8);
            ImageView preview=new ImageView(a);preview.setScaleType(ImageView.ScaleType.CENTER_CROP);preview.setBackground(a.fill(Main.ink,10));preview.setClipToOutline(true);
            row.addView(preview,new LinearLayout.LayoutParams(h.dp(64),h.dp(64)));
            boolean estimate=e.key.startsWith("gpsCopy35.")||db.prefs.getString("proof38."+e.key,"").startsWith("gps:");
            TextView text=a.label(row,e.caption()+(estimate?"\nApproximate GPS":""),14,Main.white,0);
            text.setPadding(h.dp(12),h.dp(7),0,h.dp(7));h.weight(text);
            h.tap(row,()->{s.dialog.dismiss();confirm(e,first);});
            h.divider(s.body);
            a.worker.execute(()->{
                try{
                    Bitmap b=db.db.loadThumbnail(e.uri,new Size(180,180),null);
                    a.ui.post(()->{if(active(s))preview.setImageBitmap(b);else b.recycle();});
                }catch(Exception ignored){}
            });
        }
        if(end<photos.size())s.add("Older photos",false,()->page(end));
        if(first>0)s.add("Newer photos",false,()->page(first-5));
        s.add("Cancel",false,()->{});s.show();
    }
    void confirm(Entry e,int first){
        Home.Sheet s=h.new Sheet("Make an Ultra HDR copy?",e.caption()+"\n\nAdds a highlight gain map without recompressing the main image. The copy retains location and capture time. It goes to Pictures/Lumix HDR, which has separate backup settings.");
        s.add("Save HDR copy",true,()->export(e));s.add("Back",false,()->page(first));s.show();
    }
    void export(Entry e){
        Home.Sheet wait=h.new Sheet("Making your copy","Preparing and checking the HDR highlights on this phone…");
        wait.dialog.setCancelable(false);
        wait.show();
        a.worker.execute(()->{
            boolean available=false;
            String result="This JPEG layout or display format isn’t supported. Your original is unchanged.";
            try{
                current(e);
                String key="hdr39."+e.key;
                String before=db.prefs.getString(key,"");
                boolean done=false;
                if(!before.isEmpty())try(Cursor row=db.db.query(Uri.parse(before),new String[]{IS_PENDING,IS_TRASHED,SIZE,OWNER_PACKAGE_NAME,RELATIVE_PATH},null,null,null)){
                    done=row!=null&&row.moveToFirst()&&row.getInt(0)==0&&row.getInt(1)==0&&
                        row.getLong(2)==db.prefs.getLong("hdrSize39."+e.key,-1)&&
                        db.owner.equals(row.getString(3))&&FOLDER.equals(row.getString(4));
                }
                if(done){available=true;result="There’s already a copy in Pictures/Lumix HDR."; }
                else if(make(e,key)){available=true;result="Saved to Pictures/Lumix HDR. Android recognized the gain map. Compare both pictures in the same HDR-capable gallery."; }
                else result="The photo is too dark for this highlight effect. No copy saved.";
            }catch(IOException|RuntimeException failed){}
             catch(Exception failed){result="Couldn’t save a verified copy. Check storage and try again.";}
            String message=result;
            String output=available?db.prefs.getString("hdr39."+e.key,""):"";
            a.ui.post(()->{
                if(!active(wait)){wait.dialog.dismiss();return;}
                wait.dialog.dismiss();Home.Sheet s=h.new Sheet("Ultra HDR copy",message);
                if(!output.isEmpty()){
                    s.view("View HDR copy",true,()->view(Uri.parse(output)));
                    s.view("View original",false,()->view(e.uri));
                }
                s.add("Done",output.isEmpty(),()->{});s.show();
            });
        });
    }
    void view(Uri image){
        if(!image.toString().startsWith(db.images.toString()+"/"))return;
        try{a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(image,"image/jpeg")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
        catch(RuntimeException missing){h.toast("Open your gallery to compare Lumix and Lumix HDR.");}
    }
    void current(Entry e)throws IOException{
        if(Thread.currentThread().isInterrupted()||!a.visible||!db.prefs.getString(e.key,"").equals(e.uri.toString()))throw new IOException();
        try(Cursor row=db.db.query(e.uri,COLUMNS,WHERE,filter,null)){
            if(row==null||!row.moveToFirst()||!e.same(new Entry(e.key,e.uri,row)))throw new IOException();
        }
    }
    boolean make(Entry e,String key)throws Exception{
        current(e);
        File in=File.createTempFile("sdr-",".part",db.cache),out=null;
        try{
            out=File.createTempFile("hdr-",".part",db.cache);
            try(InputStream data=db.db.openInputStream(e.uri);FileOutputStream f=new FileOutputStream(in)){
                if(data==null)throw new IOException();
                byte[] block=new byte[65536];int n;long read=0;
                while((n=data.read(block))>0){
                    if((read+=n)>e.size||Thread.currentThread().isInterrupted())throw new IOException();
                    f.write(block,0,n);
                }
                if(read!=e.size)throw new IOException();
            }
            byte[] gain=render(in,e);
            if(gain==null)return false;
            UltraJpeg.pack(in,out,gain);
            verify(out,e);
            current(e);
            String name=e.name.replaceFirst("(?i)[.]jpe?g$","")+"_HDR.jpg";
            db.storeFile(key,"hdrSize39."+e.key,name,FOLDER,false,CardImport.offline(),out,true);
            return true;
        }finally{in.delete();if(out!=null)out.delete();}
    }
    static Bitmap decode(File file,Entry e)throws IOException{
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inJustDecodeBounds=true;BitmapFactory.decodeFile(file.toString(),opts);
        if(!"image/jpeg".equals(opts.outMimeType)||opts.outWidth!=e.w||opts.outHeight!=e.h)throw new IOException();
        opts.inJustDecodeBounds=false;opts.inPreferredConfig=Bitmap.Config.ARGB_8888;opts.inSampleSize=4;
        Bitmap b=BitmapFactory.decodeFile(file.toString(),opts);if(b==null)throw new IOException();
        return b;
    }
    static byte[] render(File file,Entry e)throws IOException{
        Bitmap b=decode(file,e);
        Bitmap g=null;
        try{
            if(Build.VERSION.SDK_INT<34||b.hasGainmap())throw new IOException();
            int w=b.getWidth(),h=b.getHeight(),bright=0;
            g=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            int[] px=new int[w];
            for(int y=0;y<h;y++){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                b.getPixels(px,0,w,0,y,w,1);
                for(int x=0;x<w;x++){
                    int v=UltraJpeg.highlight(px[x]);
                    if(v>18)bright++;
                    px[x]=0xff000000|(v*0x010101);
                }
                g.setPixels(px,0,w,0,y,w,1);
            }
            if(bright<w*h/2000)return null;
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            if(!g.compress(Bitmap.CompressFormat.JPEG,95,out))throw new IOException();
            return out.toByteArray();
        }finally{b.recycle();if(g!=null)g.recycle();}
    }
    static void verify(File file,Entry e)throws IOException{
        Bitmap b=decode(file,e);
        try{
            if(Build.VERSION.SDK_INT<34||!b.hasGainmap()||b.getGainmap()==null||
                b.getGainmap().getRatioMax()[0]<1.9f)throw new IOException();
        }finally{b.recycle();}
    }
}
