package dev.stillport;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.*;
import android.net.wifi.*;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import static android.view.ViewGroup.LayoutParams.*;

public class Main extends Activity {
    static final int ink=0xff0c1213,panel=0xff172123,mint=0xffb4f4cd,white=0xfff4f7f6,gray=0xffa7baba,amber=0xffffb473;
    Home home;
    final Runnable pulse=new Runnable(){public void run(){
        if(home!=null)home.refresh();
        if(visible)ui.postDelayed(this,1200);
    }};
    Album album;
    ConnectivityManager cm;
    ConnectivityManager.NetworkCallback callback;
    Handler ui=new Handler(Looper.getMainLooper());
    ExecutorService worker=Executors.newSingleThreadExecutor();
    Camera cam;
    EditText ssid,password;
    CheckBox raw,play,existing,automatic;
    TextView title,detail,state,history;
    Button sync,inspect,demo,manual,report,sample,compat,direct,ble,arm,gps;
    boolean single,legacy,fromLauncher,forceDirect,automaticRun;
    boolean launcher(Intent i){return Intent.ACTION_MAIN.equals(i.getAction())&&i.hasCategory(Intent.CATEGORY_LAUNCHER);}
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==CardImport.PICK&&home!=null)CardImport.picked(home,result,data);
    }
    public void onNewIntent(Intent i){
        super.onNewIntent(i);fromLauncher=launcher(i)&&!visible;
    }
    public void onResume(){
        super.onResume();
        Resume.resume(this,true);
        if(!album.prefs.getBoolean("keep21",false)&&Link.live==null&&fromLauncher&&!active&&!waiting&&Transfer.live==null&&automatic.isChecked()&&ssid.length()>0){
            home.toggle(true);automaticRun=true;forceDirect=false;legacy=false;single=false;start(false);
        }
        fromLauncher=false;
    }
    ProgressBar bar;
    LinearLayout columns,left,right;
    ScrollView scroll;
    boolean active,probe,testing,waiting;
    volatile boolean visible;
    public void onStart(){
        super.onStart();visible=true;ui.post(pulse);
        if(!album.prefs.contains("success18")&&"Up to date".equals(album.prefs.getString("result",""))&&album.prefs.getLong("lastTime",0)>0)
            album.prefs.edit().putLong("success18",album.prefs.getLong("lastTime",0)).apply();
        Transfer.view=new java.lang.ref.WeakReference<>(this);
        if(Transfer.live!=null)render(Transfer.live);
        else if(!active&&album.prefs.contains("result")) {
            diagnostic=album.prefs.getString("report","");
            update("●   LAST SESSION",album.prefs.getString("result",""),album.prefs.getString("message",""));
        }
    }
    int token;
    String diagnostic="No checks yet.",id;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    GradientDrawable fill(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    <T extends View>T add(LinearLayout parent,T v,int top,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(MATCH_PARENT,height<0?height:dp(height));
        lp.topMargin=dp(top);parent.addView(v,lp);return v;
    }
    LinearLayout stack(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    LinearLayout card(LinearLayout parent){
        LinearLayout l=add(parent,stack(),14,WRAP_CONTENT);
        l.setPadding(dp(20),dp(18),dp(20),dp(20));l.setBackground(fill(panel,24));return l;
    }
    TextView label(LinearLayout l,String s,int size,int color,int margin){
        TextView v=add(l,new TextView(this),margin,WRAP_CONTENT);
        v.setText(s);v.setTextColor(color);v.setTextSize(size);v.setLineSpacing(dp(2),1);
        if(size>=20||size<=12)v.setTypeface(Typeface.create("sans-serif-medium",0));
        if(size<=12)v.setLetterSpacing(.10f);
        return v;
    }
    Button button(LinearLayout l,String text,boolean primary,Runnable task){
        Button b=add(l,new Button(this),12,WRAP_CONTENT);b.setMinHeight(dp(52));b.setAllCaps(false);
        b.setText(text);b.setTextSize(16);b.setTextColor(primary?ink:mint);
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x44889999),fill(primary?mint:0xff243536,18),null));
        b.setOnClickListener(v->task.run());return b;
    }
    EditText input(String hint,boolean secret){
        EditText e=add(right,new EditText(this),10,54);e.setHint(hint);e.setSingleLine();
        e.setTextSize(16);e.setHintTextColor(gray);e.setTextColor(white);e.setBackground(fill(panel,14));
        e.setPadding(dp(15),0,dp(12),0);e.setSaveEnabled(false);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setInputType(InputType.TYPE_CLASS_TEXT|(secret?InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));return e;
    }
    CheckBox option(String s,String k){
        CheckBox b=add(right,new CheckBox(this),4,WRAP_CONTENT);b.setText(s);b.setTextColor(white);b.setTextSize(15);
        b.setButtonTintList(android.content.res.ColorStateList.valueOf(mint));
        b.setChecked(album.prefs.getBoolean(k,false));b.setOnCheckedChangeListener((v,on)->album.prefs.edit().putBoolean(k,on).apply());return b;
    }
    void layout(){
        boolean wide=getResources().getConfiguration().screenWidthDp>=700;
        columns.setOrientation(wide?0:1);
        for(LinearLayout box:new LinearLayout[]{left,right}){
            box.setLayoutParams(new LinearLayout.LayoutParams(wide?0:MATCH_PARENT,WRAP_CONTENT,wide?1:0));
            box.setPadding(dp(9),0,dp(9),0);
        }
    }
    public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);layout();if(home!=null)home.layout();}
    public void onCreate(Bundle b){
        super.onCreate(b);fromLauncher=b==null&&launcher(getIntent());
        album=new Album(this);cm=getApplicationContext().getSystemService(ConnectivityManager.class);
        id=album.prefs.getString("id",UUID.randomUUID().toString().toUpperCase(Locale.US));
        album.prefs.edit().putString("id",id).apply();
        scroll=new ScrollView(this);scroll.setBackgroundColor(ink);scroll.setFillViewport(true);
        scroll.setOnApplyWindowInsetsListener((v,w)->{
            Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(i.left+dp(10),i.top+dp(12),i.right+dp(10),i.bottom+dp(24));return w;
        });
        columns=new LinearLayout(this);scroll.addView(columns);
        left=stack();right=stack();columns.addView(left);columns.addView(right);layout();
        button(left,"‹   Back to dashboard",false,()->home.toggle(false));
        LinearLayout hero=card(left);
        label(hero,"MANUAL WI-FI",11,mint,0);
        state=label(hero,"●   OFFLINE",11,amber,14);
        title=label(hero,"Ready to import",26,white,6);
        detail=label(hero,"For Remote Shooting & View only. If you use Auto Transfer, go back to the dashboard instead.",15,gray,6);
        bar=add(hero,new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal),10,9);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(mint));bar.setVisibility(View.GONE);
        sync=button(hero,"Connect & sync",true,()->{if(Transfer.live!=null)Transfer.live.cancel();else if(active)end("Paused","Reconnect to resume. Finished photos are safe.");else fullSync();});
        button(left,"Camera link   •   Bluetooth & GPS",false,()->{
            if(active||Transfer.live!=null){Toast.makeText(this,"Finish the transfer first",0).show();return;}
            startActivity(new Intent(this,LinkScreen.class));
        });
        history=label(left,recent(),14,gray,14);
        direct=button(left,"Direct playback • 1 JPEG",false,()->{automaticRun=false;forceDirect=true;legacy=false;single=true;start(false);});
        label(left,"Finish shooting first. This switches the camera to Playback and imports one new JPEG.",14,gray,3);
        LinearLayout waitCard=card(left);
        label(waitCard,"AFTER SHOOTING",11,mint,0);
        label(waitCard,"Wait for camera Wi-Fi",20,white,6);
        label(waitCard,"Start a 90-second window before locking your phone. Open Remote Shooting & View on the camera to begin one sync. Android may still ask for approval.",14,gray,6);
        arm=button(waitCard,"Wait for 90 seconds",false,()->new AlertDialog.Builder(this).setTitle("Wait for the camera?")
            .setMessage("Finish shooting first. Stillport will request your saved Wi-Fi once. If the camera reports idle playback twice, it will import all new originals. You can lock the phone after starting. This does not wake the camera.")
            .setNegativeButton("Cancel",null).setPositiveButton("Start wait",(d,w)->armWait()).show());
        LinearLayout geo=card(left);
        label(geo,"LOCATION AT CAPTURE",11,mint,0);
        label(geo,"Check saved GPS tags",20,white,6);
        label(geo,"For capture-time GPS, enable Location Logging on your camera and GPS in Camera link.",14,gray,6);
        TextView count=label(geo,"Only checks Stillport JPEGs in Pictures/Lumix. No coordinates are displayed or saved.",13,gray,6);
        gps=button(geo,"Count JPEGs with GPS tags",false,()->{
            gps.setEnabled(false);count.setText("Checking visible EXIF tags…");
            worker.execute(()->{
                try{
                    int[] totals=album.gpsTags();
                    ui.post(()->{if(!isDestroyed()){
                        count.setText(totals[1]+" of "+totals[0]+" JPEGs have visible GPS tags."+(totals[2]>0?" "+totals[2]+" unreadable.":"")+" Android may hide metadata.");
                        gps.setEnabled(!active);
                    }});
                }catch(Exception e){ui.post(()->{if(!isDestroyed()){count.setText("Could not check saved photos.");gps.setEnabled(!active);}});}
            });
        });
        LinearLayout folder=card(left);
        label(folder,"GOOGLE PHOTOS",11,mint,0);
        label(folder,"After import, open Photos → Collections → On this device → Lumix. Turn on Backup once.",15,white,8);
        button(folder,"Open Google Photos",false,()->{
            Intent i=getPackageManager().getLaunchIntentForPackage("com.google.android.apps.photos");
            if(i!=null)startActivity(i);else try{startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY));}catch(Exception e){Toast.makeText(this,"Open Google Photos from your home screen",0).show();}
        });
        label(right,"Manual connection",22,white,16);
        label(right,"Skip this page if Auto Transfer is on. Manual Wi-Fi requires Auto Transfer off and Image App closed.\n\nOn the camera, choose Wi-Fi Function → New Connection → Remote Shooting & View. Enter the details shown or join in Android settings.",15,gray,9);
        ssid=input("Camera Wi-Fi name (SSID)",false);password=input("Camera password",true);
        try{
            String[] saved=album.vault(album.prefs.getString("wifi",""),false).split("\n",-1);
            ssid.setText(saved[0]);password.setText(saved[1]);
        }catch(Exception ignored){}
        label(right,"Saved on this phone with encryption. An existing camera connection is checked first.",13,gray,8);
        automatic=option("Sync when I open Stillport","autoOpen");
        automatic.setOnCheckedChangeListener((v,on)->{
            if(on)try{
                if(ssid.length()==0)throw new IOException();
                String sealed=album.vault(ssid.getText().toString()+"\n"+password.getText().toString(),true);
                album.prefs.edit().putString("wifi",sealed).apply();
            }catch(Exception e){
                v.setChecked(false);Toast.makeText(this,"Enter the camera Wi-Fi details first",Toast.LENGTH_LONG).show();return;
            }
            album.prefs.edit().putBoolean("autoOpen",on).apply();
        });
        label(right,"Open the camera’s Wi-Fi screen first, then launch Stillport. Android may ask to join. Camera power alone doesn’t start sync. This imports all unseen photos using your settings.",14,gray,3);
        manual=button(right,"Join in Wi-Fi settings",false,()->startActivity(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)));
        Button extras=button(right,"Show advanced options",false,()->{});
        int adv=right.getChildCount();
        existing=option("Use an already active session","existing");
        label(right,"Leave off for direct setup. Stillport requests access and identifies this phone by name. Turn on only to reuse a session already started in Image App.",14,gray,3);
        raw=option("Include original RAW (.RW2)","raw");
        int endAdv=right.getChildCount();
        if(!existing.isChecked()&&!raw.isChecked()){
            for(int i=adv;i<endAdv;i++)right.getChildAt(i).setVisibility(View.GONE);
        }else extras.setText("Hide advanced options");
        extras.setOnClickListener(v->{
            boolean hide=existing.isShown();
            for(int j=adv;j<endAdv;j++)right.getChildAt(j).setVisibility(hide?View.GONE:View.VISIBLE);
            extras.setText(hide?"Show advanced options":"Hide advanced options");
        });
        play=option("Switch to playback for sync & checks","play");
        if(play.isChecked())sync.setText("Playback & sync all");
        play.setOnCheckedChangeListener((v,on)->{
            album.prefs.edit().putBoolean("play",on).apply();
            sync.setText(on?"Playback & sync all":"Connect & sync");
        });
        label(right,"If Direct playback works, enable this for full sync. It interrupts shooting. Sync imports all unseen originals. Allow notifications for background progress and Stop.",14,gray,3);
        inspect=button(right,"Check camera • no import",false,()->{automaticRun=false;forceDirect=false;legacy=false;single=false;start(true);});
        sample=button(right,"Import one new photo",false,()->{automaticRun=false;forceDirect=false;legacy=false;single=true;start(false);});
        Button tools=button(right,"Diagnostics & tests",false,()->{});
        int advanced=right.getChildCount();
        compat=button(right,"Image App session test • 1 JPEG",false,()->{automaticRun=false;forceDirect=false;legacy=true;single=true;start(false);});
        label(right,"Start Image App and open its gallery first. This test checks the active session without registering again or switching modes.",14,gray,3);
        demo=button(right,"Run offline test",false,()->trial());
        report=button(right,"View diagnostic report",false,()->new AlertDialog.Builder(this).setTitle("Connection report").setMessage(diagnostic)
            .setPositiveButton("Done",null).setNeutralButton("Copy",(d,w)->getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Stillport",diagnostic))).show());
        label(right,"Background transfers run only while connected or waiting. Allow notifications for Stop and progress. If Samsung pauses transfers, check Settings → Apps → Stillport → Battery. Unrestricted use can increase battery drain.",14,gray,10);
        ble=button(right,"Bluetooth check • optional",false,()->startActivity(new Intent(this,BluetoothCheck.class)));
        for(int i=advanced;i<right.getChildCount();i++)right.getChildAt(i).setVisibility(View.GONE);
        tools.setOnClickListener(v->{
            boolean hide=compat.isShown();
            for(int j=advanced;j<right.getChildCount();j++)right.getChildAt(j).setVisibility(hide?View.GONE:View.VISIBLE);
            tools.setText(hide?"Diagnostics & tests":"Hide diagnostics");
        });
        home=new Home(this);
    }
    void update(String s,String t,String d){
        state.setText(s);title.setText(t);detail.setText(d);
    }
    void lock(boolean on){
        active=on;
        for(View v:new View[]{gps,arm,ble,automatic,compat,direct,existing,raw,play,ssid,password,inspect,sample,demo,manual}){
            v.setEnabled(!on);v.setAlpha(on?.5f:1f);
        }
        sync.setText(on?"Disconnect":play.isChecked()?"Playback & sync all":"Connect & sync");
        bar.setVisibility(on?View.VISIBLE:View.GONE);bar.setIndeterminate(on);
        if(on&&home!=null&&home.manual){scroll.scrollTo(0,0);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    void end(String t,String d){
        token++;
        if(cam!=null){
            cam.stopped=true;
            HttpURLConnection old=cam.current;
            if(old!=null)new Thread(old::disconnect).start();
            cam=null;
        }
        if(callback!=null){try{cm.unregisterNetworkCallback(callback);}catch(Exception ignored){}callback=null;}
        lock(false);update(testing?"●   OFFLINE TEST":"●   DISCONNECTED",t,d);
        testing=false;
    }
    public void onDestroy(){
        if(Transfer.view.get()==this)Transfer.view.clear();
        if(active&&Transfer.live==null)end("Closed","");
        worker.shutdownNow();super.onDestroy();
    }
    public void onStop(){
        super.onStop();visible=false;ui.removeCallbacks(pulse);
        if(home!=null){
            home.cardGeneration++;
            if(home.cardResult!=null){home.cardResult.dismiss();home.cardResult=null;}
        }
    }
    void post(int n,Runnable r){ui.post(()->{if(active&&n==token)r.run();});}
    void trial(){
        testing=true;lock(true);int n=++token;
        update("●   SIMULATION","Testing import","Using a generated JPEG in memory. No camera or gallery access.");
        worker.execute(()->{
            try{
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG,95,bytes);
                Trial.run(bytes.toByteArray());
                post(n,()->{diagnostic="Offline test passed • Android "+Build.VERSION.SDK_INT;end("Offline test passed","Mock pairing, listing, partial file rejection, reconnect and byte comparison passed. No photos saved.");});
            }catch(Exception|AssertionError e){post(n,()->end("Test failed",e.getClass().getSimpleName()));}
        });
    }
    boolean cameraRoute(Network net){
        if(gateway(net).equals("192.168.54.1"))return true;
        LinkProperties l=cm.getLinkProperties(net);
        if(l!=null)for(LinkAddress a:l.getLinkAddresses()){
            if(a.getAddress() instanceof Inet4Address&&a.getAddress().getHostAddress().startsWith("192.168.54.")&&a.getPrefixLength()==24)return true;
        }
        return false;
    }
    String gateway(Network net){
        LinkProperties l=cm.getLinkProperties(net);
        if(l!=null)for(RouteInfo r:l.getRoutes())if(r.isDefaultRoute()&&r.getGateway() instanceof Inet4Address&&r.getGateway().isSiteLocalAddress())return r.getGateway().getHostAddress();
        return "";
    }
    public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(code,permissions,grants);
        if(code==9){
            if(grants.length>0&&grants[0]==0)armWait();
            else update("●   WI-FI","Wait requires permission","Allow Nearby devices and notifications for the timed wait.");
            return;
        }
        if(code==8){start(probe);return;}
        if(!waiting)return;
        waiting=false;
        if(grants.length>0&&grants[0]==0)start(probe);
        else update("●   WI-FI","Nearby Wi-Fi denied","Join the camera manually in Wi-Fi settings, then retry.");
    }
    void fullSync(){
        automaticRun=false;forceDirect=false;legacy=false;single=false;
        if(play.isChecked()||existing.isChecked()){start(false);return;}
        new AlertDialog.Builder(this).setTitle("Finished shooting?")
            .setMessage("Playback opens the camera gallery and interrupts shooting. Sync all new originals now or wait for the camera to enter playback.")
            .setNegativeButton("Cancel",null)
            .setNeutralButton("Wait for playback",(dialog,w)->start(false))
            .setPositiveButton("Playback & sync",(dialog,w)->{play.setChecked(true);start(false);}).show();
    }
    void armWait(){
        if(Link.live!=null){Toast.makeText(this,"Stop Camera link before starting a wait",0).show();return;}
        if(active||Transfer.live!=null)return;
        if(ssid.length()==0){
            Toast.makeText(this,"Enter and approve your camera Wi-Fi first",Toast.LENGTH_LONG).show();return;
        }
        for(String p:new String[]{android.Manifest.permission.NEARBY_WIFI_DEVICES,android.Manifest.permission.POST_NOTIFICATIONS}){
            if(checkSelfPermission(p)!=0){requestPermissions(new String[]{p},9);return;}
        }
        try{
            String sealed=album.vault(ssid.getText().toString()+"\n"+password.getText().toString(),true);
            if(!album.prefs.edit().putString("wifi",sealed).commit())throw new IOException();
            lock(true);token++;
            update("●   WAITING","Starting Wi-Fi wait…","Keep the camera off until ready.");
            Intent i=new Intent(this,Transfer.class).putExtra("await",true).putExtra("play",true).putExtra("raw",raw.isChecked());
            if(startForegroundService(i)==null)throw new IllegalStateException();
        }catch(Exception e){end("Cannot start wait","Check the saved network details and try again.");}
    }
    void start(boolean check){
        if(Link.live!=null){Toast.makeText(this,"Stop Camera link before using manual sync",0).show();return;}
        getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(scroll.getWindowToken(),0);
        probe=check;
        if(!check&&!album.prefs.getBoolean("notice",false)&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0){
            album.prefs.edit().putBoolean("notice",true).apply();
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},8);return;
        }
        String name=ssid.getText().toString(),pass=password.getText().toString();
        diagnostic="Android "+Build.VERSION.SDK_INT+" • Stillport 0.42\nWi-Fi: searching";
        scroll.scrollTo(0,0);
        try{
            if(!name.isEmpty())album.prefs.edit().putString("wifi",album.vault(name+"\n"+pass,true)).apply();
            else album.prefs.edit().remove("wifi").apply();
            for(Network net:cm.getAllNetworks()){
                NetworkCapabilities caps=cm.getNetworkCapabilities(net);
                if(caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&!caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)&&cameraRoute(net)){
                    lock(true);begin(net,++token);return;
                }
            }
            if(name.isEmpty()){
                update("●   WI-FI","Camera not joined","Join the Lumix network and stay connected without internet, or fill in the Wi-Fi name below.");
                scroll.smoothScrollTo(0,right.getTop());return;
            }
            String perm=android.Manifest.permission.NEARBY_WIFI_DEVICES;
            if(checkSelfPermission(perm)!=0){waiting=true;requestPermissions(new String[]{perm},4);return;}
            WifiNetworkSpecifier.Builder wifi=new WifiNetworkSpecifier.Builder().setSsid(name);
            if(!pass.isEmpty())wifi.setWpa2Passphrase(pass);
            NetworkRequest req=new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).setNetworkSpecifier(wifi.build()).build();
            lock(true);int n=++token;
            update("●   WI-FI","Joining camera…","Approve Android’s connection prompt. Stay connected even without internet.");
            callback=new ConnectivityManager.NetworkCallback(){
                public void onAvailable(Network net){post(n,()->{if(cam==null){if(visible)begin(net,n);else end("Paused","Return to Stillport and retry.");}});}
                public void onUnavailable(){post(n,()->{diagnostic+="\nAssociation failed";end("Wi-Fi unavailable","Check the password and camera screen. Try joining manually in Wi-Fi settings.");});}
                public void onLost(Network net){if(Transfer.live!=null&&Transfer.live.callback==this){ui.post(()->{if(Transfer.live!=null&&Transfer.live.callback==this)Transfer.live.lost();});return;}post(n,()->{diagnostic+="\nWi-Fi lost";end("Wi-Fi lost","Reconnect to resume. Finished files will be skipped.");});}
            };
            cm.requestNetwork(req,callback,50000);
        }catch(Exception e){
            diagnostic+="\n"+e.getClass().getSimpleName();
            end("Wi-Fi setup failed","Check the network details and Nearby devices permission, or join in Wi-Fi settings.");
        }
    }
    void begin(Network net,int n){
        String ip=cameraRoute(net)?"192.168.54.1":gateway(net);
        if(ip.isEmpty())ip="192.168.54.1";
        launch(net,ip);
    }
    void launch(Network net,String ip){
        Intent i=new Intent(this,Transfer.class).putExtra("net",net).putExtra("ip",ip)
            .putExtra("automatic",automaticRun).putExtra("one",single).putExtra("check",probe).putExtra("play",forceDirect||(!legacy&&play.isChecked())).putExtra("raw",!forceDirect&&!legacy&&raw.isChecked())
            .putExtra("reuse",legacy||(!forceDirect&&existing.isChecked()));
        Transfer.handoff=callback;
        try{
            if(startForegroundService(i)==null)throw new IllegalStateException();
            callback=null;token++;
            update("●   WI-FI CONNECTED","Starting transfer…","Keep camera Wi-Fi on.");
        }catch(RuntimeException e){
            Transfer.handoff=null;diagnostic=e.getClass().getSimpleName();
            end("Cannot start transfer","Keep Stillport visible until connected, then retry.");
        }
    }
    public void render(Transfer t){
        if(!active)lock(true);
        if(home!=null)home.refresh();
        diagnostic=t.diagnostic;update(t.badge,t.heading,t.message);
        bar.setIndeterminate(t.progress<0);
        if(t.progress>=0)bar.setProgress(t.progress);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    String recent(){
        long when=album.prefs.getLong("lastTime",0L);
        String info=album.prefs.getString("last","Original JPEGs   •   Pictures/Lumix");
        return when<=0?info:"Last run   •   "+java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(new Date(when))+"\n"+info;
    }
    void finished(String t,String d,String log){
        diagnostic=log;history.setText(recent());
        end(t,d);
    }
}
