package dev.stillport;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.*;
import java.nio.file.Files;
import java.time.*;
import java.util.*;
import javax.imageio.ImageIO;

final class CaptureTest {
    static void yes(boolean ok){if(!ok)throw new AssertionError();}
    static byte[] exif(ByteOrder order){
        byte[] ex=new byte[100];
        ByteBuffer b=ByteBuffer.wrap(ex).order(order);
        b.put(new byte[]{69,120,105,102,0,0});
        b.putShort((short)(order==ByteOrder.LITTLE_ENDIAN?0x4949:0x4D4D)).putShort((short)42).putInt(8);
        b.putShort((short)2);
        b.putShort((short)0x0100).putShort((short)4).putInt(1).putInt(108);
        b.putShort((short)0x9001).putShort((short)1).putInt(9).putInt(70);
        b.putInt(0);
        for(int i=76;i<85;i++)ex[i]=(byte)i;
        return ex;
    }
    static double position(ByteBuffer b,int p){
        int offset=b.getInt(p+8);double value=0;
        for(int i=0;i<3;i++)value+=b.getInt(offset+8*i)/(double)b.getInt(offset+8*i+4)/Math.pow(60,i);
        return value;
    }
    static void refuse(byte[] ex,EarlyFix.Sample f)throws Exception{
        try{GpsExif.append(ex,f);throw new AssertionError();}catch(IOException expected){}
    }
    static void metadata(ByteOrder o,EarlyFix.Sample f)throws Exception{
        byte[] ex=exif(o);
        byte[] updated=GpsExif.append(ex,f);
        for(int i=0;i<ex.length;i++)if(i<10||i>=14)yes(updated[i]==ex[i]);
        ByteBuffer bytes=ByteBuffer.wrap(updated,6,updated.length-6).slice().order(o);
        int start=bytes.getInt(4);
        yes(bytes.getShort(start)==3&&bytes.getShort(start+14)==(short)0x8825);
        int gps=bytes.getInt(start+22);
        yes(bytes.getShort(gps)==6&&bytes.get(gps+22)=='S'&&bytes.get(gps+46)=='E');
        yes(Math.abs(position(bytes,gps+26)+f.latitude)<0.000001);
        yes(Math.abs(position(bytes,gps+50)-f.longitude)<0.000001);
        refuse(updated,f);refuse(Arrays.copyOf(ex,65530),f);
        byte[] malformed=ex.clone();
        Arrays.fill(malformed,10,14,(byte)255);refuse(malformed,f);
        ByteArrayOutputStream output=new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(108,72,BufferedImage.TYPE_INT_RGB),"jpg",output);
        byte[] tail=Arrays.copyOf(output.toByteArray(),output.size()+4096);
        tail[tail.length-4]=5;tail[tail.length-1]=120;
        byte[] source=Trial.withThumbnail(tail,ex);
        File in=File.createTempFile("original", ".jpg"),out=File.createTempFile("result",".jpg");
        try{
            Files.write(in.toPath(),source);
            GpsExif.write(in,out,f);
            yes(Arrays.equals(source,Files.readAllBytes(in.toPath())));
            byte[] changed=Files.readAllBytes(out.toPath());
            yes(Arrays.equals(changed,Trial.withThumbnail(tail,updated)));
            yes(GpsExif.kind(new ByteArrayInputStream(source))==GpsExif.Kind.UNTAGGED);
            yes(GpsExif.kind(new ByteArrayInputStream(changed))==GpsExif.Kind.ESTIMATE);
            yes(GpsExif.kind(new ByteArrayInputStream(tail))==GpsExif.Kind.UNSUPPORTED);
            yes(ImageIO.read(out).getHeight()==72);
            byte[] mpf=Trial.withThumbnail(source,new byte[]{77,80,70,0});
            mpf[3]=(byte)0xe2;Files.write(in.toPath(),mpf);
            try{GpsExif.write(in,out,f);throw new AssertionError();}catch(IOException expected){}
        }finally{in.delete();out.delete();}
    }
    public static void main(String[] args)throws Exception{
        CardPass plan=new CardPass();
        yes(Delivery.of(true,false)==Delivery.PLAYBACK&&Delivery.of(false,true)==Delivery.LIVE);
        yes(Delivery.of(true,true)==Delivery.LIVE&&Delivery.of(false,false)==Delivery.MANUAL);
        yes(plan.canStartGallery()&&plan.canObserve());
        plan.nativeRequest=true;
        yes(!plan.canStartGallery()&&plan.canObserve());
        plan.checked=true;yes(!plan.canObserve());
        plan.disconnect();yes(plan.canStartGallery());
        plan.declined=true;yes(!plan.canStartGallery()&&!plan.canObserve());
        plan.request(5);plan.disconnect();
        yes(plan.queued(300004)&&!plan.queued(300005)&&plan.canStartGallery());
        Trial sim=new Trial(new byte[2048]);sim.shootingFixture=true;
        Camera camera=new Camera("192.168.54.1",sim);
        camera.connect("test");camera.info();
        yes(!CardPass.idle(camera)&&sim.plays==0);
        sim.shootingFixture=false;
        yes(CardPass.idle(camera)&&sim.plays==0);
        System.out.println("PASS two idle checks, no forced switch, mode selection, conflict guard, refusal, expiry, reconnect");
        EarlyFix early=new EarlyFix();
        long t=Instant.parse("2026-01-01T04:00:30Z").toEpochMilli();
        ZoneId zone=ZoneId.of("Asia/Bangkok");
        String time="2026:01:01 11:00:00";
        early.observe(t,t-30000,-12,43,50,zone);
        yes(early.forShot(time,null)==null);
        early.observe(t,t-20000,-12.34567,45.67891,7,zone);
        EarlyFix.Sample first=early.forShot(time,null);
        yes(first!=null&&early.forShot(time,"+07:00")==first);
        yes(early.forShot("2026:01:01 04:00:00","+00:00")==first);
        yes(early.forShot("2026:01:01 10:59:30",null)==first);
        for(String bad:new String[]{null,"","2026:02:30 11:00:00","2026:01:01 10:59:29","2026:01:01 11:00:31"})
            yes(early.forShot(bad,null)==null);
        yes(early.forShot(time,"+08:00")==null);
        early.observe(t+1000,t-20000,1,2,7,zone);
        yes(first==early.forShot(time,null));early.clear();yes(early.forShot(time,null)==null);
        metadata(ByteOrder.LITTLE_ENDIAN,first);metadata(ByteOrder.BIG_ENDIAN,first);
        System.out.println("PASS 30s late first fix, clock zone, expiry, existing GPS, both byte orders, JPEG data and trailer preserved, unsupported Exif/MPF refused");
    }
}
