package dev.stillport;

import android.os.SystemClock;

// Process-only counters. No periodic work, identifiers, signals or coordinates.
final class PowerStats {
    static final PowerStats app=new PowerStats();
    static final class Span {
        long since=-1,total;
        int starts;
        void start(){if(since<0){starts++;since=SystemClock.elapsedRealtime();}}
        void stop(){if(since>=0){total+=SystemClock.elapsedRealtime()-since;since=-1;}}
        String report(){return starts+" starts / "+(total+(since<0?0:SystemClock.elapsedRealtime()-since))+" ms"+(since<0?"":" active");}
    }
    final Span gps=new Span(),lock=new Span(),low=new Span(),boost=new Span();
    int results,scanTimers,locations,gpsWrites;
    final java.util.concurrent.atomic.AtomicInteger requests=new java.util.concurrent.atomic.AtomicInteger();
    String report(){
        return "\nProcess totals • elapsed, not CPU time\nScan low "+low.report()+" • faster "+boost.report()
            +"\nScan callbacks "+results+" • scan timer callbacks "+scanTimers
            +"\nLocation "+gps.report()+" • samples "+locations+" • GPS writes "+gpsWrites
            +"\nWi-Fi requests "+requests.get()+" • CPU lock "+lock.report();
    }
}
