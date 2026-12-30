package dev.stillport;

import java.util.ArrayList;
import java.util.Locale;

/** Hints for a camera-requested local-only join. No background scans or radio writes. */
final class QuickJoin {
    static final int WINDOW_MS=12000, WARM_WINDOW_MS=6000;
    static final int NORMAL=1500;
    static final int CACHE_MS=25000, HISTORY=3;
    static boolean usable(String value){
        if(value==null||!value.matches("(?i)[0-9a-f]{2}(:[0-9a-f]{2}){5}"))return false;
        int first=Integer.parseInt(value.substring(0,2),16);
        return (first&3)==0&&!"00:00:00:00:00:00".equals(value);
    }
    // Panasonic lists 2412–2462 MHz for TZ300. Don't assume that a phone can
    // specify all eleven. If it can't, use only channels actually seen here.
    static boolean cameraChannel(int f){return f>=2412&&f<=2462&&(f-2412)%5==0;}
    private static boolean valid(String name,String[] a){
        if(name==null||name.isEmpty()||name.indexOf('\n')>=0||a.length<3||a.length>4||
            !a[0].equals(name)||!usable(a[1])||!("1".equals(a[2])||"2".equals(a[2])))return false;
        if(a.length==4){
            if(!a[3].matches("[0-9]{4}(,[0-9]{4}){0,2}"))return false;
            for(String v:a[3].split(","))if(!cameraChannel(Integer.parseInt(v)))return false;
        }
        return true;
    }
    static String learned(String name,String ap,String previous){return learned(name,ap,previous,0);}
    static String learned(String name,String ap,String previous,int channel){
        if(name==null||name.isEmpty()||name.contains("\n")||!usable(ap))return "";
        String[] old=previous.split("\n",-1);
        boolean same=valid(name,old)&&old[1].equalsIgnoreCase(ap);
        String data=name+"\n"+ap.toLowerCase(Locale.ROOT)+"\n"+(same?"2":"1");
        ArrayList<String> list=new ArrayList<>();
        if(cameraChannel(channel))list.add(""+channel);
        if(same&&old.length==4)for(String v:old[3].split(","))
            if(!list.contains(v)&&list.size()<HISTORY)list.add(v);
        return list.isEmpty()?data:data+"\n"+String.join(",",list);
    }
    static String approved(String name,String record){
        if(record==null)return "";
        String[] a=record.split("\n",-1);
        return valid(name,a)&&"2".equals(a[2])?a[1]:"";
    }
    static int[] channels(String name,String record,int once,int cap){
        if(cap<=0)return new int[0];
        String[] a=record.split("\n",-1);
        if(valid(name,a)&&a.length==4){
            String[] observed=a[3].split(",");
            int[] f=new int[Math.min(observed.length,cap)];
            for(int i=0;i<f.length;i++)f[i]=Integer.parseInt(observed[i]);
            return f;
        }
        if(cameraChannel(once))return new int[]{once};
        if(cap<11)return new int[0];
        int[] allowed=new int[11];
        for(int i=0;i<11;i++)allowed[i]=2412+5*i;
        return allowed;
    }
    static boolean use(boolean enabled,boolean nativeLink,boolean pairing,boolean precise,int recoveries){
        return enabled&&nativeLink&&!pairing&&precise&&recoveries==0;
    }
    static boolean allowFallback(boolean targeted,boolean timedOut,boolean cancelled,boolean rejected,boolean connected){
        return targeted&&timedOut&&!cancelled&&!rejected&&!connected;
    }
    static boolean recent(long now,long joined){
        return joined>0&&now>=joined&&now-joined<CACHE_MS;
    }
    // On a real TZ300, 3500 ms added two seconds to a cold join and
    // immediately requesting a freshly stopped AP led to an OS refusal.
    // A camera-ready or new-photo signal always shortens the settling time.
    static int guard(boolean ready){return ready?0:NORMAL;}
    static int window(boolean warm,boolean target){
        return warm&&target?WARM_WINDOW_MS:WINDOW_MS;
    }
    static String seconds(long ms){return String.format(Locale.ROOT,"%.1f s",ms/1000d);}
}
