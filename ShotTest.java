package dev.stillport;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
class ShotTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(144,96,1),"jpg",bytes);
        Trial t=new Trial(bytes.toByteArray());t.shootingFixture=true;
        Camera c=new Camera("192.168.54.1",t);
        c.connect("test");c.info();check(c.mode.equals("rec"));
        ShotQueue q=new ShotQueue();q.directory=ShotQueue.directory(c.capability);
        Set<String> done=new HashSet<>();
        boolean[] publish={false};
        ShotQueue.Store db=new ShotQueue.Store(){
            public boolean published(Camera.Photo p){return done.contains(p.identity());}
            public void publish(Camera.Photo p)throws Exception{
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                c.download(p,out,(a,b)->{});
                check(Arrays.equals(t.image,out.toByteArray()));
                if(publish[0])check(done.add(p.identity()));
            }
        };
        t.partial=true;
        for(int i=0;i<3;i++){
            try{q.receive(c,db,0);throw new AssertionError();}catch(Exception expected){}
            check(t.receipts==0&&done.isEmpty());
            t.partial=false;t.invalid=i==0;
        }
        publish[0]=true;
        q.receive(c,db,0);q.receive(c,db,0);q.receive(c,db,0);
        check(t.receipts==3&&done.size()==2&&t.plays==0);
        t.queueCount="0";q.receive(c,db,0);check(t.receipts==4&&done.size()==2);
        t.queueCount="";q.receive(c,db,0);check(t.receipts==5);
        t.queueResult="err_param";q.receive(c,db,0);check(t.receipts==6);
        t.queueCount="2";t.queueResult="ok";
        try{q.receive(c,db,0);throw new AssertionError();}catch(IOException expected){}
        int pages=t.pages;
        for(String result:new String[]{"err_busy","err_reject","err_auth","err_unknown"}){
            t.queueResult=result;
            try{q.receive(c,db,0);throw new AssertionError();}catch(IOException expected){}
            check(t.pages==pages&&t.receipts==6);
        }
        t.queueResult="ok";t.queueCount="1";
        int playBefore=t.plays;
        done.clear();
        check(q.backfill(c,db,0,true).contains("1 new"));
        check(q.backfill(c,db,0,false).contains("0 new"));
        check(t.receipts==6&&t.plays==playBefore);
        t.shootingFixture=false;
        check(q.backfill(c,db,0,true).equals("Card • 1 checked • 1 new"));
        check(q.backfill(c,db,0,true).equals("Card • 1 checked • 0 new"));
        check(!c.passiveImport&&t.plays==playBefore&&t.receipts==6);
        t.shootingFixture=true;
        t.shootingFixture=false;t.twoFiles=true;done.clear();
        ShotQueue.Store rejectFirst=new ShotQueue.Store(){
            public boolean published(Camera.Photo p)throws Exception{return db.published(p);}
            public void publish(Camera.Photo p)throws Exception{
                if(p.index==0){c.stage="Validate original";throw c.fault("invalid JPEG dimensions");}
                db.publish(p);
            }
        };
        String summary=q.backfill(c,rejectFirst,0,true);
        check(summary.contains("2 checked • 1 new • 1 invalid")&&done.size()==1&&t.receipts==6&&t.plays==0);
        t.twoFiles=false;t.shootingFixture=true;t.emptyQueue=true;t.queueCount="0";
        check(q.backfill(c,db,0,false).startsWith("No queued photos"));
        try{q.receive(c,db,0);throw new AssertionError();}catch(IOException expected){}
        check(t.receipts==6);t.emptyQueue=false;t.queueCount="1";
        ByteArrayOutputStream reduced=new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(36,24,1),"jpg",reduced);
        t.smaller=reduced.toByteArray();
        check(t.smaller.length<t.image.length);
        t.gets=0;t.smallLeft=1;t.drainOnRead=true;done.clear();
        q.receive(c,db,0);
        check(t.gets==2&&done.size()==1&&q.localOnly&&q.retried&&t.receipts==6);
        t.emptyQueue=false;t.queueCount="1";t.gets=0;t.smallLeft=2;done.clear();t.chunked=true;
        try{q.receive(c,db,0);throw new AssertionError();}catch(ShotQueue.OriginalMissing expected){}
        check(t.gets==2&&done.isEmpty()&&t.receipts==6);
        t.drainOnRead=false;t.emptyQueue=false;t.queueCount="1";
        q.sequence++;q.receive(c,db,0);check(t.receipts==6);
        check(t.ranges==2);q.sequence=0;
        check(Original.complete("bytes 0-5735935/5735936",5735936));
        for(String v:new String[]{"bytes 0-1/2","bytes 1-5735935/5735936","bytes 0-5735935/*","bytes 0-5735935/5735937","bytes 0-99999999999999999999/5735936",null})
            check(!Original.complete(v,5735936));
        check(Original.converted("DLNA.ORG_PN=JPEG_LRG;DLNA.ORG_CI=1;X=y"));
        check(!Original.converted("DLNA.ORG_PN=JPEG_LRG;DLNA.ORG_CI=0"));
        Original meta=new Original();meta.listed("http-get:*:image/jpeg:DLNA.ORG_OP=01;DLNA.ORG_CI=0","6000x4000");
        check(meta.explicitRange&&meta.matches(6000,4000)&&meta.matches(4000,6000)&&!meta.matches(3456,2592));
        meta.ranges("none");check(meta.noRange);
        t.emptyQueue=false;t.drainOnRead=false;t.queueCount="1";t.declared="144x96";
        t.ranges=t.gets=0;
        for(String failure:new String[]{"missing","part","wrong","converted","refuse","denied"}){
            // Independent server scenario.
            c.rangeRefused=false;t.rangeResponse=failure;t.smallLeft=2;
            try{q.receive(c,db,0);throw new AssertionError(failure);}catch(IOException expected){}
            check(done.isEmpty()&&t.receipts==6&&!c.rangeWorked);
        }
        t.rangeResponse="full";t.smallLeft=2;t.gets=0;
        q.receive(c,db,0);
        check(t.ranges==7&&t.gets==2&&done.size()==1&&t.receipts==7&&c.rangeWorked);
        q.receive(c,db,0);check(t.gets==2&&t.receipts==8);
        t.chunked=false;done.clear();q.receive(c,db,0);
        check(t.gets==3&&t.receipts==9);
        t.declared="6000x4000";done.clear();
        try{q.receive(c,db,0);throw new AssertionError();}catch(IOException expected){}
        check(done.isEmpty()&&t.receipts==9&&t.plays==0);
        t.declared="144x96";t.shootingFixture=false;t.smallLeft=0;t.chunked=true;
        t.metadataMode="same";c.passiveImport=true;check(Recovery.ready(c));
        Camera.Photo single=c.list(false,false).get(0);
        String originalUrl=single.url;
        for(String unsafe:new String[]{"same","changed","external","smaller"}){
            t.metadataMode=unsafe;
            check(!c.alternateOriginal(single)&&single.url.equals(originalUrl));
        }
        c.lookups=0;t.metadataMode="renewed";
        check(c.alternateOriginal(single)&&single.url.endsWith("a=3&b=2")&&t.plays==0);
        t.shootingFixture=true;
        try{c.alternateOriginal(single);throw new AssertionError();}catch(Camera.LeftPlayback expected){}
        check(t.plays==0);
        c.passiveImport=false;t.metadataMode="";
        // An unresolved first file cannot starve the next good shot or cause
        // the entire queue to be acknowledged.
        done.clear();t.rangeResponse="ignore";c.rangeWorked=false;
        t.smallLeft=2;t.twoFiles=true;t.queueCount="2";t.chunked=true;
        try{q.receive(c,db,0);throw new AssertionError();}catch(ShotQueue.OriginalMissing expected){}
        check(done.size()==1&&done.iterator().next().startsWith("DO100002")&&t.receipts==9);
        q.receive(c,db,0);check(t.receipts==10&&done.size()==2);
        ArrayList<Integer> order=new ArrayList<>();
        t.shootingFixture=false;
        ShotQueue.Store ordered=new ShotQueue.Store(){
            public boolean pending(Camera.Photo p){return p.index==1;}
            public boolean published(Camera.Photo p){order.add(p.index);return true;}
            public void publish(Camera.Photo p){throw new AssertionError();}
        };
        q.backfill(c,ordered,0,true);
        check(order.equals(Arrays.asList(1,0))&&t.receipts==10&&t.plays==0);
        System.out.println("PASS mixed queue • pending first, later original saved, no partial acknowledgment or duplicated save");
        System.out.println("PASS same-session metadata refresh • exact item, date, size, origin and Playback guards");
        System.out.println("PASS live full-range retry and session reuse, exact 206 / rejected partial, wrong total, converted, missing header, denied, resolution mismatch and duplicate");
        System.out.println("PASS no resize request, fixed + chunked smaller copies, empty queue after GET, full byte match, two failed sizes never published");
        for(String id:new String[]{"0","../outside","A&b","dir_id_mark_list",""}){
            c.capability.getElementsByTagName("dir").item(1).getAttributes().getNamedItem("object_id").setNodeValue(id);
            try{ShotQueue.directory(c.capability);throw new AssertionError();}catch(IOException expected){}
        }
        System.out.println("Shot queue passed • rec, originals, partial, invalid listing, unpublished, repeat, stale event, unsafe directory");
    }
}
