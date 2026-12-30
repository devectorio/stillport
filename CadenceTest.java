package dev.stillport;
class CadenceTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        check(Cadence.emptyDelay(1,0,18000,false)==0);
        check(Cadence.emptyDelay(2,0,18000,false)==27000);
        check(Cadence.emptyDelay(3,0,18000,false)==72000);
        check(Cadence.emptyDelay(4,0,18000,true)==0);
        check(Cadence.emptyDelay(3,0,91000,false)==0);
        byte[] m={0,1,2,3,4,5};
        String known=Legacy.fingerprint(m);
        check(java.util.Arrays.equals(Legacy.filterData(false,false,known),m));
        m[0]=6;check(!java.util.Arrays.equals(Legacy.filterData(false,false,known),m));
        check(Legacy.filterData(true,false,"")[0]==3&&Legacy.filterData(false,true,"").length==1);
        check(Cadence.GPS_INTERVAL==5000&&Cadence.fresh(1000+2*Cadence.GPS_INTERVAL,1000));
        check(Cadence.instant(2000,20,true,2.5f)&&!Cadence.instant(2001,4,true,0));
        check(!Cadence.instant(-1,4,true,0)&&!Cadence.instant(500,21,true,0));
        check(Cadence.instant(1000,15,false,0)&&!Cadence.instant(1001,15,false,0));
        check(!Cadence.instant(500,10,true,22)&&!Cadence.instant(500,10,true,Float.NaN));
        check(!Cadence.instant(0,0,true,0)&&!Cadence.instant(1,Float.NaN,true,0));
        check(Cadence.expedited(300000,1,7,7)&&!Cadence.expedited(300001,1,7,7));
        check(!Cadence.expedited(200,1,8,7)&&!Cadence.expedited(1,5,7,7)&&!Cadence.expedited(1,1,-1,-1));
        Cadence warm=new Cadence();
        check(!warm.begin(0,false)&&warm.canBoost(31000));
        check(warm.begin(31000,true)&&!warm.canBoost(90000));
        check(!warm.begin(37000,false)&&!warm.begin(91000,false)&&warm.canBoost(122000));
        Cadence c=new Cadence();
        check(c.begin(0,true));check(!c.begin(6000,false));
        check(!c.begin(10000,true));check(!c.begin(11000,true));
        check(c.delay(12000)==19000&&c.delay(31000)==0);
        check(!c.begin(31000,true));check(c.begin(61000,true));
        check(Cadence.backoff(0)==0&&Cadence.backoff(1)==3500&&Cadence.backoff(3)==45000);
        check(Cadence.waitForWifi(5000,5000,45000)==40000);
        check(Cadence.waitForWifi(46000,5000,45000)==0);
        check(Cadence.waitForWifi(4379,0,0)==25621);
        check(Cadence.waitForWifi(30000,0,0)==0);
        check(Cadence.waitForWifi(50000,0,140000)==90000);
        check(Cadence.pauseDelay(8266,0,0)==21734);
        check(Cadence.pauseDelay(8266,0,45000)==36734);
        check(Cadence.BURST+Cadence.TAIL==60000&&Cadence.RECONNECT==120000);
        check(Cadence.retry(true,1,false,true)&&!Cadence.retry(true,2,false,true));
        check(!Cadence.retry(false,1,false,true)&&!Cadence.retry(true,1,true,true)&&!Cadence.retry(true,1,false,false));
        check(Cadence.channelHint(34,true,false,0,2412));
        check(Cadence.channelHint(37,true,false,0,5180));
        check(!Cadence.channelHint(33,true,false,0,2412));
        check(!Cadence.channelHint(37,false,false,0,2412));
        check(!Cadence.channelHint(37,true,true,0,2412));
        check(!Cadence.channelHint(37,true,false,1,2412));
        check(!Cadence.channelHint(37,true,false,0,-1));
        check(Cadence.fresh(16000,1000)&&!Cadence.fresh(16001,1000)&&!Cadence.fresh(1,0));
        System.out.println("PASS scan burst budget, rolling window, reconnect delay, queued Wi-Fi, GPS freshness");
    }
}
