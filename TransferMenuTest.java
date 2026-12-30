package dev.stillport;

import java.io.*;
import static dev.stillport.OriginalRecoveryTest.check;

final class TransferMenuTest {
    final OriginalRecoveryTest a=new OriginalRecoveryTest();
    final Trial t=a.t;
    final Camera c=a.c;
    final ShotQueue q=a.q;
    final TransferMenu m;
    boolean visible=true;
    TransferMenuTest()throws Exception{
        t.shootingFixture=false;t.menuFixture=true;t.fileHint=""+t.smaller.length;
        c.info();m=new TransferMenu(c,q,()->visible);
    }
    String collect()throws Exception{return q.backfill(c,a.store,m.event,true,false,true);}
    void inspect()throws Exception{
        m.inspect();
        check(m.finished&&m.eligible&&m.canTry()&&t.keepAlives==1&&t.menuReads==2);
        check(m.controls==1&&m.available==1&&m.options==1&&m.playbackPreference);
        check(m.selection.equals("medium")&&m.names.toString().equals("[send_size]"));
        check(!m.summary().contains("PRIVATE")&&!m.summary().contains("QUEUE"));
        check(t.setupRequests==0&&t.gets==0&&t.plays==0&&t.receipts==0);
    }
    interface Action{void run()throws Exception;}
    static void refused(Action r)throws Exception{
        try{r.run();throw new AssertionError("should abort");}catch(IOException ok){}
    }
    public static void main(String[] args)throws Exception{
        CardPass card=new CardPass();
        card.request(130,true);
        check(card.inspecting(150)&&!card.inspecting(300130));
        card.request(200);check(!card.inspecting(201));
        card.request(230,true);card.clearRequest();check(!card.inspecting(231));
        TransferMenuTest x=new TransferMenuTest();
        x.inspect();check(!x.m.tryOnce(false)&&x.t.setupRequests==0);
        x.visible=false;check(!x.m.tryOnce(true)&&x.t.setupRequests==0);
        x=new TransferMenuTest();x.t.noRaw=true;x.c.info();
        x.m.inspect();check(x.m.finished&&!x.m.rawSupport&&!x.m.tryOnce(true)&&x.t.setupRequests==0);
        x=new TransferMenuTest();x.t.lostKeep=true;
        refused(x.m::inspect);check(!x.m.canTry()&&x.t.setupRequests==0);
        x=new TransferMenuTest();x.inspect();x.t.lostKeep=true;
        refused(x.m::keepAlive);check(!x.m.tryOnce(true)&&x.t.setupRequests==0);
        x=new TransferMenuTest();x.c.existing=true;
        refused(x.m::inspect);check(x.t.menuReads==0);
        x=new TransferMenuTest();x.c.model="S5";
        refused(x.m::inspect);check(!x.m.tryOnce(true)&&x.t.setupRequests==0);
        x=new TransferMenuTest();x.t.shootingFixture=true;
        refused(x.m::inspect);check(x.t.menuReads==0&&x.t.setupRequests==0);
        x=new TransferMenuTest();x.inspect();x.q.sequence++;
        check(!x.m.tryOnce(true)&&x.t.setupRequests==0);
        TransferMenuTest late=new TransferMenuTest();late.inspect();late.t.leaveOnState=late.t.states+2;
        refused(()->late.m.tryOnce(true));check(late.t.setupRequests==0&&!late.m.canTry());
        x=new TransferMenuTest();x.t.fixtureDefs="<camrply><result>ok</result><menuset><item id='send_size' cmd_mode='setsetting' cmd_type='send_PRIVATE_size' cmd_value='bad'/></menuset></camrply>";
        x.t.fixtureLive="err_param";x.m.inspect();
        check(!x.m.summary().contains("PRIVATE")&&x.m.names.size()==0&&x.m.selection.equals("unknown")&&x.t.setupRequests==0);
        System.out.println("PASS read-only, no support, expiry, lost link, unregistered, wrong model, shooting, new capture and sensitive menu data");
        x=new TransferMenuTest();x.inspect();x.t.setupReply="err_reject";
        check(!x.m.tryOnce(true)&&!x.m.tryOnce(true)&&x.t.setupRequests==1&&x.t.gets==0&&"Session lost".equals(x.c.stage));
        TransferMenuTest stale=new TransferMenuTest();stale.inspect();stale.t.switchDirectory=true;
        refused(()->stale.m.tryOnce(true));check(stale.m.unverified&&!stale.m.canTry()&&stale.t.gets==0);
        x=new TransferMenuTest();x.inspect();check(x.m.tryOnce(true)&&!x.m.unverified&&!x.m.tryOnce(true)&&x.t.refreshCaps==2);
        String reduced=x.collect();
        check(reduced.contains("1 checked • 0 new • 1 invalid • 3 unchecked")&&x.t.plainGets==1&&x.t.setupRequests==1);
        check(x.a.done.isEmpty()&&x.t.ranges==0&&x.t.receipts==0&&x.t.plays==0);
        x=new TransferMenuTest();x.inspect();x.t.newOffer=true;
        check(x.m.tryOnce(true)&&x.collect().equals("Size test • 4 checked • 4 new"));
        check(x.collect().endsWith("0 new")&&x.a.done.size()==4&&x.t.plainGets==4&&x.t.setupRequests==1);
        check(x.t.ranges==0&&x.t.receipts==0&&x.t.plays==0);
        System.out.println("PASS single confirmed request, rejection and directory change, one smaller copy stops, exact originals stored once");
    }
}
