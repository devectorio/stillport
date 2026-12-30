package dev.stillport;

import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

final class OriginalRecoveryTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static byte[] image(int width)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width,width*2/3,1),"jpg",b);return b.toByteArray();
    }
    final Trial t=new Trial(image(300));
    final Camera c=new Camera("192.168.54.1",t);
    final ShotQueue q=new ShotQueue();
    final Set<String> done=new HashSet<>();
    ShotQueue.Store store=new ShotQueue.Store(){
        public boolean published(Camera.Photo p){return done.contains(p.identity());}
        public boolean pending(Camera.Photo p){return !published(p);}
        public void publish(Camera.Photo p)throws Exception{
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            c.download(p,out,(a,b)->{});
            check(Arrays.equals(out.toByteArray(),t.image)&&done.add(p.identity()));
        }
    };
    OriginalRecoveryTest()throws Exception{
        t.shootingFixture=true;t.smaller=image(90);t.smallLeft=100;t.chunked=true;t.rangeResponse="refuse";
        t.fourFiles=true;t.queueCount="4";t.declared="300x200";
        c.connect("test");c.info();q.directory=ShotQueue.directory(c.capability);
    }
    void recording()throws Exception{
        try{q.receive(c,store,0);throw new AssertionError();}catch(ShotQueue.OriginalMissing expected){}
        check(done.isEmpty()&&t.ranges==1&&t.gets==4&&t.receipts==0&&t.plays==0);
        check(c.rangeRefused&&!c.rangeWorked);
    }
    public static void main(String[] args)throws Exception{
        OriginalRecoveryTest a=new OriginalRecoveryTest();
        a.recording();
        String early=a.q.backfill(a.c,a.store,0,true,true);
        check(early.startsWith("Transfer queue • 4 checked • 0 new • 4 invalid")&&a.t.plays==0&&a.t.ranges==1&&a.t.receipts==0);
        a.t.shootingFixture=false;a.t.originalInPlayback=true;
        String first=a.q.backfill(a.c,a.store,0,true,true);
        check(first.equals("Card • 4 checked • 4 new")&&a.t.plays==1&&a.done.size()==4&&a.t.receipts==0);
        check(a.q.backfill(a.c,a.store,0,true,true).endsWith("0 new")&&a.t.plays==1&&a.t.ranges==1);
        System.out.println("PASS reduced queue → one 416 → idle Playback on same link → full originals, no duplicate, no send receipt");
        a=new OriginalRecoveryTest();a.recording();a.t.shootingFixture=false;
        String shortOnly=a.q.backfill(a.c,a.store,0,true,true);
        check(shortOnly.contains("4 invalid")&&a.done.isEmpty()&&a.t.plays==1&&a.t.ranges==1&&a.t.receipts==0);
        a=new OriginalRecoveryTest();a.t.shootingFixture=false;a.t.leaveOnState=a.t.states+3;
        try{a.q.backfill(a.c,a.store,0,true,true);throw new AssertionError();}catch(Camera.LeftPlayback expected){}
        check(a.t.plays==0&&a.t.gets==0);
        a=new OriginalRecoveryTest();a.t.shootingFixture=false;a.t.refusePlayback=true;
        try{a.q.backfill(a.c,a.store,0,true,true);throw new AssertionError();}catch(IOException expected){}
        check(a.t.plays==1&&a.t.gets==0&&a.c.stage.equals("Session lost"));
        a=new OriginalRecoveryTest();a.t.shootingFixture=false;
        try{a.q.backfill(a.c,a.store,1,true,true);throw new AssertionError();}catch(InterruptedIOException expected){}
        check(a.t.plays==0&&a.t.gets==0);
        System.out.println("PASS still reduced, rec at final state check, refusal and stale event stop safely");
        check(Original.fileSize(" 3416578 ")==3416578L);
        for(String bad:new String[]{"","0","-1","unknown","4294967295","18446744073709551615","268435457","1024, 1024","secret"})
            check(Original.fileSize(bad)==-1);
        a=new OriginalRecoveryTest();a.t.fileHint=""+a.t.smaller.length;
        try{a.q.receive(a.c,a.store,0);throw new AssertionError();}catch(ShotQueue.OriginalMissing expected){}
        check(a.t.plainGets==4&&a.t.ranges==0&&a.done.size()==0&&a.t.receipts==0&&a.t.plays==0);
        check(a.q.detail.contains("X-FILE_SIZE "+a.t.smaller.length+" (body)")&&a.q.detail.contains("camera supplied smaller file"));
        a.t.shootingFixture=false;a.t.unknownPlayback=true;a.t.originalInPlayback=true;a.t.fileHint=""+a.t.image.length;
        String recovered=a.q.backfill(a.c,a.store,0,true,true);
        check(recovered.equals("Card • 4 checked • 4 new")&&a.t.plainGets==8&&a.t.plays==1&&a.done.size()==4);
        check(a.q.backfill(a.c,a.store,0,true,true).endsWith("0 new")&&a.t.plainGets==8&&a.t.plays==1&&a.t.receipts==0);
        check(a.c.denied(Camera.safe("err_user_refused")));
        a=new OriginalRecoveryTest();a.t.shootingFixture=false;a.t.unknownPlayback=true;
        a.t.leaveOnState=a.t.states+5;
        try{a.q.backfill(a.c,a.store,0,true,true);throw new AssertionError();}catch(Camera.LeftPlayback expected){}
        check(a.t.plays==1&&a.t.gets==0&&a.t.receipts==0);
        System.out.println("PASS native GET, camera-sized reductions held without redundant requests, unknown response to idle-only card check, leave on shooting");
    }
}
