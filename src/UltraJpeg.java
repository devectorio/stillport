package dev.stillport;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;

/** Manual display enhancement, never a claim that additional exposures were captured.
 * Keep the base JPEG scans, color profile, EXIF and maker notes in the derivative.
 * The optional Lumix large thumbnail is replaced by the gain map in this file only.
 * Format: https://developer.android.com/media/platform/hdr-image-format */
final class UltraJpeg {
    static final String XMP="http://ns.adobe.com/xap/1.0/\0";
    static final String OPEN=XMP+"<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">"+
            "<rdf:Description rdf:about=\"\" xmlns:hdrgm=\"http://ns.adobe.com/hdr-gain-map/1.0/\" hdrgm:Version=\"1.0\" ";
    static final String END="</rdf:RDF></x:xmpmeta>";
    static final String MAP=OPEN+"hdrgm:GainMapMin=\"0\" hdrgm:GainMapMax=\"1\" hdrgm:Gamma=\"1\" "+
            "hdrgm:OffsetSDR=\"0\" hdrgm:OffsetHDR=\"0\" hdrgm:HDRCapacityMin=\"0\" "+
            "hdrgm:HDRCapacityMax=\"1\" hdrgm:BaseRenditionIsHDR=\"False\"/>"+END;
    static String front(int bytes){
        return OPEN+"xmlns:Container=\"http://ns.google.com/photos/1.0/container/\" "+
            "xmlns:Item=\"http://ns.google.com/photos/1.0/container/item/\" "+
            "xmlns:xmp=\"http://ns.adobe.com/xap/1.0/\" xmp:CreatorTool=\"Stillport display enhancement\">"+
            "<Container:Directory><rdf:Seq><rdf:li rdf:parseType=\"Resource\">"+
            "<Container:Item Item:Semantic=\"Primary\" Item:Mime=\"image/jpeg\"/></rdf:li>"+
            "<rdf:li rdf:parseType=\"Resource\"><Container:Item Item:Semantic=\"GainMap\" Item:Mime=\"image/jpeg\" "+
            "Item:Length=\""+bytes+"\"/></rdf:li></rdf:Seq></Container:Directory></rdf:Description>"+END;
    }
    // One standard XMP packet only. Insert a separate, first RDF description.
    // Keep the original namespace bindings, camera properties and packet wrapper.
    // Android uses the first packet it finds. Two independent packets lose HDR.
    static String merge(byte[] packet,int bytes)throws IOException{
        String base=front(bytes);
        if(packet==null)return base;
        String text=new String(packet,StandardCharsets.UTF_8);
        if(!text.startsWith(XMP)||!java.util.Arrays.equals(packet,text.getBytes(StandardCharsets.UTF_8)))
            throw new IOException("Expected standard XMP");
        String xml=text.substring(XMP.length()).trim();
        String ns="http://www.w3.org/1999/02/22-rdf-syntax-ns#";
        if(xml.contains("<!")||xml.contains("HasExtendedXMP")||xml.contains("xmp/extension")||
           xml.contains("hdr-gain-map")||xml.contains("photos/1.0/container/")||
           xml.contains("MotionPhoto")||xml.contains("MicroVideo")||xml.contains("GainMap")||
           xml.contains("GDepth:")||xml.contains("hdrgm:")||xml.contains("21496"))
            throw new IOException("Unsupported XMP container");
        int at=xml.indexOf("<rdf:RDF"),end=xml.indexOf('>',at);
        if(at<0||end<=at||at!=xml.lastIndexOf("<rdf:RDF")||xml.indexOf("</rdf:RDF>")<=end)
            throw new IOException("Not a single RDF packet");
        String desc=base.substring(base.indexOf("<rdf:Description "),base.indexOf(END));
        // The original XMP creator remains the only CreatorTool.
        desc=desc.replace(" xmp:CreatorTool=\"Stillport display enhancement\"","");
        String merged=xml.substring(0,end+1)+desc+xml.substring(end+1);
        try{
            // The input is at most one APP1 segment. Reject DTDs before parsing.
            javax.xml.parsers.DocumentBuilderFactory factory=javax.xml.parsers.DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setExpandEntityReferences(false);
            javax.xml.parsers.DocumentBuilder parser=factory.newDocumentBuilder();
            parser.setEntityResolver((a,b)->{throw new org.xml.sax.SAXException("External entity");});
            parser.setErrorHandler(new org.xml.sax.helpers.DefaultHandler(){
                public void error(org.xml.sax.SAXParseException e)throws org.xml.sax.SAXException{throw e;}
                public void fatalError(org.xml.sax.SAXParseException e)throws org.xml.sax.SAXException{throw e;}
            });
            org.w3c.dom.Document doc=parser.parse(new org.xml.sax.InputSource(new StringReader(merged)));
            org.w3c.dom.Element root=doc.getDocumentElement();
            org.w3c.dom.NodeList rdf=doc.getElementsByTagNameNS(ns,"RDF");
            if(!"adobe:ns:meta/".equals(root.getNamespaceURI())||
                !("xmpmeta".equals(root.getLocalName())||"xapmeta".equals(root.getLocalName()))||
                rdf.getLength()!=1||rdf.item(0).getParentNode()!=root)
                throw new IOException();
            org.w3c.dom.Node first=rdf.item(0).getFirstChild();
            if(!(first instanceof org.w3c.dom.Element)||!"Description".equals(first.getLocalName())||
               !ns.equals(first.getNamespaceURI())||!"1.0".equals(((org.w3c.dom.Element)first).getAttributeNS(
                   "http://ns.adobe.com/hdr-gain-map/1.0/","Version")))throw new IOException();
        }catch(Exception ignored){throw new IOException("Unrecognized XMP");}
        return XMP+merged;
    }
    private static byte[] xmp(String xml)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(bytes);
        byte[] raw=xml.getBytes(StandardCharsets.UTF_8);
        if(raw.length>65533)throw new IOException();
        out.writeShort(0xffe1);out.writeShort(raw.length+2);out.write(raw);
        return bytes.toByteArray();
    }
    // MP header for exactly two images. The secondary offset starts at "MM".
    static byte[] directory(int primary,int secondary,int origin){
        ByteBuffer b=ByteBuffer.allocate(90).order(ByteOrder.BIG_ENDIAN);
        b.putShort((short)0xffe2).putShort((short)88).putInt(0x4d504600);
        b.putShort((short)0x4d4d).putShort((short)42).putInt(8).putShort((short)3);
        b.putShort((short)0xb000).putShort((short)7).putInt(4).putInt(0x30313030);
        b.putShort((short)0xb001).putShort((short)4).putInt(1).putInt(2);
        b.putShort((short)0xb002).putShort((short)7).putInt(32).putInt(50).putInt(0);
        b.putInt(0x00030000).putInt(primary).putInt(0).putInt(0);
        b.putInt(0).putInt(secondary).putInt(primary-origin).putInt(0);
        return b.array();
    }
    static void range(RandomAccessFile in,OutputStream out,long at,long end)throws IOException{
        if(at<0||at>end||end>in.length())throw new IOException();
        in.seek(at);byte[] block=new byte[65536];
        while(at<end){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            int n=(int)Math.min(block.length,end-at);
            in.readFully(block,0,n);out.write(block,0,n);at+=n;
        }
    }
    static void pack(File source,File destination,byte[] map)throws IOException{
        if(source.getCanonicalFile().equals(destination.getCanonicalFile())||source.length()>134217728||
            map.length<128||map.length>16777216)throw new IOException();
        Jpeg jpg=new Jpeg();jpg.accept(map,map.length);jpg.finish(map.length,map.length);
        if(jpg.eoi+2!=map.length)throw new IOException();
        byte[] hdr=xmp(MAP),packet=null;
        int xmpStart=-1,xmpSize=0;
        try(RandomAccessFile in=new RandomAccessFile(source,"r")){
            if(in.readUnsignedShort()!=0xffd8)throw new IOException();
            int insert=-1,omit=0,exifEnd=-1,primary=(int)source.length();
            boolean scanned=false;
            for(int i=0;i<128;i++){
                int start=(int)in.getFilePointer(),m=in.readUnsignedShort();
                if(m==0xffda){scanned=true;break;}
                if(m<0xff01||m>=0xffff||m==0xffd9)throw new IOException();
                int n=in.readUnsignedShort()-2;if(n<0)throw new IOException();
                byte[] data=new byte[n];in.readFully(data);
                if(MpfPreview.hasOtherOffsets(m,data))throw new IOException();
                if(m==0xffe1){
                    if(n>=6&&data[0]=='E'&&data[1]=='x'&&data[2]=='i'&&data[3]=='f'&&data[4]==0&&data[5]==0){
                        if(exifEnd!=-1)throw new IOException();
                        exifEnd=(int)in.getFilePointer();
                    }else{
                        if(packet!=null||exifEnd<0||insert!=-1)throw new IOException();
                        packet=data;xmpStart=start;xmpSize=n+4;
                    }
                }
                if(MpfPreview.marker(m,data)){
                    if(insert!=-1||exifEnd<0)throw new IOException();
                    MpfPreview p=MpfPreview.parse(data);p.validate(source,start+8);
                    insert=start;omit=n+4;primary=p.primary;
                }
            }
            if(!scanned||exifEnd<0)throw new IOException();
            if(insert<0){
                insert=Math.max(exifEnd,xmpStart+xmpSize);
                in.seek(0);byte[] block=new byte[65536];Jpeg check=new Jpeg();int n;
                while((n=in.read(block))>0)check.accept(block,n);
                check.finish(primary,primary);if(check.eoi+2!=primary)throw new IOException();
            }
            byte[] meta=xmp(merge(packet,map.length+hdr.length));
            if(packet==null)xmpStart=insert;
            int directoryAt=insert-xmpSize+meta.length;
            int size=primary-omit-xmpSize+meta.length+90;
            try(OutputStream out=new BufferedOutputStream(new FileOutputStream(destination))){
                range(in,out,0,xmpStart);
                out.write(meta);
                range(in,out,xmpStart+xmpSize,insert);
                out.write(directory(size,map.length+hdr.length,directoryAt+8));
                range(in,out,insert+omit,primary);
                out.write(map,0,2);out.write(hdr);out.write(map,2,map.length-2);
            }
            if(destination.length()!=size+hdr.length+map.length)throw new IOException();
        }
    }
    private static final double[] linear=new double[256];
    static {
        for(int i=0;i<256;i++){
            double v=i/255.0;
            linear[i]=v<=0.04045?v/12.92:Math.pow((v+0.055)/1.055,2.4);
        }
    }
    // One stop at the lightest highlights. A smooth shoulder keeps darks and
    // most middle tones unchanged. No attempt to invent missing scene detail.
    static int highlight(int color){
        double r=linear[(color>>>16)&255],g=linear[(color>>>8)&255],b=linear[color&255];
        double light=.2126*r+.7152*g+.0722*b;
        double value=.84*light+.16*Math.max(r,Math.max(g,b));
        double x=Math.min(1,Math.max(0,(value-.18)/.80));
        return (int)Math.round(255*x*x*(3-2*x));
    }
}
