package dev.stillport;

import java.util.*;
import java.util.regex.*;
import java.time.format.DateTimeFormatter;

/** Match a user-selected card file to an existing pending DIDL identity only.
 * A DCF name is never used to construct a network request. */
final class CardOriginal {
    private static final Pattern DCF=Pattern.compile("(?i)^[P_]([0-9]{7})[.]JPG$");
    static String number(String name){
        if(name==null)return null;
        Matcher m=DCF.matcher(name);return m.matches()?m.group(1):null;
    }
    static Set<String> identities(String name,long size,String date,String offset,String make,String model){
        String digits=number(name);
        if(digits==null||size<128||size>268435456||make==null||
           !make.trim().equalsIgnoreCase("Panasonic")||model==null||
           !model.trim().matches("(?i)(DC-)?(TZ300|ZS300)"))return Collections.emptySet();
        Burst.Stamp stamp=Burst.stamp(date,offset,make,model,null);
        if(stamp==null)return Collections.emptySet();
        String iso=stamp.time.format(DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss",Locale.ROOT));
        Set<String> answers=new LinkedHashSet<>();
        for(String clock:new String[]{iso,iso+".000"}){
            String key="DO"+digits+".JPG|"+clock;
            answers.add(key+"|"+size);
            if(!stamp.offset.isEmpty())answers.add(key+stamp.offset+"|"+size);
        }
        return answers;
    }
}
