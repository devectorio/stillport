package dev.stillport;

import java.time.*;
import java.time.format.*;
import java.util.*;

/** At most one fix in volatile memory for this Bluetooth connection. No tracks. */
final class EarlyFix {
    private static final DateTimeFormatter EXIF=DateTimeFormatter.ofPattern("uuuu:MM:dd HH:mm:ss",Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT);
    private volatile Sample first;
    static final class Sample {
        final long time,seen;
        final double latitude,longitude;
        final ZoneId zone;
        Sample(long time,long seen,double latitude,double longitude,ZoneId zone){
            this.time=time;this.seen=seen;this.latitude=latitude;this.longitude=longitude;this.zone=zone;
        }
    }
    void clear(){first=null;}
    boolean hasFix(){return first!=null;}
    void observe(long time,long seen,double lat,double lon,float meters,ZoneId zone){
        if(first!=null||time<=0||seen<=0||time<seen-2000||time-seen>90000||zone==null||
                !(meters>0&&meters<=35&&Math.abs(lat)<=90&&Math.abs(lon)<=180))return;
        first=new Sample(time,seen,lat,lon,zone);
    }
    Sample forShot(String original,String offset){
        Sample sample=first;
        if(sample==null||original==null||original.length()!=19)return null;
        try{
            LocalDateTime stamp=LocalDateTime.parse(original,EXIF);
            ZoneOffset zone;
            if(offset!=null){
                if(!offset.matches("[+-][0-9]{2}:[0-9]{2}"))return null;
                zone=ZoneOffset.of(offset);
            }else{
                List<ZoneOffset> choices=sample.zone.getRules().getValidOffsets(stamp);
                if(choices.size()!=1)return null; // non-existent or ambiguous local clock
                zone=choices.get(0);
            }
            long capture=stamp.toInstant(zone).toEpochMilli();
            // Second-resolution EXIF. Allow initial low-power discovery time.
            long delay=sample.time-capture;
            if(capture<sample.seen-45000||delay<0||delay>=61000)return null;
            return sample;
        }catch(DateTimeException invalid){return null;}
    }
}
