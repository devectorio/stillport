package dev.stillport;
import java.util.*;
import java.io.*;
import java.security.*;
import static dev.stillport.OriginalRecoveryTest.check;
final class ImportHistoryTest {
    static Camera.Photo jpeg(String name){
        Camera.Photo p=new Camera.Photo();
        p.name=name;p.kind="CAM_ORG";p.date="2026-01-01T10:00:00";p.size=800;
        return p;
    }
    public static void main(String[] args)throws Exception{
        check(ImportHistory.hold(false,false,false,true,true,false,false));
        check(ImportHistory.hold(false,false,true,false,false,false,false));
        check(!ImportHistory.hold(false,false,false,true,true,true,false));
        check(!ImportHistory.hold(false,false,false,true,true,false,true));
        check(!ImportHistory.hold(false,false,false,false,false,false,false));
        check(ImportHistory.hold(true,false,false,false,false,true,true));
        check(ImportHistory.hold(false,true,false,false,false,false,false));
        System.out.println("PASS pre-upgrade receipts, missing files, interrupted imports and interrupted restores");
        Trial t=new Trial(OriginalRecoveryTest.image(240));t.shootingFixture=true;t.fourFiles=true;t.queueCount="4";
        Camera c=new Camera("192.168.54.1",t);c.connect("fixture");c.info();
        ShotQueue q=new ShotQueue();q.directory=ShotQueue.directory(c.capability);
        Set<String> have=new HashSet<>(),held=new HashSet<>();
        held.add("DO100001.JPG");held.add("DO100003.JPG");
        ShotQueue.Store store=new ShotQueue.Store(){
            public boolean removed(Camera.Photo p){return held.contains(p.name);}
            public boolean published(Camera.Photo p){return have.contains(p.identity());}
            public void publish(Camera.Photo p)throws Exception{
                if(removed(p))throw new AssertionError("restored without selection");
                c.download(p,new ByteArrayOutputStream(),(n,all)->{});
                check(have.add(p.identity()));
            }
        };
        q.receive(c,store,0);
        check(have.size()==2&&t.gets==2&&t.receipts==0&&q.leftOff==2);
        q.receive(c,store,0);check(t.gets==2&&t.receipts==0&&t.plays==0);
        t.shootingFixture=false;
        check(q.backfill(c,store,0,true).contains("0 new • 2 left off phone"));
        held.remove("DO100001.JPG");
        check(q.backfill(c,store,0,true).contains("1 new • 1 left off phone"));
        check(t.receipts==0&&t.gets==3&&have.size()==3);
        System.out.println("PASS mixed delivery, no false receipt, repeated card checks and one explicit re-import");
        Camera.Photo a=jpeg("DO1000001.JPG"),b=jpeg("DO1000002.JPG"),raw=jpeg("DR1000001.RW2");
        raw.kind="CAM_RAW";raw.raw=true;
        check(ImportHistory.number(a.name).equals("100-0001"));
        check(CardAudit.singles(Arrays.asList(a,raw,b)).size()==1);
        check(CardAudit.singles(Arrays.asList(a,a)).isEmpty());
        a.attached=true;
        check(!ImportHistory.single(a)&&!ImportHistory.single(jpeg("path.JPG")));
        CardAudit audit=new CardAudit(c,q,()->true);
        c.passiveImport=true;
        audit.read();
        int pages=t.pages;
        Camera.Photo current=c.list(false,false).get(0);
        String proof=audit.originalDigest(current);
        String expect=Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(t.image));
        check(expect.equals(proof));
        check(CardAudit.proofMatches("exact:"+proof,expect,t.image.length,t.image.length));
        check(!CardAudit.proofMatches("exact:"+proof,expect,t.image.length-1,t.image.length));
        check(!CardAudit.proofMatches("exact:"+proof,expect.substring(1)+"x",t.image.length,t.image.length));
        check(CardAudit.proofMatches("gps:"+proof,expect,t.image.length+256,t.image.length));
        t.shootingFixture=true;
        try{audit.read();throw new AssertionError();}catch(Camera.LeftPlayback wait){}
        check(t.pages==pages+1&&t.receipts==0&&t.plays==0);
        q.sequence++;
        try{audit.guard();throw new AssertionError();}catch(InterruptedIOException ok){}
        System.out.println("PASS exact file checks, altered content, RAW pair, group, duplicate and shooting guards");
        String name="Fixture",ap="10:00:00:00:00:01";
        String one=QuickJoin.learned(name,ap,""),two=QuickJoin.learned(name,ap,one);
        check(QuickJoin.approved(name,one).isEmpty()&&QuickJoin.approved(name,two).equals(ap));
        check(QuickJoin.approved("Other",two).isEmpty());
        check(QuickJoin.approved(name,QuickJoin.learned(name,"10:00:00:00:00:02",two)).isEmpty());
        for(String v:new String[]{"","02:00:00:00:00:00","ff:ff:ff:ff:ff:ff","00:00:00:00:00:00","abc","01:00:00:00:00:00"})
            check(!QuickJoin.usable(v));
        check(!QuickJoin.use(false,true,false,true,0)&&!QuickJoin.use(true,true,true,true,0)
                &&!QuickJoin.use(true,true,false,false,0)&&!QuickJoin.use(true,true,false,true,1));
        check(QuickJoin.use(true,true,false,true,0));
        for(int i=0;i<32;i++)check(QuickJoin.allowFallback((i&1)!=0,(i&2)!=0,(i&4)!=0,(i&8)!=0,(i&16)!=0)==(i==3));
        System.out.println("PASS stable AP only, privacy, ordinary fallback on silence only, no retry after refusal");
    }
}
