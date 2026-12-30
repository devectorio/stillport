package dev.stillport;

import java.util.Locale;
import java.util.regex.*;

/** A completed import is a fact even if the gallery no longer holds the file.
 * Only a separate, current, readable file can support a transfer receipt. */
final class ImportHistory {
    static boolean hold(boolean previouslyRemoved, boolean knownComplete, boolean legacyDone,
                        boolean rowRecorded, boolean hasLength, boolean unfinished, boolean pendingRow) {
        // Before 0.38 the URI/length pair could be written before publication.
        // Never upgrade an unfinished or explicitly pending operation into a success.
        return previouslyRemoved || knownComplete || legacyDone ||
                (rowRecorded && hasLength && !unfinished && !pendingRow);
    }
    static final Pattern NUMBER=Pattern.compile("(?i)(?:DO|P|_)([0-9]{3})([0-9]{4})[.]JPE?G");
    static String number(String name){
        Matcher m=NUMBER.matcher(name==null?"":name);
        return m.matches()?m.group(1)+"-"+m.group(2):"";
    }
    static String stamp(String date){
        if(date==null||date.length()<19||date.length()>36)return "";
        try{
            String part=date.substring(0,19);
            java.time.LocalDateTime d=java.time.LocalDateTime.parse(part);
            if(d.getYear()<1990||d.getYear()>2100)return "";
            return part.replace('T',' ');
        }catch(RuntimeException bad){return "";}
    }
    static String stem(String name){
        return name==null?"":name.replaceFirst("(?i)[.](JPE?G|RAW|RW2)$","").toUpperCase(Locale.ROOT)
                .replaceFirst("^(DO|DR|P|_)([0-9]{7})$","$2");
    }
    static boolean single(Camera.Photo p){
        return !p.raw&&!p.attached&&"CAM_ORG".equals(p.kind)&&p.size>=128&&p.size<=268435456
                &&!number(p.name).isEmpty()&&!stamp(p.date).isEmpty();
    }
}
