package dev.stillport;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.TreeMap;

/** Add a GPS directory without re-encoding scan data, rewriting maker notes or
 * discarding bytes after EOI. Only conventional JPEGs with one Exif APP1.
 * Preserve the verified Lumix preview layout. Refuse unknown offsets and existing GPS. */
final class GpsExif {
    private static final int GPS=0x8825;
    private static void field(ByteBuffer b,int tag,int type,int count){
        b.putShort((short)tag).putShort((short)type).putInt(count);
    }
    private static void ref(ByteBuffer b,int tag,char axis){
        field(b,tag,2,2);b.put((byte)axis).put((byte)0).putShort((short)0);
    }
    private static void degrees(ByteBuffer b,double coordinate){
        long units=Math.round(Math.abs(coordinate)*36000000);
        b.putInt((int)(units/36000000)).putInt(1);
        b.putInt((int)(units/600000%60)).putInt(1);
        b.putInt((int)(units%600000)).putInt(10000);
    }
    enum Kind { UNTAGGED, REFERENCE, ESTIMATE, UNSUPPORTED }
    private static final byte[] MARK="ASCII\0\0\0STILLPORT APPROXIMATE".getBytes(StandardCharsets.US_ASCII);
    // Android can hide GPS fields or omit the processing method. Check the actual
    // TIFF pointer before offering a target, and reject chained estimates.
    static Kind kind(InputStream source)throws IOException{
        DataInputStream in=new DataInputStream(new BufferedInputStream(source));
        if(in.readUnsignedShort()!=0xffd8)return Kind.UNSUPPORTED;
        Kind result=Kind.UNSUPPORTED;
        boolean seen=false,preview=false;
        for(int i=0;i<128;i++){
            int m=in.readUnsignedShort();
            if(m==0xffda)return result;
            if(m<0xff01||m==0xffff||m==0xffd9)return Kind.UNSUPPORTED;
            int n=in.readUnsignedShort();
            if(n<2)return Kind.UNSUPPORTED;
            byte[] seg=new byte[n-2];in.readFully(seg);
            if(MpfPreview.hasOtherOffsets(m,seg))return Kind.UNSUPPORTED;
            if(MpfPreview.marker(m,seg)){
                if(!seen||preview)return Kind.UNSUPPORTED;
                try{MpfPreview.parse(seg);}catch(IOException invalid){return Kind.UNSUPPORTED;}
                preview=true;
            }
            if(m!=0xffe1||seg.length<6||seg[0]!='E'||seg[1]!='x'||seg[2]!='i'||seg[3]!='f'||seg[4]!=0||seg[5]!=0)continue;
            if(seen||seg.length<20||seg[6]!=seg[7]||(seg[6]!='I'&&seg[6]!='M'))return Kind.UNSUPPORTED;
            seen=true;
            ByteBuffer t=ByteBuffer.wrap(seg,6,seg.length-6).slice().order(seg[6]=='I'?ByteOrder.LITTLE_ENDIAN:ByteOrder.BIG_ENDIAN);
            int root=t.getInt(4);
            if(t.getShort(2)!=42||root<8||root>t.limit()-6)return Kind.UNSUPPORTED;
            int count=t.getShort(root)&65535;
            if(count<1||count>512||root+6+count*12>t.limit())return Kind.UNSUPPORTED;
            result=Kind.UNTAGGED;
            for(int j=0;j<count;j++){
                int pos=root+2+j*12;
                if((t.getShort(pos)&65535)!=GPS)continue;
                if(result!=Kind.UNTAGGED||t.getShort(pos+2)!=4||t.getInt(pos+4)!=1)return Kind.UNSUPPORTED;
                int off=t.getInt(pos+8);
                if(off<8||off>t.limit()-6)return Kind.UNSUPPORTED;
                int fields=t.getShort(off)&65535;
                if(fields<4||off+6+fields*12>t.limit())return Kind.UNSUPPORTED;
                result=Kind.REFERENCE;
                for(int k=0;k<fields;k++){
                    int f=off+2+12*k;
                    if(t.getShort(f)!=27)continue;
                    int len=t.getInt(f+4),ptr=t.getInt(f+8);
                    if(len<0||len>4&&(ptr<0||ptr>t.limit()-len))return Kind.UNSUPPORTED;
                    if(len>=MARK.length&&Arrays.equals(seg,6+ptr,6+ptr+MARK.length,MARK,0,MARK.length))
                        result=Kind.ESTIMATE;
                }
            }
        }
        return Kind.UNSUPPORTED;
    }
    static byte[] append(byte[] app,EarlyFix.Sample fix)throws IOException{
        return append(app,fix.latitude,fix.longitude);
    }
    private static byte[] append(byte[] app,double latitude,double longitude)throws IOException{
        if(!(Math.abs(latitude)<=90&&Math.abs(longitude)<=180))throw new IOException();
        if(app.length<20||app[6]!=app[7]||(app[6]!='I'&&app[6]!='M'))throw new IOException();
        ByteOrder order=app[6]=='I'?ByteOrder.LITTLE_ENDIAN:ByteOrder.BIG_ENDIAN;
        ByteBuffer old=ByteBuffer.wrap(app,6,app.length-6).slice().order(order);
        int root=old.getInt(4);
        if(old.getShort(2)!=42||root<8||root>old.limit()-6)throw new IOException();
        int count=old.getShort(root)&65535;
        if(count<1||count>512||root+6+12*count>old.limit())throw new IOException();
        TreeMap<Integer,Integer> records=new TreeMap<>();
        for(int i=0;i<count;i++){
            int tag=old.getShort(root+2+i*12)&65535;
            if(tag==GPS||records.put(tag,6+root+2+i*12)!=null)throw new IOException();
        }
        // Old IFD and all of its data remain in place. A new root adds just one pointer.
        int newRoot=(old.limit()+1)&~1, gps=newRoot+6+12*(count+1);
        int data=gps+6+6*12;
        byte[] method=MARK;
        int size=6+data+48+method.length;
        if(size>65533)throw new IOException();
        byte[] result=Arrays.copyOf(app,size);
        ByteBuffer b=ByteBuffer.wrap(result,6,size-6).slice().order(order);
        b.putInt(4,newRoot);
        b.position(newRoot);b.putShort((short)(count+1));
        records.put(GPS,-1);
        for(int record:records.values()){
            if(record<0){field(b,GPS,4,1);b.putInt(gps);}
            else b.put(app,record,12);
        }
        b.putInt(old.getInt(root+2+12*count));
        b.putShort((short)6);
        field(b,0,1,4);b.put(new byte[]{2,3,0,0});
        ref(b,1,latitude<0?'S':'N');
        field(b,2,5,3);b.putInt(data);
        ref(b,3,longitude<0?'W':'E');
        field(b,4,5,3);b.putInt(data+24);
        field(b,27,7,method.length);b.putInt(data+48);
        b.putInt(0);
        degrees(b,latitude);degrees(b,longitude);b.put(method);
        return result;
    }
    static void write(File source,File target,EarlyFix.Sample fix)throws IOException{
        write(source,target,fix.latitude,fix.longitude);
    }
    static void write(File source,File target,double latitude,double longitude)throws IOException{
        if(source.getCanonicalFile().equals(target.getCanonicalFile()))throw new IOException();
        try(InputStream check=new FileInputStream(source)){
            if(kind(check)!=Kind.UNTAGGED)throw new IOException();
        }
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(source)));
            DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(target)))){
            if(in.readUnsignedShort()!=0xffd8)throw new IOException();
            out.writeShort(0xffd8);
            boolean added=false;
            int delta=0;
            long position=2,base=0;
            MpfPreview changed=null;
            for(int i=0;i<128;i++){
                int marker=in.readUnsignedShort();
                if(marker<0xff01||marker==0xffff||marker==0xffd9)throw new IOException();
                out.writeShort(marker);
                if(marker==0xffda){
                    if(!added)throw new IOException();
                    byte[] buf=new byte[65536];int n;
                    while((n=in.read(buf))!=-1)out.write(buf,0,n);
                    out.flush();
                    if(target.length()!=source.length()+delta)throw new IOException();
                    if(changed!=null)changed.validate(target,base+delta);
                    return;
                }
                int length=in.readUnsignedShort();
                if(length<2)throw new IOException();
                byte[] segment=new byte[length-2];in.readFully(segment);
                if(MpfPreview.marker(marker,segment)){
                    if(!added||changed!=null)throw new IOException();
                    base=position+8;
                    MpfPreview layout=MpfPreview.parse(segment);
                    layout.validate(source,base);
                    layout.grow(segment,delta);
                    changed=MpfPreview.parse(segment);
                }
                if(marker==0xffe1&&segment.length>=6&&segment[0]=='E'&&segment[1]=='x'&&segment[2]=='i'&&segment[3]=='f'&&segment[4]==0&&segment[5]==0){
                    if(added)throw new IOException();
                    int old=segment.length;
                    segment=append(segment,latitude,longitude);added=true;
                    delta=segment.length-old;
                }
                position+=length+2;
                out.writeShort(segment.length+2);out.write(segment);
            }
            throw new IOException();
        }
    }
}
