package dev.stillport;

import java.time.*;
import java.time.format.*;
import java.util.*;

/** A possible pair for the owner to review. A timestamp alone cannot prove that
 * two photos came from the same session. This class never holds coordinates. */
final class Burst {
    private static final DateTimeFormatter FORMAT=DateTimeFormatter
        .ofPattern("uuuu:MM:dd HH:mm:ss",Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
    static final class Stamp {
        final LocalDateTime time;
        final String camera, offset;
        Stamp(LocalDateTime t,String c,String o){time=t;camera=c;offset=o;}
        boolean same(Stamp other){
            return other!=null&&camera.equals(other.camera)&&offset.equals(other.offset)&&time.equals(other.time);
        }
    }
    static Stamp stamp(String date,String offset,String make,String model,String serial){
        if(date==null||date.length()!=19||make==null||model==null||
           make.trim().isEmpty()||model.trim().isEmpty())return null;
        try{
            LocalDateTime t=LocalDateTime.parse(date,FORMAT);
            if(t.getYear()<1990)return null;
            if(offset!=null){
                if(!offset.matches("[+-][0-9]{2}:[0-9]{2}"))return null;
                ZoneOffset.of(offset);
            }
            // Without an offset compare camera wall time only. Do not infer a
            // geographic time zone from the phone's current location.
            String camera=make.trim()+"\n"+model.trim()+"\n"+(serial==null?"":serial.trim());
            return new Stamp(t,camera,offset==null?"":offset);
        }catch(DateTimeException invalid){return null;}
    }
    static int seconds(Stamp shot,Stamp reference){
        if(shot==null||reference==null||!shot.camera.equals(reference.camera)
           ||!shot.offset.equals(reference.offset)||!shot.time.toLocalDate().equals(reference.time.toLocalDate()))return -1;
        int d=reference.time.toLocalTime().toSecondOfDay()-shot.time.toLocalTime().toSecondOfDay();
        return d>=1&&d<=60?d:-1;
    }
    static <T> T closest(Stamp shot,NavigableMap<LocalDateTime,List<T>> tagged,java.util.function.Function<T,Stamp> stamp){
        for(Map.Entry<LocalDateTime,List<T>> e:tagged.subMap(shot.time,false,shot.time.plusSeconds(60),true).entrySet()){
            T result=null;
            for(T ref:e.getValue())if(seconds(shot,stamp.apply(ref))>0){
                if(result!=null)return null; // two different references at the same second
                result=ref;
            }
            if(result!=null)return result;
        }
        return null;
    }
}
