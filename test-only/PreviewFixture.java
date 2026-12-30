package dev.stillport;

import java.io.*;
import java.nio.*;
import java.util.Arrays;

/** A synthetic two-JPEG Lumix-style file for JVM and simulator tests. */
final class PreviewFixture {
    static final int PAYLOAD=86;
    static int index(byte[] jpeg){
        int offset=2;
        for(int i=0;i<64;i++){
            int type=jpeg[offset+1]&255,n=((jpeg[offset+2]&255)<<8)|(jpeg[offset+3]&255);
            if(type==0xe1&&jpeg[offset+4]=='E'&&jpeg[offset+5]=='x')return offset+n+2;
            if(n<2||type==0xda)break;
            offset+=n+2;
        }
        throw new AssertionError("No EXIF");
    }
    // Simulate a standard camera metadata packet preceding a primary+preview index.
    static byte[] withPacket(byte[] jpeg,ByteOrder order,String xml){
        int at=index(jpeg);
        byte[] data=xml.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        int growth=data.length+4;
        if(data.length>65533)throw new AssertionError();
        ByteBuffer b=ByteBuffer.allocate(jpeg.length+growth);
        b.put(jpeg,0,at);b.putShort((short)0xffe1);b.putShort((short)(data.length+2));b.put(data);
        b.put(jpeg,at,jpeg.length-at);
        if((jpeg[at+1]&255)==0xe2&&jpeg[at+4]=='M'){
            int sizeField=at+growth+8+50+4;
            b.order(order).putInt(sizeField,b.getInt(sizeField)+growth);
        }
        return b.array();
    }
    static String cameraPacket(){
        String head=UltraJpeg.XMP+"<?xpacket begin=\"\ufeff\" id=\"fixture\"?>\n"+
            "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\">\n"+
            "<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">\n"+
            "<rdf:Description rdf:about=\"\" xmlns:lab=\"urn:example:stillport\" lab:Shot=\"synthetic\"/>\n"+
            "</rdf:RDF>\n</x:xmpmeta>\n";
        String tail="<?xpacket end=\"w\"?>";
        char[] pad=new char[1020-(head+tail).getBytes(java.nio.charset.StandardCharsets.UTF_8).length];
        Arrays.fill(pad,' ');
        return head+new String(pad)+tail;
    }
    static byte[] padded(byte[] jpg,byte[] thumb,int wanted){
        int extra=wanted-(jpg.length+PAYLOAD+4+15+thumb.length+231);
        if(extra<4)throw new AssertionError();
        int offset=index(jpg);
        ByteBuffer b=ByteBuffer.allocate(jpg.length+extra);
        b.put(jpg,0,offset);
        // Valid opaque APP3 segments exercise full-size file I/O without
        // depending on a particular emulator JPEG compressor.
        while(extra>0){
            int n=extra<=65000?extra:60000;
            b.putShort((short)0xffe3).putShort((short)(n-2));b.position(b.position()+n-4);
            extra-=n;
        }
        b.put(jpg,offset,jpg.length-offset);
        return add(b.array(),thumb,ByteOrder.LITTLE_ENDIAN);
    }
    static byte[] add(byte[] jpg,byte[] thumb,ByteOrder order){
        int at=index(jpg),base=at+8,primary=jpg.length+PAYLOAD+4;
        int second=primary+15;
        byte[] data=new byte[second+thumb.length+231];
        System.arraycopy(jpg,0,data,0,at);
        ByteBuffer b=ByteBuffer.wrap(data);
        b.position(at);b.putShort((short)0xffe2).putShort((short)(PAYLOAD+2)).putInt(0x4d504600);
        b.order(order).putShort((short)(order==ByteOrder.LITTLE_ENDIAN?0x4949:0x4d4d)).putShort((short)42).putInt(8);
        b.putShort((short)3);
        b.putShort((short)0xb000).putShort((short)7).putInt(4).put(new byte[]{48,49,48,48});
        b.putShort((short)0xb001).putShort((short)4).putInt(1).putInt(2);
        b.putShort((short)0xb002).putShort((short)7).putInt(32).putInt(50);
        b.putInt(0);
        b.putInt(0x20030000).putInt(primary).putInt(0).putInt(0);
        b.putInt(0x10002).putInt(thumb.length).putInt(second-base).putInt(0);
        if(b.position()!=at+PAYLOAD+4)throw new AssertionError();
        b.put(jpg,at,jpg.length-at);
        System.arraycopy(thumb,0,data,second,thumb.length);
        data[data.length-10]=86;
        return data;
    }
}
