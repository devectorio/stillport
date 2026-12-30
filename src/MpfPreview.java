package dev.stillport;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;

/** Only the observed two-entry primary + Full HD preview layout. A gain map,
 * stereo pair, additional image, overlapping range, or unknown offset is unsafe.
 * All offsets here are relative to the TIFF byte order marker in the MP index. */
final class MpfPreview {
    final int primary,secondary,relative,sizeField;
    final ByteOrder order;
    private MpfPreview(int primary,int secondary,int relative,int sizeField,ByteOrder order){
        this.primary=primary;this.secondary=secondary;this.relative=relative;
        this.sizeField=sizeField;this.order=order;
    }
    static boolean marker(int m,byte[] b){
        return m==0xffe2&&b.length>=4&&b[0]=='M'&&b[1]=='P'&&b[2]=='F'&&b[3]==0;
    }
    static boolean hasOtherOffsets(int m,byte[] b){
        // Do not change a separate gain map, motion photo, depth or container index.
        if((m!=0xffe1&&m!=0xffe2)||b.length<8||(m==0xffe1&&b[0]=='E'&&b[1]=='x'))return false;
        String data=new String(b,StandardCharsets.ISO_8859_1);
        return data.contains("hdr-gain-map")||data.contains("hdrgm:")||data.contains("GainMap")||
            data.startsWith("urn:iso:std:iso:ts:21496")||data.contains("MicroVideo")||data.contains("MotionPhoto")||
            data.contains("Container:Directory")||data.contains("GDepth:");
    }
    static MpfPreview parse(byte[] bytes)throws IOException{
        if(bytes.length<54||bytes[4]!=bytes[5]||(bytes[4]!='I'&&bytes[4]!='M'))throw new IOException();
        ByteOrder order=bytes[4]=='I'?ByteOrder.LITTLE_ENDIAN:ByteOrder.BIG_ENDIAN;
        ByteBuffer t=ByteBuffer.wrap(bytes,4,bytes.length-4).slice().order(order);
        int dir=t.getInt(4);
        if(t.getShort(2)!=42||dir<8||dir>t.limit()-6)throw new IOException();
        int n=t.getShort(dir)&65535;
        if(n<2||n>64||dir+6+n*12>t.limit())throw new IOException();
        int entries=-1;boolean count=false;
        for(int i=0;i<n;i++){
            int f=dir+2+i*12,tag=t.getShort(f)&65535;
            if(tag==0xb001){
                if(count||t.getShort(f+2)!=4||t.getInt(f+4)!=1||t.getInt(f+8)!=2)throw new IOException();
                count=true;
            }else if(tag==0xb002){
                if(entries!=-1||t.getShort(f+2)!=7||t.getInt(f+4)!=32)throw new IOException();
                entries=t.getInt(f+8);
                if(entries<dir+6+n*12||entries>t.limit()-32)throw new IOException();
            }
        }
        if(!count||entries<0||(t.getInt(entries)&0x1fffffff)!=0x30000||
            (t.getInt(entries+16)&0x1fffffff)!=0x10002||t.getInt(entries+8)!=0)throw new IOException();
        int primary=t.getInt(entries+4),preview=t.getInt(entries+20),off=t.getInt(entries+24);
        if(primary<128||primary>268435456||preview<128||preview>16777216||off<t.limit()||off>268435456)
            throw new IOException();
        return new MpfPreview(primary,preview,off,4+entries+4,order);
    }
    private static Jpeg frame(RandomAccessFile f,long at,int length)throws IOException{
        f.seek(at);
        Jpeg jpeg=new Jpeg();
        byte[] block=new byte[65536];int remaining=length;
        while(remaining>0){
            int n=Math.min(remaining,block.length);f.readFully(block,0,n);
            jpeg.accept(block,n);remaining-=n;
        }
        jpeg.finish(length,length);
        if(jpeg.eoi+2!=length||jpeg.width<=0||jpeg.height<=0)throw new IOException();
        return jpeg;
    }
    void validate(File file,long base)throws IOException{
        try(RandomAccessFile f=new RandomAccessFile(file,"r")){
            long thumb=base+relative,end=thumb+secondary;
            if(base<10||base>=primary||thumb<primary||thumb-primary>65535||end>f.length()||
                    f.length()-end>65535)throw new IOException();
            Jpeg large=frame(f,0,primary),small=frame(f,thumb,secondary);
            int w=Math.max(small.width,small.height),h=Math.min(small.width,small.height);
            if(w>1920||h>1080||w<640||h<360||((long)small.width*small.height>=(long)large.width*large.height))
                throw new IOException();
        }
    }
    void grow(byte[] segment,int delta)throws IOException{
        if(delta<=0||delta>65533)throw new IOException();
        // APP1 precedes APP2, so the MP header and secondary JPEG move together.
        // The relative thumbnail pointer, preview JPEG and padding stay unchanged.
        ByteBuffer.wrap(segment).order(order).putInt(sizeField,primary+delta);
    }
}
