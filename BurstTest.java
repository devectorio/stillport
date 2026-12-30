package dev.stillport;
import java.util.*;
import java.time.*;
final class BurstTest {
    static Burst.Stamp sample(String time){
        return Burst.stamp("2026:12:30 "+time,"+07:00","Panasonic","DC-TZ300",null);
    }
    static void yes(boolean check){if(!check)throw new AssertionError();}
    public static void main(String[] args){
        Burst.Stamp a=sample("13:20:00"),b=sample("13:20:30"),c=sample("13:21:00");
        yes(Burst.seconds(a,b)==30&&Burst.seconds(a,c)==60&&Burst.seconds(a,a)<0&&Burst.seconds(a,sample("13:21:01"))<0);
        yes(Burst.seconds(b,a)<0&&Burst.seconds(sample("23:59:58"),sample("00:00:01"))<0);
        yes(sample("13:62:00")==null&&Burst.seconds(null,b)<0);
        String date="2026:12:30 13:20:05";
        String[][] invalid={{null,"Panasonic","DC-TZ300",null},{"+06:00","Panasonic","DC-TZ300",null},{"+07:00","Panasonic","DC-ZS300",null},
            {"+07:00","Panasonic","DC-TZ300","different"},{"+07:00",null,"DC-TZ300",null},{"+07:00","Panasonic","",null},{"+30:00","Panasonic","DC-TZ300",null}};
        for(String[] row:invalid)yes(Burst.seconds(a,Burst.stamp(date,row[0],row[1],row[2],row[3]))<0);
        TreeMap<LocalDateTime,List<Burst.Stamp>> refs=new TreeMap<>();
        refs.put(c.time,List.of(c));refs.put(b.time,List.of(b));yes(Burst.closest(a,refs,r->r)==b);
        refs.put(b.time,List.of(b,b));yes(Burst.closest(a,refs,r->r)==null);
        yes(Burst.closest(b,refs,r->r)==c);
        yes(Burst.stamp(date,null,"a","b",null).same(Burst.stamp(date,null,"a","b",null)));
        String pending="DO1030822.JPG|2026-12-30T13:20:05|5933056";
        yes(CardOriginal.identities("P1030822.JPG",5933056,date,null,"Panasonic","DC-TZ300").contains(pending));
        yes(CardOriginal.identities("_1030822.JPG",5933056,date,"+07:00","Panasonic","ZS300").contains(pending));
        for(String other:new String[]{"P1030821.JPG","DS1030822.JPG","P1030822.RW2","P1030822 (1).JPG","../P1030822.JPG",null})
            yes(!CardOriginal.identities(other,5933056,date,null,"Panasonic","DC-TZ300").contains(pending));
        yes(!CardOriginal.identities("P1030822.JPG",2934274,date,null,"Panasonic","DC-TZ300").contains(pending));
        yes(!CardOriginal.identities("P1030822.JPG",5933056,"2026:12:30 13:20:06",null,"Panasonic","DC-TZ300").contains(pending));
        yes(!CardOriginal.identities("P1030822.JPG",5933056,date,null,"Panasonic","OTHER").contains(pending));
        System.out.println("PASS card original matching, DCF numbering, model, date, exact length, wrong and reduced files");
        System.out.println("PASS early photo matching, clock, model, serial, offset and conflicting reference guards");
    }
}
