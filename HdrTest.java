package dev.stillport;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

final class HdrTest {
    static void require(boolean yes){if(!yes)throw new AssertionError();}
    static int start(byte[] bytes){
        int p=2;
        while((bytes[p+1]&255)!=218)p+=((bytes[p+2]&255)<<8)+(bytes[p+3]&255)+2;
        return p;
    }
    public static void main(String[] args)throws Exception {
        int previous=-1;
        for(int c=0;c<256;c++){
            int output=UltraJpeg.highlight(c*0x010101);
            require(output>=previous&&output<=255&&output>=0);
            if(c<116)require(output==0);
            previous=output;
        }
        require(previous==255);
        byte[] original=Trial.withThumbnail(PreviewTest.image(1920,1440),CaptureTest.exif(ByteOrder.LITTLE_ENDIAN));
        byte[] thumb=PreviewTest.image(1440,1080),map=PreviewTest.image(480,360);
        Path src=Files.createTempFile("test-sdr-",".jpg"),dst=Files.createTempFile("test-hdr-",".jpg");
        try{
            byte[] mpf=PreviewFixture.add(original,thumb,ByteOrder.BIG_ENDIAN);
            String packet=PreviewFixture.cameraPacket();
            byte[] xmp=PreviewFixture.withPacket(mpf,ByteOrder.BIG_ENDIAN,packet);
            for(byte[] file:new byte[][]{original,mpf,xmp,PreviewFixture.withPacket(original,ByteOrder.LITTLE_ENDIAN,packet)}){
                Files.write(src,file);
                UltraJpeg.pack(src.toFile(),dst.toFile(),map);
                byte[] out=Files.readAllBytes(dst);
                require(Arrays.equals(file,Files.readAllBytes(src)));
                require(Arrays.equals(original,0,PreviewFixture.index(original),out,0,PreviewFixture.index(out)));
                Jpeg frame=new Jpeg();frame.accept(out,out.length);frame.finish(out.length,out.length);
                int primary=(int)(frame.eoi+2);
                require(Arrays.equals(original,start(original),original.length,out,start(out),primary));
                require(ImageIO.read(dst.toFile()).getWidth()==1920);
                require(ImageIO.read(new ByteArrayInputStream(out,primary,out.length-primary)).getWidth()==480);
                require(GpsExif.kind(new ByteArrayInputStream(out))==GpsExif.Kind.UNSUPPORTED);
                require(new String(out,java.nio.charset.StandardCharsets.ISO_8859_1).contains("hdrgm:GainMapMax=\"1\""));
                String metadata=new String(out,0,start(out),java.nio.charset.StandardCharsets.ISO_8859_1);
                require(metadata.indexOf(UltraJpeg.XMP)>0&&metadata.indexOf(UltraJpeg.XMP)==metadata.lastIndexOf(UltraJpeg.XMP));
                if(file!=original&&file!=mpf){
                    require(metadata.contains("lab:Shot=\"synthetic\""));
                    require(metadata.indexOf("hdrgm:Version")<metadata.indexOf("lab:Shot"));
                    require(metadata.contains("<?xpacket end=\"w\"?>"));
                }
                int idx=metadata.indexOf("MPF\0")+4;
                ByteBuffer index=ByteBuffer.wrap(out).order(ByteOrder.BIG_ENDIAN);
                require(index.getInt(idx+54)==primary&&idx+index.getInt(idx+74)==primary);
                require(index.getInt(idx+70)==out.length-primary);
                Files.write(src,out);
                try{UltraJpeg.pack(src.toFile(),dst.toFile(),map);throw new AssertionError();}
                catch(IOException expected){}
            }
            for(String bad:new String[]{"unknown",packet.replace("rdf:RDF","rdf:bad"),
                   packet.replace("synthetic","HasExtendedXMP"),packet.replace("synthetic","MotionPhoto"),
                   packet.replace("synthetic","hdrgm:GainMapMax"),packet.replace("synthetic","GDepth:Data"),
                   packet.replace("<x:xmpmeta","<!DOCTYPE x [ ]><x:xmpmeta"),packet.replace("synthetic","xx & xx")}) {
                Files.write(src,PreviewFixture.withPacket(mpf,ByteOrder.BIG_ENDIAN,bad));
                try{UltraJpeg.pack(src.toFile(),dst.toFile(),map);throw new AssertionError();}
                catch(IOException expected){}
            }
            Files.write(src,PreviewFixture.withPacket(xmp,ByteOrder.BIG_ENDIAN,packet));
            try{UltraJpeg.pack(src.toFile(),dst.toFile(),map);throw new AssertionError();}
            catch(IOException expected){}
            System.out.println("PASS single merged camera XMP, EXIF + MPF offsets, unknown/duplicate/depth/DTD rejection");
        }finally{Files.deleteIfExists(src);Files.deleteIfExists(dst);}
        System.out.println("PASS optional Ultra HDR JPEG, original scan/EXIF bytes unchanged, full-size base + gain map, duplicate export guard");
    }
}
