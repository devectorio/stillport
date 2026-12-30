package dev.stillport;

import java.io.IOException;

// Incremental JPEG framing. Length-delimited segments (especially EXIF thumbnails)
// are opaque. Only an EOI in the primary codestream ends the frame.
final class Jpeg {
    private static final int START=0,SOI=1,PREFIX=2,CODE=3,HIGH=4,LOW=5,
        PAYLOAD=6,SCAN=7,ESCAPE=8,END=9;
    private int state,marker,length,left,scans;
    private long pos,entropy;
    long eoi=-1;
    int width,height;
    boolean soi;
    String decode="not run",error="";
    String report(long size){
        return "\nJPEG SOI "+(soi?"yes":"no")+" • primary EOI "+(eoi<0?"absent":"at byte "+eoi)+
            " • trailing "+(eoi<0?"unknown":size-eoi-2)+"\nFrame "+width+"×"+height+" • decode "+decode;
    }
    private void require(boolean ok,String message)throws IOException{
        if(!ok){error=message;throw new IOException(message);}
    }
    private boolean frame(){return marker==0xc0||marker==0xc1||marker==0xc2;}
    private void marker(int x)throws IOException{
        if(x==0xd9){
            require(scans>0&&entropy>0,"end before image data");
            eoi=pos-2;state=END;return;
        }
        require(x>=0xc0&&x!=0xd8&&(x<0xd0||x>0xd7)&&x!=0xff,"unexpected JPEG marker");
        marker=x;state=HIGH;
    }
    private void segmentEnd()throws IOException{
        if(frame())require(width>0&&height>0&&(long)width*height<=100000000L,"invalid dimensions");
        if(marker==0xda){
            require(width>0&&height>0&&++scans<=256,"invalid scan");
            state=SCAN;
        }else state=PREFIX;
    }
    void accept(byte[] data,int n)throws IOException{
        for(int i=0;i<n&&state!=END;i++){
            int x=data[i]&255;
            pos++;
            switch(state){
                case START:require(x==255,"missing SOI");state=SOI;break;
                case SOI:require(x==216,"missing SOI");soi=true;state=PREFIX;break;
                case PREFIX:require(x==255,"expected marker");state=CODE;break;
                case CODE:if(x!=255)marker(x);break;
                case HIGH:length=x<<8;state=LOW;break;
                case LOW:
                    length+=x;
                    require(length>=2,"invalid segment size");
                    if(frame())require(width==0&&length>=11,"invalid frame segment");
                    if(marker==0xda)require(length>=8,"invalid scan segment");
                    left=length-2;state=PAYLOAD;
                    if(left==0)segmentEnd();
                    break;
                case PAYLOAD:
                    int index=length-2-left;
                    if(frame()){
                        if(index==1)height=x<<8;
                        if(index==2)height+=x;
                        if(index==3)width=x<<8;
                        if(index==4)width+=x;
                        if(index==5)require(x>0&&length==8+3*x,"bad frame components");
                    }
                    if(marker==0xda&&index==0)require(x>0&&length==6+2*x,"bad scan components");
                    if(--left==0)segmentEnd();
                    break;
                case SCAN:if(x==255)state=ESCAPE;else entropy++;break;
                case ESCAPE:
                    if(x==0){entropy++;state=SCAN;}
                    else if(x>=0xd0&&x<=0xd7)state=SCAN;
                    else if(x!=255)marker(x);
                    break;
            }
        }
    }
    void finish(long bytes,long advertised)throws IOException{
        require(state==END,"missing primary JPEG end");
        require(eoi+2==bytes||advertised==bytes,"unverified trailer length");
    }
}
