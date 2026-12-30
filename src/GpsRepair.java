package dev.stillport;

import android.content.*;
import android.database.Cursor;
import android.media.ExifInterface;
import android.net.Uri;
import java.io.*;
import java.time.*;
import java.util.*;
import static android.provider.MediaStore.MediaColumns.*;

/** A user-initiated comparison limited to this installation's verified Lumix
 * originals. No location history, cloud reads, broad media access or edits. */
final class GpsRepair {
    static final String OUT="Pictures/Lumix GPS/";
    static final String[] COLS={_ID,DISPLAY_NAME,SIZE,GENERATION_MODIFIED};
    static final String WHERE=RELATIVE_PATH+"=? AND "+OWNER_PACKAGE_NAME+"=? AND "+
        MIME_TYPE+"=? AND "+IS_PENDING+"=0 AND "+IS_TRASHED+"=0";
    final Album a;
    final String[] filter;
    final List<Match> matches=new ArrayList<>();
    int skipped,missing,already;
    GpsRepair(Album album){
        a=album;filter=new String[]{"Pictures/Lumix/",a.owner,"image/jpeg"};
    }
    static final class Entry {
        final String key,name;final Uri uri;final long size,gen;
        final Burst.Stamp stamp;final GpsExif.Kind kind;
        Entry(String k,Uri u,Cursor row,Burst.Stamp when,GpsExif.Kind type){
            key=k;uri=u;name=row.getString(1);size=row.getLong(2);gen=row.getLong(3);stamp=when;kind=type;
        }
        boolean same(Entry e){
            return e!=null&&kind==e.kind&&size==e.size&&gen==e.gen&&name.equals(e.name)&&stamp.same(e.stamp);
        }
    }
    static final class Match {
        final Entry image,ref;final int delay;
        Match(Entry image,Entry ref){this.image=image;this.ref=ref;delay=Burst.seconds(image.stamp,ref.stamp);}
    }
    static void check()throws InterruptedIOException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    }
    InputStream input(Uri uri)throws IOException{
        InputStream in=a.db.openInputStream(uri);if(in==null)throw new IOException();return in;
    }
    static Burst.Stamp stamp(ExifInterface x){
        return Burst.stamp(x.getAttribute("DateTimeOriginal"),x.getAttribute("OffsetTimeOriginal"),
            x.getAttribute("Make"),x.getAttribute("Model"),x.getAttribute("BodySerialNumber"));
    }
    static boolean coordinates(ExifInterface x,float[] ll){
        return x.getLatLong(ll)&&Math.abs(ll[0])<=90&&Math.abs(ll[1])<=180&&
            (ll[0]!=0||ll[1]!=0)&&("N".equals(x.getAttribute("GPSLatitudeRef"))||"S".equals(x.getAttribute("GPSLatitudeRef")))&&
            ("E".equals(x.getAttribute("GPSLongitudeRef"))||"W".equals(x.getAttribute("GPSLongitudeRef")));
    }
    Entry read(Cursor row,Uri u,String key)throws IOException{
        long size=row.getLong(2);
        if(size<128||size>268435456||size!=a.prefs.getLong("len."+key,-1)||
           !u.toString().equals(a.prefs.getString(key,""))||row.isNull(1)||row.isNull(3))return null;
        GpsExif.Kind kind;
        try(InputStream in=input(u)){kind=GpsExif.kind(in);}
        if(kind==GpsExif.Kind.UNSUPPORTED||kind==GpsExif.Kind.ESTIMATE)return null;
        try(InputStream in=input(u)){
            ExifInterface x=new ExifInterface(in);
            Burst.Stamp when=stamp(x);
            if(when==null)return null;
            if(kind==GpsExif.Kind.REFERENCE){
                if(!coordinates(x,new float[2]))return null;
            }else if(x.hasAttribute("GPSLatitude")||x.hasAttribute("GPSLongitude")||
                     x.hasAttribute("GPSLatitudeRef")||x.hasAttribute("GPSLongitudeRef"))return null;
            return new Entry(key,u,row,when,kind);
        }
    }
    boolean copied(String key)throws IOException{
        String path=a.prefs.getString("gpsCopy35."+key,"");
        if(path.isEmpty())return false;
        try(Cursor row=a.db.query(Uri.parse(path),new String[]{IS_PENDING},null,null,null)){
            if(row==null)throw new IOException();
            // Never overwrite or re-create an existing user-visible copy.
            return row.moveToFirst()&&row.getInt(0)==0;
        }
    }
    void scan()throws IOException{
        Map<String,String> byUri=new HashMap<>();
        for(String k:a.prefs.getAll().keySet())if(k.startsWith("len.")){
            String key=k.substring(4);byUri.put(a.prefs.getString(key,""),key);
        }
        List<Entry> targets=new ArrayList<>();
        TreeMap<LocalDateTime,List<Entry>> refs=new TreeMap<>();
        try(Cursor rows=a.db.query(a.images,COLS,WHERE,filter,null)){
            if(rows==null)throw new IOException();
            while(rows.moveToNext()){
                check();
                Uri u=ContentUris.withAppendedId(a.images,rows.getLong(0));
                String k=byUri.get(u.toString());
                if(k==null)continue;
                try{
                    Entry e=read(rows,u,k);
                    if(e==null){skipped++;continue;}
                    if(e.kind==GpsExif.Kind.REFERENCE)refs.computeIfAbsent(e.stamp.time,ignore->new ArrayList<>()).add(e);
                    else if(copied(k))already++;
                    else targets.add(e);
                }catch(IOException|RuntimeException invalid){skipped++;}
            }
        }
        missing=targets.size();
        for(Entry e:targets){
            Entry ref=Burst.closest(e.stamp,refs,r->r.stamp);
            if(ref!=null)matches.add(new Match(e,ref));
        }
        matches.sort((l,r)->r.image.stamp.time.compareTo(l.image.stamp.time));
    }
    void verify(Entry original)throws IOException{
        try(Cursor row=a.db.query(original.uri,COLS,WHERE,filter,null)){
            if(row==null||!row.moveToFirst()||!original.same(read(row,original.uri,original.key)))throw new IOException();
        }
    }
    void copy(Match pair)throws Exception{
        check();
        Entry image=pair.image,ref=pair.ref;
        if(image.kind!=GpsExif.Kind.UNTAGGED||ref.kind!=GpsExif.Kind.REFERENCE||
           Burst.seconds(image.stamp,ref.stamp)<1||copied(image.key))throw new IOException();
        verify(image);verify(ref);
        float[] ll=new float[2];
        File source=File.createTempFile("gps-source-",".part",a.cache),output=null;
        try{
            output=File.createTempFile("gps-result-",".part",a.cache);
            try(InputStream in=input(image.uri);FileOutputStream out=new FileOutputStream(source)){
                byte[] buffer=new byte[65536];int n;long bytes=0;
                while((n=in.read(buffer))!=-1){
                    check();bytes+=n;
                    if(n==0||bytes>image.size)throw new IOException();
                    out.write(buffer,0,n);
                }
                if(bytes!=image.size)throw new IOException();
            }
            try(InputStream in=input(ref.uri)){
                ExifInterface x=new ExifInterface(in);
                if(!ref.stamp.same(stamp(x))||!coordinates(x,ll))throw new IOException();
            }
            GpsExif.write(source,output,ll[0],ll[1]);
            try(InputStream in=new FileInputStream(output)){
                if(GpsExif.kind(in)!=GpsExif.Kind.ESTIMATE)throw new IOException();
            }
            ExifInterface result=new ExifInterface(output);
            float[] test=new float[2];
            if(!image.stamp.same(stamp(result))||!coordinates(result,test)||
               Math.abs(test[0]-ll[0])>.00002||Math.abs(test[1]-ll[1])>.00002)throw new IOException();
            check();verify(image);verify(ref);
            String name=image.name.replaceFirst("(?i)[.]jpe?g$","")+"_GPS.jpg";
            a.storeFile("gpsCopy35."+image.key,"gpsSize35."+image.key,name,OUT,false,CardImport.offline(),output,true);
        }finally{
            Arrays.fill(ll,0);source.delete();if(output!=null)output.delete();
        }
    }
}
