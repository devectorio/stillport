package dev.stillport;
import android.app.*;
import android.content.*;
import static android.Manifest.permission.*;

// Only system lifecycle events and the app's visible activities can restore this opt-in.
public final class Resume extends BroadcastReceiver {
    static boolean enabled(Context c,SharedPreferences p){
        if(!p.getBoolean("keep21",false)||!p.contains("paired7")||p.contains("pending7"))return false;
        try{
            long since=p.getLong("enabledAt21",Long.MAX_VALUE);
            for(ApplicationExitInfo e:c.getSystemService(ActivityManager.class)
                    .getHistoricalProcessExitReasons(c.getPackageName(),0,10)){
                if(e.getTimestamp()<since)continue;
                if(e.getReason()==ApplicationExitInfo.REASON_USER_REQUESTED){
                    disable(p);return false;
                }
            }
        }catch(RuntimeException e){return false;}
        return true;
    }
    static void disable(SharedPreferences p){
        p.edit().remove("quick26").remove("due26").putBoolean("keep21",false).putString("linkStatus","Stopped").commit();
    }
    static boolean permitted(Context c,String permission){return c.checkSelfPermission(permission)==0;}
    static boolean location(Context c,boolean visible){
        return permitted(c,ACCESS_FINE_LOCATION)&&(visible||permitted(c,ACCESS_BACKGROUND_LOCATION));
    }
    static void resume(Context c,boolean visible){
        SharedPreferences p=c.getSharedPreferences("album",0);
        if(Link.live!=null){if(visible)Link.live.visibleAgain();return;}
        if(Transfer.live!=null||!enabled(c,p))return;
        if(!permitted(c,BLUETOOTH_CONNECT)||!permitted(c,BLUETOOTH_SCAN)||!permitted(c,NEARBY_WIFI_DEVICES)){
            p.edit().putString("linkStatus","Allow Nearby devices to resume").apply();return;
        }
        try{
            c.startForegroundService(new Intent(c,Link.class).setAction("Resume").putExtra("visible",visible));
        }catch(RuntimeException e){p.edit().putString("linkStatus","Android paused the link • open Stillport").apply();}
    }
    public void onReceive(Context c,Intent i){
        if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())||Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction()))
            resume(c,false);
    }
}
