package dev.stillport;
import android.content.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.database.Cursor;
import android.security.keystore.*;
import java.io.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.util.*;
import static android.provider.MediaStore.MediaColumns.*;

final class Album {
    final SharedPreferences prefs;
    final ContentResolver db;
    final File cache;
    int jpegSaved,tagged,tagUnknown,taggedWithTime,approximate;
    EarlyFix early;
    String earlyIssue="";
    boolean unchanged(String why){earlyIssue=why;return false;}
    String gpsReport(){
        return "GPS + time   "+taggedWithTime+" of "+jpegSaved+
            (approximate==0?"":" • "+approximate+" approximate")+
            (earlyIssue.isEmpty()?"":"\nEarly GPS skipped • "+earlyIssue);
    }
    final String owner;
    final Uri images=MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
    String linkIdentity(){
        boolean legacy=(prefs.contains("paired7")||prefs.contains("pending7"))&&!prefs.getBoolean("structured13",false);
        return Legacy.identity(prefs.getString("id",""),legacy);
    }
    Album(Context c){owner=c.getPackageName();cache=c.getCacheDir();prefs=c.getSharedPreferences("album",0);db=c.getContentResolver();}
    String vault(String input,boolean save)throws Exception{
        KeyStore keys=KeyStore.getInstance("AndroidKeyStore");keys.load(null);
        if(!keys.containsAlias("wifi")){
            KeyGenerator k=KeyGenerator.getInstance("AES","AndroidKeyStore");
            k.init(new KeyGenParameterSpec.Builder("wifi",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());k.generateKey();
        }
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        Key k=keys.getKey("wifi",null);
        if(save){
            c.init(Cipher.ENCRYPT_MODE,k);
            return Base64.getEncoder().encodeToString(c.getIV())+"."+Base64.getEncoder().encodeToString(c.doFinal(input.getBytes("UTF-8")));
        }
        String[] parts=input.split("\\.");
        c.init(Cipher.DECRYPT_MODE,k,new GCMParameterSpec(128,Base64.getDecoder().decode(parts[0])));
        return new String(c.doFinal(Base64.getDecoder().decode(parts[1])),"UTF-8");
    }
    Delivery delivery(){
        return Delivery.of(prefs.getBoolean("auto18",false),prefs.getBoolean("live27",!prefs.getBoolean("configured18",false)&&!prefs.contains("auto18")));
    }
    // Change modes from the dashboard without forgetting the camera, the
    // keep-on choice or a live GPS fix. Never abort an in-flight publication.
    boolean select(Delivery next){
        Link l=Link.live;
        Transfer t=Transfer.live;
        boolean idle=t!=null&&l!=null&&t.shots!=null&&l.queue==t.shots&&t.shots.directory!=null
            &&!t.receiving&&t.shots.sequence==t.shots.handled;
        if(l!=null&&(l.pair||l.restore||l.stopping||l.launched&&!idle)||t!=null&&!idle)return false;
        if(!prefs.edit().putBoolean("auto18",next.automatic).putBoolean("live27",next.live)
                .remove("quick26").remove("due26").commit())return false;
        if(idle)t.end("Transfer mode changed","Saved photos are safe.");
        if(l!=null)l.use(next);
        return true;
    }
    int missingOriginals(){
        int count=0;
        for(String k:prefs.getAll().keySet())if(k.startsWith("missing32."))count++;
        return count;
    }
    String key(String id)throws Exception{
        return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(id.getBytes("UTF-8")));
    }
    // Versions through 0.5 retained only "done". Resolve those marks against our
    // own visible gallery rows. Future imports keep both the URI and verified size.
    boolean removed(String k){return prefs.getBoolean("removed38."+k,false);}
    boolean skip(String k,Camera.Photo photo)throws IOException{
        return done(k,photo)||removed(k);
    }
    boolean done(String k,Camera.Photo photo)throws IOException{
        String value=prefs.getString(k,"");
        if(value.isEmpty())return false;
        boolean legacy=value.equals("done");
        long expected=prefs.getLong("len."+k,photo.size);
        Uri target=legacy?images:Uri.parse(value);
        String where=legacy?RELATIVE_PATH+"=? AND "+DISPLAY_NAME+"=? AND "+OWNER_PACKAGE_NAME+"=?":null;
        String[] args=legacy?new String[]{"Pictures/Lumix/",photo.name,owner}:null;
        try(Cursor row=db.query(target,new String[]{_ID,IS_PENDING,SIZE,IS_TRASHED,OWNER_PACKAGE_NAME,RELATIVE_PATH},where,args,null)){
            if(row==null)throw new IOException();
            while(row.moveToNext()){
                if(!owner.equals(row.getString(4))||!"Pictures/Lumix/".equals(row.getString(5))||row.getInt(3)!=0)continue;
                if(row.getInt(1)!=0){
                    // A crash can leave a private staged row, including on an upgrade.
                    if(!legacy){
                        if(!prefs.getBoolean("stage38."+k,false))prefs.edit().putBoolean("stage38."+k,true).commit();
                        return false;
                    }
                    continue;
                }
                long bytes=row.getLong(2);
                if(bytes<=0||expected>0&&bytes!=expected||legacy&&expected<=0)continue;
                Uri found=ContentUris.withAppendedId(images,row.getLong(0));
                try(android.os.ParcelFileDescriptor fd=db.openFileDescriptor(found,"r")){
                    if(fd==null||fd.getStatSize()!=bytes)continue;
                }catch(FileNotFoundException absent){continue;}
                if(legacy||!prefs.contains("len."+k)||prefs.contains("missing32."+k)||removed(k)||prefs.contains("stage38."+k))
                    prefs.edit().putString(k,found.toString()).putLong("len."+k,bytes)
                        .remove("missing32."+k).remove("removed38."+k).remove("stage38."+k)
                        .putBoolean("saved38."+k,true).commit();
                return true;
            }
        }catch(SecurityException missing){
            if(legacy)throw missing;
        }
        // Preserve history when the owner deletes, moves, edits or trashes a copy.
        // "Held" must never be counted as published or as proof for a cleanup.
        boolean hold=ImportHistory.hold(removed(k),prefs.getBoolean("saved38."+k,false),
                legacy,!value.isEmpty(),prefs.contains("len."+k),
                prefs.contains("missing32."+k)||prefs.contains("stage38."+k),false);
        if(hold){
            if(!removed(k)||prefs.contains("missing32."+k))
                if(!prefs.edit().putBoolean("removed38."+k,true).remove("missing32."+k).commit())throw new IOException();
        }else if(!prefs.edit().remove(k).remove("len."+k).remove("stage38."+k).commit())throw new IOException();
        return false;
    }
    // The user explicitly starts this audit. Return only aggregate tag presence.
    int[] gpsTags()throws IOException{
        int[] counts=new int[3];
        String filter=RELATIVE_PATH+"=? AND "+OWNER_PACKAGE_NAME+"=? AND "+MIME_TYPE+"=? AND "+IS_PENDING+"=0 AND "+IS_TRASHED+"=0";
        try(Cursor rows=db.query(images,new String[]{_ID},filter,new String[]{"Pictures/Lumix/",owner,"image/jpeg"},null)){
            if(rows==null)throw new IOException();
            while(rows.moveToNext()){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                counts[0]++;
                try(InputStream in=db.openInputStream(ContentUris.withAppendedId(images,rows.getLong(0)))){
                    if(in==null)throw new IOException();
                    android.media.ExifInterface exif=new android.media.ExifInterface(in);
                    if(exif.hasAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE)&&exif.hasAttribute(android.media.ExifInterface.TAG_GPS_LONGITUDE))counts[1]++;
                }catch(IOException|RuntimeException e){counts[2]++;}
            }
        }
        return counts;
    }
    static void checkJpeg(File tmp,Camera cam)throws Exception{
        android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();
        bounds.inJustDecodeBounds=true;
        android.graphics.BitmapFactory.decodeFile(tmp.getPath(),bounds);
        if(bounds.outWidth!=cam.framing.width||bounds.outHeight!=cam.framing.height||!"image/jpeg".equals(bounds.outMimeType)){
            cam.framing.decode="invalid bounds";throw cam.fault("invalid JPEG dimensions");
        }
        cam.stage="Decode check";
        cam.framing.decode="failed";
        // Decode the full field of view at reduced resolution. Never re-encode the source.
        android.graphics.Bitmap decoded=android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(tmp),(decoder,info,source)->{
            int side=Math.max(info.getSize().getWidth(),info.getSize().getHeight());
            decoder.setTargetSampleSize(Math.max(1,(side+1023)/1024));
            decoder.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
            decoder.setOnPartialImageListener(error->false);
        });
        try{
            if(decoded.getWidth()<1||decoded.getHeight()<1)throw cam.fault("empty decode");
            cam.framing.decode="ok "+decoded.getWidth()+"×"+decoded.getHeight();
        }finally{decoded.recycle();}
    }
    void save(String k,Camera.Photo photo,Camera cam,Camera.Meter meter)throws Exception{
        save(k,photo,cam,meter,false,()->true);
    }
    void save(String k,Camera.Photo photo,Camera cam,Camera.Meter meter,boolean restore,
              java.util.function.BooleanSupplier current)throws Exception{
        if(!restore&&removed(k))throw new IOException();
        cam.stage="Temporary storage";
        File tmp=new File(cache,"stillport.part");
        try{
            try(FileOutputStream out=new FileOutputStream(tmp)){
                cam.download(photo,out,meter);
                out.getFD().sync();
            }
            if(!photo.raw){
                checkJpeg(tmp,cam);
            }
            cam.check();
            File variant=new File(cache,"stillport-location.part");
            try{
                boolean taggedCopy=!restore&&!photo.raw&&addEarlyFix(tmp,variant);
                cam.check();
                if(!current.getAsBoolean())throw new InterruptedIOException();
                synchronized(publication){
                    if(restore){
                        // A deliberate restore gets a new row. Never rewrite the
                        // trashed original or resurrect an already restored copy.
                        if(done(k,photo)||!removed(k)||!current.getAsBoolean())throw new IOException();
                        if(!prefs.contains("stage38."+k)&&!prefs.edit().remove(k).remove("len."+k)
                                .remove("proof38."+k).putBoolean("removed38."+k,true).commit())throw new IOException();
                    }
                    publish(k,photo,cam,taggedCopy?variant:tmp,taggedCopy);
                }
            }finally{variant.delete();}
        }finally{tmp.delete();}
    }
    boolean addEarlyFix(File source,File variant){
        if(early==null||!prefs.getBoolean("approx33",false))return false;
        try{
            android.media.ExifInterface exif=new android.media.ExifInterface(source);
            if(exif.hasAttribute("GPSLatitude")||exif.hasAttribute("GPSLongitude"))return false;
            String time=exif.getAttribute("DateTimeOriginal");
            EarlyFix.Sample fix=early.forShot(time,exif.getAttribute("OffsetTimeOriginal"));
            if(fix==null)return unchanged(early.hasFix()?"time outside window or missing":"no eligible fix yet");
            GpsExif.write(source,variant,fix);
            android.media.ExifInterface result=new android.media.ExifInterface(variant);
            float[] ll=new float[2];
            if(time.equals(result.getAttribute("DateTimeOriginal"))&&result.getLatLong(ll)
                &&Math.abs(ll[0]-fix.latitude)<0.00002&&Math.abs(ll[1]-fix.longitude)<0.00002
                &&early.forShot(time,exif.getAttribute("OffsetTimeOriginal"))==fix&&prefs.getBoolean("approx33",false))return true;
            return unchanged("tag verification or connection changed");
        }catch(IOException|RuntimeException ignored){return unchanged("unsupported file layout or metadata");}
    }
    void publish(String k,Camera.Photo photo,Camera cam,File tmp,boolean taggedCopy)throws Exception{
        long storedSize=tmp.length();
        if(!taggedCopy&&storedSize!=cam.received)throw cam.fault("staging length changed");
        MessageDigest proof=MessageDigest.getInstance("SHA-256");
        Uri uri=storeFile(k,"len."+k,photo.name,"Pictures/Lumix/",photo.raw,cam,tmp,taggedCopy,proof);
        if(!prefs.edit().remove("missing32."+k).putString(k,uri.toString()).putLong("len."+k,storedSize)
            .remove("removed38."+k).remove("stage38."+k).putBoolean("saved38."+k,true)
            .putString("proof38."+k,(taggedCopy?"gps:":"exact:")+Base64.getEncoder().encodeToString(proof.digest()))
            .putLong("lastSave34",System.currentTimeMillis()).putLong("size34",cam.received)
            .putBoolean("tagged34",taggedCopy)
            .putInt("width34",photo.raw?0:cam.framing.width).putInt("height34",photo.raw?0:cam.framing.height).commit())throw new IOException();
        cam.stage="Published";
        if(!photo.raw){
            String gps="unavailable";
            try(InputStream input=db.openInputStream(uri)){
                android.media.ExifInterface exif=new android.media.ExifInterface(input);
                float[] location=new float[2];
                gps=exif.getLatLong(location)&&Math.abs(location[0])<=90&&Math.abs(location[1])<=180?"present":"absent or invalid";
                Arrays.fill(location,0);
                String shot=exif.getAttribute(android.media.ExifInterface.TAG_DATETIME_ORIGINAL);
                if("present".equals(gps)&&shot!=null&&shot.matches("[1-9][0-9]{3}:.*")){
                    java.time.LocalDateTime.parse(shot,java.time.format.DateTimeFormatter
                        .ofPattern("uuuu:MM:dd HH:mm:ss",java.util.Locale.ROOT)
                        .withResolverStyle(java.time.format.ResolverStyle.STRICT));
                    taggedWithTime++;
                }
            }catch(Exception ignored){}
            jpegSaved++;if(taggedCopy)approximate++;
            if("present".equals(gps))tagged++;
            if("unavailable".equals(gps))tagUnknown++;
            cam.stage+=" • embedded GPS "+gps+(taggedCopy?" • approximate":"");
        }
    }
    // Serialize a local recovery and a radio transfer if both resolve the same
    // missing row. Never reopen a visible JPEG for writing.
    private static final Object publication=new Object();
    Uri storeFile(String k,String sizeKey,String fileName,String folder,boolean raw,Camera cam,File tmp,boolean taggedCopy)throws Exception{
        return storeFile(k,sizeKey,fileName,folder,raw,cam,tmp,taggedCopy,null);
    }
    private Uri storeFile(String k,String sizeKey,String fileName,String folder,boolean raw,Camera cam,File tmp,boolean taggedCopy,MessageDigest proof)throws Exception{
        synchronized(publication){
            long storedSize=tmp.length();
            cam.check();
            cam.stage="MediaStore lookup";
            String value=prefs.getString(k,"");
            Uri uri=value.isEmpty()?null:Uri.parse(value);
            if(uri!=null)try(Cursor row=db.query(uri,new String[]{IS_PENDING,OWNER_PACKAGE_NAME,RELATIVE_PATH,IS_TRASHED},null,null,null)){
                if(row==null)throw new IOException();
                if(!row.moveToFirst())uri=null;
                else if(row.getInt(0)==0||!owner.equals(row.getString(1))||!folder.equals(row.getString(2))||row.getInt(3)!=0)throw cam.fault("published row changed");
            }
            ContentValues fields=new ContentValues();
            if(uri==null){
                cam.stage="MediaStore insert";
                fields.put(DISPLAY_NAME,fileName);
                fields.put(RELATIVE_PATH,folder);
                fields.put(MIME_TYPE,raw?"image/x-panasonic-rw2":"image/jpeg");
                fields.put(IS_PENDING,1);
                uri=db.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),fields);
                if(uri==null)throw new IOException();
                SharedPreferences.Editor edit=prefs.edit().putString(k,uri.toString()).putLong(sizeKey,storedSize);
                if(proof!=null)edit.putBoolean("stage38."+k,true).remove("saved38."+k).remove("proof38."+k);
                if(!edit.commit())throw new IOException();
            }
            if(prefs.getLong(sizeKey,-1)!=storedSize&&!prefs.edit().putLong(sizeKey,storedSize).commit())throw new IOException();
            cam.stage="MediaStore open";
            try(FileInputStream in=new FileInputStream(tmp);
                android.os.ParcelFileDescriptor fd=db.openFileDescriptor(uri,"rwt")){
                if(fd==null)throw cam.fault("no descriptor");
                cam.stage="MediaStore write";
                try(FileOutputStream out=new FileOutputStream(fd.getFileDescriptor())){
                    byte[] batch=new byte[65536];int n;
                    while((n=in.read(batch))!=-1){
                        cam.check();out.write(batch,0,n);cam.written+=n;
                    }
                    out.flush();out.getFD().sync();
                    if(out.getChannel().size()!=storedSize||cam.written!=storedSize)throw cam.fault("write mismatch");
                }
            }
            cam.check();
            cam.stage=taggedCopy?"Verify tagged bytes":"Verify original bytes";
            try(InputStream source=new BufferedInputStream(new FileInputStream(tmp));
                InputStream saved=db.openInputStream(uri)){
                if(saved==null)throw cam.fault("cannot read pending file");
                byte[] a=new byte[65536],b=new byte[a.length];int n;
                while((n=source.read(a))!=-1){
                    cam.check();
                    int off=0;
                    while(off<n){
                        int got=saved.read(b,off,n-off);
                        if(got<=0)throw cam.fault("short storage read");
                        off+=got;
                    }
                    if(!Arrays.equals(a,0,n,b,0,n))throw cam.fault("storage bytes differ");
                    if(proof!=null)proof.update(b,0,n);
                }
                if(saved.read()!=-1)throw cam.fault("storage bytes exceed source");
            }
            cam.check();
            cam.stage="MediaStore publish";
            fields.clear();fields.put(IS_PENDING,0);
            if(db.update(uri,fields,null,null)!=1)throw new IOException();
            cam.stage="Verify published";
            try(Cursor row=db.query(uri,new String[]{IS_PENDING,SIZE},null,null,null)){
                if(row==null||!row.moveToFirst()||row.getInt(0)!=0||row.getLong(1)!=storedSize)throw cam.fault("visibility or length mismatch");
            }
            return uri;
        }
    }
}
