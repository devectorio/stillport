package dev.stillport;

import java.util.*;

// Only public profile identifiers and a very small state vocabulary leave this class.
final class Signals {
    static final String SESSION="054ac620-3214-11e6-ac0d-0002a5d5c51b";
    static final String PROFILE="1fe71b85-8344-4e6a-bf1a-ac7acdb3f8af";
    static final int COMPANY=0x003a;
    final TreeSet<String> services=new TreeSet<>(),fields=new TreeSet<>();
    int totalServices,totalFields,seen,changes;
    String transitions="",last="",result="not inspected";
    boolean named,session,modern,layout;
    long started;
    static boolean model(String s){
        return s!=null&&s.toUpperCase(Locale.ROOT).matches(".*(?:TZ300|ZS300).*");
    }
    static boolean candidate(boolean name,boolean classic,boolean newer,byte[] data){
        return name||classic||newer;
    }
    static int code(byte[] m){
        return m!=null&&m.length==6&&(m[0]&255)<=10?m[0]&255:-1;
    }
    static boolean pairing(boolean name,boolean service,byte[] manufacturer){
        return name&&service&&code(manufacturer)==3;
    }
    void observe(boolean name,boolean classic,boolean newer,byte[] m,long now){
        if(seen++==0)started=now;
        named|=name;session|=classic;modern|=newer;
        layout|=m!=null&&m.length==6;
        int k=code(m);
        String state=k<0?"unknown":String.format(Locale.ROOT,"%02X",k);
        if(!state.equals(last)){
            last=state;
            if(changes++<12)transitions+=(transitions.isEmpty()?"":" → ")+state+" @"+((now-started)/1000)+"s";
        }
    }
    void service(UUID id){
        totalServices++;
        String p=id.toString().substring(0,8);
        if(p.matches("054ac620|1fe71b85|1d74afe0|34738720|5ae57260|7be5faae|6b005f20"))services.add(p);
    }
    void characteristic(UUID id,int properties){
        totalFields++;
        String p=id.toString().substring(0,8);
        if(p.matches("8d08a420|cd7a71a0|e182ec4[0-3]|0d6f1880|18345be[01]|96c82c33|a31a7a87|e206a5c0|c97cf1a5|e1392720|daff1bc0|ead55e60|7be5fd56|7be5fe6e|03e23a31|37701b80|48669da0|da534d0a|d611b4a0|4cf487c0"))
            fields.add(p+" "+((properties&2)>0?"R":"")+((properties&12)>0?"W":"")+((properties&48)>0?"N":""));
    }
    String report(){
        return "Stillport 0.42 • Bluetooth check\nModel name match: "+named+
            "\nSession UUID advertised: "+session+" • newer profile: "+modern+
            "\nPanasonic 6-byte layout: "+layout+" • observations: "+seen+
            "\nAdvertised codes (unverified): "+(transitions.isEmpty()?"none":transitions)+
            "\nGATT: "+result+"\nKnown services ("+totalServices+" total): "+services+
            "\nKnown characteristics ("+totalFields+" total): "+fields+
            "\nR read • W write • N notify/indicate capabilities. No values accessed.";
    }
    static boolean idle(String model,String mode,String sd){
        return model!=null&&model.matches("(?i)(DC-)?(TZ300|ZS300)")&&"play".equalsIgnoreCase(mode)&&"off".equals(sd);
    }
}
