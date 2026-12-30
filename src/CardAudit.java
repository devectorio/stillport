package dev.stillport;

import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.security.*;

/** Read-only gallery listing. Holds a view for this request, never logs card names
 * or constructs URLs. No playmode, settings, receipts, or delete operations. */
final class CardAudit {
    final Camera camera;
    final ShotQueue queue;
    final long event;
    final BooleanSupplier open;
    CardAudit(Camera c,ShotQueue q,BooleanSupplier active){
        camera=c;queue=q;event=q.sequence;open=active;
    }
    boolean current(){
        return open.getAsBoolean()&&!queue.closed&&queue.sequence==event&&queue.handled==event&&
                !camera.stopped&&camera.registered&&!camera.existing&&Signals.model(camera.model);
    }
    void guard()throws IOException{
        camera.check();
        if(!current())throw new InterruptedIOException();
    }
    void idle()throws Exception{
        guard();
        if(!Recovery.ready(camera)||!Signals.idle(camera.model,camera.mode,camera.sd))throw new Camera.LeftPlayback();
        guard();
    }
    static Map<String,Camera.Photo> singles(List<Camera.Photo> all){
        Map<String,Integer> count=new HashMap<>();
        for(Camera.Photo p:all)count.merge(ImportHistory.stem(p.name),1,Integer::sum);
        Map<String,Camera.Photo> only=new LinkedHashMap<>();
        for(Camera.Photo p:all){
            if(ImportHistory.single(p)&&count.get(ImportHistory.stem(p.name))==1)only.put(p.identity(),p);
        }
        return only;
    }
    Map<String,Camera.Photo> read()throws Exception{
        idle();
        if(!Recovery.idleTwice(camera,450))throw new Camera.LeftPlayback();
        guard();
        camera.items=camera.raw=camera.jpeg=0;
        List<Camera.Photo> all=camera.list(true,false,this::current);
        guard();
        if(camera.items!=camera.dlnaCount||camera.jpeg+camera.raw!=all.size())throw new IOException();
        idle();
        return singles(all);
    }
    // Pre-0.38 files have a verified length but no stored fingerprint. Only
    // compare on explicit review, streaming to a digest, never into the gallery.
    String originalDigest(Camera.Photo p)throws Exception{
        idle();
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        p.full.nativeCopy=true;
        camera.download(p,new OutputStream(){
            public void write(int b){hash.update((byte)b);}
            public void write(byte[] b,int i,int n)throws IOException{guard();hash.update(b,i,n);}
        },(received,total)->guard());
        guard();
        return Base64.getEncoder().encodeToString(hash.digest());
    }
    static boolean proofMatches(String proof,String fingerprint,long size,long card){
        if(size<128||card<128||fingerprint==null||fingerprint.length()!=44)return false;
        return (size==card&&("exact:"+fingerprint).equals(proof))
            ||(size>card&&("gps:"+fingerprint).equals(proof));
    }
}
