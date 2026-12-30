package dev.stillport;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

final class PreviewTest {
    static void ok(boolean yes){if(!yes)throw new AssertionError();}
    static byte[] image(int w,int h)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB),"jpg",out);
        return out.toByteArray();
    }
    static void reject(Path src,Path dst,byte[] file,EarlyFix.Sample sample)throws Exception{
        Files.write(src,file);
        try{GpsExif.write(src.toFile(),dst.toFile(),sample);throw new AssertionError("unsafe write");}
        catch(IOException safe){}
        ok(Arrays.equals(file,Files.readAllBytes(src)));
    }
    public static void main(String[] a)throws Exception{
        Path source=Files.createTempFile("stillport-test",".jpg"),out=Files.createTempFile("stillport-test",".jpg");
        EarlyFix early=new EarlyFix();
        long ack=Instant.parse("2026-01-02T00:01:00Z").toEpochMilli();
        early.observe(ack,ack-6604,0.001,0.002,15,ZoneOffset.UTC);
        EarlyFix.Sample fix=early.forShot("2026:01:02 00:00:25","+00:00");
        ok(fix!=null&&early.forShot("2026:01:02 00:00:41","+00:00")==fix);
        byte[] photo=image(1920,1440),thumb=image(1440,1080);
        try{
            for(ByteOrder order:new ByteOrder[]{ByteOrder.BIG_ENDIAN,ByteOrder.LITTLE_ENDIAN}){
                byte[] ex=Arrays.copyOf(CaptureTest.exif(order),49562);
                byte[] original=PreviewFixture.add(Trial.withThumbnail(photo,ex),thumb,order);
                int at=PreviewFixture.index(original);
                ok(GpsExif.kind(new ByteArrayInputStream(original))==GpsExif.Kind.UNTAGGED);
                Files.write(source,original);
                GpsExif.write(source.toFile(),out.toFile(),fix);
                byte[] tagged=Files.readAllBytes(out);
                ok(Arrays.equals(original,Files.readAllBytes(source)));
                ok(GpsExif.kind(new ByteArrayInputStream(tagged))==GpsExif.Kind.ESTIMATE);
                int p=PreviewFixture.index(tagged),delta=tagged.length-original.length;
                int start=at+8+50;
                ok(p-at==delta&&delta>0);
                ByteBuffer old=ByteBuffer.wrap(original).order(order),next=ByteBuffer.wrap(tagged).order(order);
                ok(old.getInt(start+4)+delta==next.getInt(start+4+delta));
                int second=next.getInt(start+24+delta)+p+8;
                ok(second==tagged.length-thumb.length-231);
                ok(Arrays.equals(tagged,second,second+thumb.length,thumb,0,thumb.length));
                ok(Arrays.equals(original,at+90,original.length,tagged,p+90,tagged.length));
                ok(ImageIO.read(out.toFile()).getWidth()==1920);
                reject(source,out,tagged,fix);
                for(int off:new int[]{0,4,8,16,20,24}){
                    byte[] bad=original.clone();ByteBuffer.wrap(bad).order(order).putInt(start+off,1);
                    reject(source,out,bad,fix);
                }
                reject(source,out,Arrays.copyOf(original,original.length-232),fix);
                byte[] bad=original.clone();
                bad[bad.length-232]=0;reject(source,out,bad,fix);
                byte[] hdr=Trial.withThumbnail(original,"http://ns.adobe.com/hdr-gain-map/1.0/".getBytes("US-ASCII"));
                reject(source,out,hdr,fix);
            }
        }finally{Files.deleteIfExists(source);Files.deleteIfExists(out);}
        System.out.println("PASS two-image Lumix MPF both endiannesses, 35 and 19 seconds, original, preview and trailing bytes preserved");
        System.out.println("PASS malformed ranges, size mismatches, unrelated images, truncated preview, gain map, existing GPS all refused");
        long stamp=100000;
        ok(Cadence.emptyDelay(2,stamp,stamp+13565,false)==31435);
        ok(Cadence.nextNative(2,stamp,stamp+13565,false,stamp-36679)==0);
        ok(Cadence.nextNative(2,stamp,stamp+13565,false,0)==31435);
        ok(Cadence.nextNative(2,stamp,stamp+13565,false,1000)==31435);
        ok(Cadence.nextNative(3,stamp,stamp+13565,false,stamp-36679)>0);
        ok(Cadence.nextNative(3,stamp,stamp+13565,true,stamp-36679)==0);
        System.out.println("PASS recent-save replay, 31435 ms -> 0 ms added wait, idle backoff and explicit demand kept");
    }
}
