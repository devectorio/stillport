package dev.stillport;
import java.util.ArrayDeque;

/** Monotonic timing only. Android may further throttle radio work. */
final class Cadence {
    static final long GPS_INTERVAL=5000;
    static final long BURST=6000, TAIL=54000, RECONNECT=120000, REST=45000;
    static final long SHOOT=30000, RETRY=90000;
    static long emptyDelay(int consecutive,long last,long now,boolean demand){
        if(demand||consecutive<2||now<last)return 0;
        return Math.max(0,(consecutive==2?REST:RETRY)-(now-last));
    }
    // On this Lumix the new-shot notification can arrive only after Wi-Fi is up.
    // Allow one additional *camera-requested* connection after a verified save.
    // It is never a timer that opens a new session by itself.
    static long nextNative(int empty,long observed,long now,boolean demand,long saved){
        boolean recent=saved>0&&now>=saved&&now-saved<=90000;
        return emptyDelay(empty,observed,now,demand||empty==2&&recent);
    }
    static boolean expedited(long elapsed,long start,int boot,int savedBoot){
        return boot>=0&&boot==savedBoot&&start>=0&&elapsed>=start&&elapsed-start<300000;
    }
    static boolean retry(boolean automatic,int checks,boolean recording,boolean recognized){
        return automatic&&checks==1&&!recording&&recognized;
    }
    private final ArrayDeque<Long> starts=new ArrayDeque<>();
    private long boostAfter;
    long delay(long now){
        while(!starts.isEmpty() && now-starts.peekFirst()>=31000) starts.removeFirst();
        return starts.size()<4?0:starts.peekFirst()+31000-now;
    }
    boolean canBoost(long now){
        return delay(now)==0&&now>=boostAfter&&starts.size()<2;
    }
    boolean begin(long now,boolean expected){
        if(delay(now)>0)throw new IllegalStateException();
        starts.addLast(now);
        if(!expected||now<boostAfter||starts.size()>3)return false;
        boostAfter=now+60000;
        return true;
    }
    static long backoff(int failures){
        return failures==0?0:failures==1?3500:failures==2?12000:45000;
    }
    static long waitForWifi(long now,long connected,long earliest){
        return Math.max(0,Math.max(earliest,connected+SHOOT)-now);
    }
    static long pauseDelay(long now,long connected,long earliest){
        // The camera may withdraw GPS about two seconds before powering down.
        return Math.max(2500,waitForWifi(now,connected,earliest));
    }
    static boolean channelHint(int api,boolean linked,boolean registration,int retries,int mhz){
        return api>=34&&linked&&!registration&&retries==0&&
            ((mhz>=2412&&mhz<=2472&&(mhz-2412)%5==0)||mhz==2484||
             (mhz>=5180&&mhz<=5885&&mhz%5==0));
    }
    // Bound displacement to about 5 m at the reported speed. Unknown speed gets a shorter window.
    static boolean instant(long age,float accuracy,boolean hasSpeed,float speed){
        return age>=0&&age<=2000&&accuracy>0&&accuracy<=20&&
            (hasSpeed?Float.isFinite(speed)&&speed>=0&&age*speed<=5000:age<=1000);
    }
    static boolean fresh(long now,long fix){
        return fix>0&&now>=fix&&now-fix<=15000;
    }
}
