package dev.stillport;

import java.util.regex.*;

/** DLNA original resource hints and one-file HTTP range validation.
 * Never use a size returned by a smaller GET to revise the card's expected size. */
final class Original {
    private static final Pattern DIMENSIONS=Pattern.compile("(?i)([1-9][0-9]{0,4})x([1-9][0-9]{0,4})");
    private static final Pattern RANGE=Pattern.compile("(?i)bytes +0-([0-9]{1,12})/([0-9]{1,12})");
    private static final Pattern OP=Pattern.compile("(?:^|[:;])DLNA[.]ORG_OP=[01]([01])(?:;|$)",Pattern.CASE_INSENSITIVE);
    static boolean converted(String features){
        if(features==null)return false;
        for(String token:features.split("[;:]"))if("DLNA.ORG_CI=1".equalsIgnoreCase(token.trim()))return true;
        return false;
    }
    static boolean complete(String header,long size){
        if(header==null||size<=0)return false;
        Matcher match=RANGE.matcher(header.trim());
        return match.matches()&&Long.parseLong(match.group(1))==size-1&&Long.parseLong(match.group(2))==size;
    }
    // A camera may advertise a different length for its actual response.
    // Record only a bounded integer. This must never change the card length.
    static long fileSize(String raw){
        if(raw==null||!raw.trim().matches("[1-9][0-9]{0,8}"))return -1;
        long v=Long.parseLong(raw.trim());
        return v<=268435456?v:-1;
    }
    boolean nativeCopy;
    int width,height;
    boolean explicitRange,noRange,retry;
    void listed(String protocol,String dimensions){
        Matcher res=DIMENSIONS.matcher(dimensions.trim());
        if(res.matches()){width=Integer.parseInt(res.group(1));height=Integer.parseInt(res.group(2));}
        Matcher seek=OP.matcher(protocol);
        if(seek.find()){explicitRange=seek.group(1).equals("1");noRange=!explicitRange;}
    }
    void ranges(String accept){
        if(accept==null)return;
        if("none".equalsIgnoreCase(accept.trim())){explicitRange=false;noRange=true;}
        if("bytes".equalsIgnoreCase(accept.trim())){explicitRange=true;noRange=false;}
    }
    boolean matches(int w,int h){
        return width==0||width==w&&height==h||width==h&&height==w;
    }
    String description(){
        return (width==0?"":" • expected "+width+"×"+height)+" • byte seek "+
            (explicitRange?"yes":noRange?"no":"unknown")+(retry?" • requested whole range":"");
    }
}
