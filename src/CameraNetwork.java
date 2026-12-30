package dev.stillport;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

final class CameraNetwork {
    final String name,description;
    final boolean empty;
    CameraNetwork(String n,String d,boolean e){name=n;description=d;empty=e;}
    static CameraNetwork parse(byte[] b){
        int len=b==null?0:b.length;
        String d="bytes "+len;
        if(len==0||len>65)return new CameraNetwork("",d+" • "+(len==0?"empty":"oversize"),len==0);
        int n=len;
        while(n>0&&b[n-1]==0)n--;
        d+=" • NUL "+(len-n);
        int end=n;
        while(n>0&&(b[n-1]&255)==255)n--;
        d+=" • FF "+(end-n);
        if(n==0)return new CameraNetwork("",d+" • empty",true);
        int start=0;
        if((b[0]&255)<32){
            if(b[0]==n-1&&n>2){start=1;d+=" • length prefix";}
            else if((b[0]==0||b[0]==1)&&n>1){start=1;d+=" • marker prefix";}
        }
        if(n-start>32)return new CameraNetwork("",d+" • too long",false);
        for(int i=start;i<n;i++)if(b[i]<32||b[i]>126)return new CameraNetwork("",d+" • non-text",false);
        String value=new String(b,start,n-start,StandardCharsets.US_ASCII);
        return new CameraNetwork(value,d+" • text "+(n-start),false);
    }
    boolean matches(String saved){return !name.isEmpty()&&name.equals(saved);}
    boolean candidate(){return name.matches("(?i)(?:DC-)?(?:TZ300|ZS300)[-_][A-Z0-9_-]{2,22}");}
    boolean retry(int status,int attempt){return attempt<3&&((status==0&&empty)||status==132);}
    String comparison(String saved){
        return matches(saved)?"exact":saved.isEmpty()?"no saved name":name.isEmpty()?"unavailable":
            name.equalsIgnoreCase(saved)?"case differs":name.trim().equals(saved.trim())?"spacing differs":"different";
    }
}
