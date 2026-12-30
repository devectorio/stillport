package dev.stillport;
import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.*;
import android.view.*;
import android.graphics.Typeface;
import java.util.*;
import static android.Manifest.permission.*;

public class LinkScreen extends Activity {
    Button restoreButton;
    TextView compare; Button use; EditText replacement; String offered="";
    Album a; TextView status;CheckBox gps,auto,shots;Button start,stop,sync;EditText ssid,pass;
    Handler ui=new Handler(Looper.getMainLooper());
    boolean paired,confirm,requestPair,recover;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout box;
    TextView text(String t,int n){
        TextView v=new TextView(this);v.setText(t);v.setTextSize(n);v.setTextColor(n>=20?0xfff6fffd:0xffb9cdca);
        v.setPadding(0,dp(10),0,dp(8));v.setLineSpacing(dp(3),1);box.addView(v);return v;
    }
    Button button(String title,Runnable r,boolean main){
        Button b=new Button(this);b.setText(title);b.setTextSize(16);b.setAllCaps(false);
        b.setTextColor(main?0xff102223:0xffb4f4cd);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(main?0xffb4f4cd:0xff213333));
        b.setMinHeight(dp(52));b.setPadding(dp(14),dp(10),dp(14),dp(10));b.setOnClickListener(v->r.run());
        android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable();
        shape.setColor(main?0xffb4f4cd:0xff223536);shape.setCornerRadius(dp(18));
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x44ffffff),shape,null));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(10);box.addView(b,lp);return b;
    }
    CheckBox check(String t){
        CheckBox b=new CheckBox(this);b.setMinHeight(dp(48));b.setText(t);b.setTextSize(16);b.setTextColor(0xffdcf4eb);
        b.setButtonTintList(android.content.res.ColorStateList.valueOf(0xffb4f4cd));box.addView(b);return b;
    }
    void step(int number,String heading,String description){
        LinearLayout block=new LinearLayout(this);block.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(10);box.addView(block,lp);
        android.graphics.drawable.GradientDrawable surface=new android.graphics.drawable.GradientDrawable();
        surface.setColor(Main.panel);surface.setCornerRadius(dp(19));block.setBackground(surface);
        block.setPadding(dp(13),dp(13),dp(15),dp(13));
        TextView numberView=new TextView(this);numberView.setText(""+number);numberView.setTextColor(Main.mint);
        numberView.setTextSize(15);numberView.setGravity(Gravity.CENTER);numberView.setTypeface(Typeface.DEFAULT_BOLD);
        android.graphics.drawable.GradientDrawable circle=new android.graphics.drawable.GradientDrawable();
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);circle.setColor(0xff24433b);numberView.setBackground(circle);
        block.addView(numberView,dp(32),dp(32));
        LinearLayout copy=new LinearLayout(this);copy.setOrientation(LinearLayout.VERTICAL);
        copy.setPadding(dp(12),0,0,0);block.addView(copy,new LinearLayout.LayoutParams(0,-2,1f));
        TextView title=new TextView(this);title.setText(heading);title.setTextColor(Main.white);title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);copy.addView(title);
        TextView sub=new TextView(this);sub.setText(description);sub.setTextColor(0xffbbcec9);
        sub.setTextSize(14);sub.setLineSpacing(dp(2),1);sub.setPadding(0,dp(4),0,0);copy.addView(sub);
    }
    EditText field(String hint,boolean secret){
        EditText e=new EditText(this);e.setHint(hint);e.setMinHeight(dp(52));e.setSingleLine();e.setSaveEnabled(false);
        e.setInputType(secret?129:524289);e.setTextColor(-1);e.setHintTextColor(0xff93aaa4);box.addView(e,-1,-2);return e;
    }
    public void onCreate(Bundle b){
        super.onCreate(b);a=new Album(this);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xff0c1314);
        scroll.setOnApplyWindowInsetsListener((v,w)->{
            android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            int m=Math.max(dp(22),(getResources().getDisplayMetrics().widthPixels-dp(560))/2);
            v.setPadding(m+i.left,dp(15)+i.top,m+i.right,dp(16)+i.bottom);return w;});
        box=new LinearLayout(this);box.setOrientation(1);scroll.addView(box);
        paired=a.prefs.contains("paired7");confirm=a.prefs.contains("pending7");
        text("STILLPORT    /    "+(paired?"SETTINGS":"SETUP"),12).setLetterSpacing(.12f);
        text(confirm?"Confirm pairing":paired?"Camera link":"Pair your Lumix",29).setTypeface(Typeface.DEFAULT_BOLD);
        status=text("",17);status.setTextColor(0xffb4f4cd);
        if(confirm){
            text("Did your camera confirm pairing?",21);
            text("Choose Yes only if this camera showed pairing complete for Stillport. When restoring a link, also check that it showed Connected.",15);
            button("Yes, pairing completed",()->{
                a.prefs.edit().putString("paired7",a.prefs.getString("pending7","")).remove("pending7").putString("linkStatus","Paired • choose your link settings").apply();recreate();
            },true);
            button("Discard attempt",this::forget,false);
        }else if(!paired){
            if(a.prefs.contains("linkWifi")&&a.prefs.getString("report","").contains("Stillport 0.13 • Android")
                    &&a.prefs.getString("report","").contains("\nAccess: ok\nPhone name: err_reject")
                    &&a.prefs.contains("id")){
                text("Already saw pairing complete?",21);
                text("Keep only your paired camera nearby in normal shooting mode. Restore only if it confirmed Stillport. We’ll verify its saved Wi-Fi name and ask you to confirm the camera shows Connected.",15);
                restoreButton=button("Restore confirmed pairing",()->{recover=true;ask(false);},true);
            }
            step(1,"Get ready","Close Image App. Keep your camera nearby with Remote Wakeup off and camera Wi-Fi disconnected.");
            step(2,"Open Pairing on the camera","Setup → Bluetooth → Bluetooth → SET → Pairing. Leave that screen open.");
            step(3,"Check the camera name","Tap Pair my camera below. Match the name on both screens and approve the prompts. Cancel if asked to replace an existing pairing.");
            Button options=button("Enter Wi-Fi details manually",()->{},false);
            ssid=field("Camera Wi-Fi name",false);pass=field("Camera password",true);
            try{String[] w=a.vault(a.prefs.getString("linkWifi",a.prefs.getString("wifi","")),false).split("\n",-1);ssid.setText(w[0]);pass.setText(w[1]);}catch(Exception ignored){}
            boolean prefilled=ssid.length()>0||pass.length()>0;
            if(!prefilled){ssid.setVisibility(8);pass.setVisibility(8);}
            options.setText(prefilled?"Use automatic detection":"Enter Wi-Fi details manually");
            options.setOnClickListener(v->{
                if(Link.live!=null){Toast.makeText(this,"Finish pairing first.",0).show();return;}
                boolean hide=ssid.isShown();
                if(hide){ssid.setText("");pass.setText("");}
                ssid.setVisibility(hide?8:0);pass.setVisibility(hide?8:0);
                options.setText(hide?"Enter Wi-Fi details manually":"Use automatic detection");
            });
            compare=text("",16);compare.setVisibility(8);
            replacement=field("Password shown on camera",true);replacement.setVisibility(8);
            use=button("Confirm camera network",()->{
                Link l=Link.live;
                if(l==null||offered.isEmpty()||!l.proposed.equals(offered))return;
                int n=replacement.length();
                if(n!=0&&(n<8||n>63)){Toast.makeText(this,"Check camera password length",0).show();return;}
                String target=offered;
                new AlertDialog.Builder(this).setTitle("Does your camera show this exact name?")
                    .setMessage(target+"\n\n"+(n==0?"Join only if your camera shows an open network.":"Use the new password for this network only.")+" Your manual Wi-Fi settings stay unchanged.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Use this network",(d,w)->{
                       if(Link.live!=l||!target.equals(l.proposed))return;
                       l.confirmNetwork(target,replacement.getText().toString());
                       ssid.setText(target);pass.setText(replacement.getText());replacement.setText("");
                    }).show();
            },true);use.setVisibility(8);
            start=button("Pair my camera",()->ask(true),true);
            box.removeView(start);box.addView(start,box.indexOfChild(options));
        }else{
            text("Set this once. Stillport listens in the background until you turn off the link. Stop the link before changing these options.",15);
            shots=check("Auto Transfer");
            shots.setChecked(a.delivery()==Delivery.LIVE);
            text("Enable Auto Transfer on the camera too. Keep it on until the send icon clears.",14);
            gps=check("Send GPS to camera");gps.setChecked(a.prefs.getBoolean("gps18",false));
            text("Turn on Location Logging on the camera. Wait for solid GPS before shooting. Shared pictures can reveal your location.",14);
            auto=check("Check for photos during Playback");
            auto.setChecked(a.delivery()==Delivery.PLAYBACK);
            auto.setVisibility(shots.isChecked()?8:0);
            shots.setOnCheckedChangeListener((v,on)->{if(on)auto.setChecked(false);auto.setVisibility(on?8:0);});
            start=button("Keep camera link on",()->ask(false),true);
            sync=button("Sync after shooting",()->{if(Link.live!=null)Link.live.activate(false);},false);
        }
        stop=button("Turn off camera link",()->{
            if(Transfer.live!=null&&!Home.idle(Transfer.live)){Toast.makeText(this,"Finish the current transfer first.",0).show();return;}
            if(!paired){if(Link.live!=null)Link.live.finishLink("Stopped");return;}
            new AlertDialog.Builder(this).setTitle("Turn off camera link?")
                .setMessage("Background transfers and camera GPS will stop. Your pairing stays saved.")
                .setNegativeButton("Keep link on",null).setPositiveButton("Turn off",(d,v)->{
                    if(Transfer.live!=null&&!Home.idle(Transfer.live)){error="Finish the current transfer first.";return;}
                    if(Link.live!=null)Link.live.finishLink("Stopped");else Resume.disable(a.prefs);
                    error="Link off. Your pairing is saved.";
                }).show();
        },false);
        if(!paired)text("Only pair in a trusted place. Saved details are encrypted on this phone. The camera connection may be unencrypted.",14);
        button("Back to Stillport",this::finish,false);
        Button more=button("Details & recovery",()->{},false);
        int details=box.getChildCount();
        if(paired&&!confirm){
            text("For GPS after a restart, open Stillport once or optionally allow location all the time. Only a connected camera can request a fix.",14);
            button("Location permissions",()->startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName()))),false);
        }
        text("If the camera stays connected elsewhere, end the Image App session. If the camera is not found, check Bluetooth is ON, keep the camera awake and allow Nearby devices on this phone.",14);
        button("Copy link diagnostics",()->{
            Link l=Link.live;
            String s="Stillport 0.42 • API "+Build.VERSION.SDK_INT+" • Link"+(l==null?a.prefs.getString("linkLog",""):l.log+PowerStats.app.report());
            s+="\nLast network attempt • "+a.prefs.getString("handoff26","none");
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Stillport",s));
        },false);
        if(paired)button("Forget local link",()->{
            if(Link.live!=null||Transfer.live!=null){status.setText("Stop active sessions first");return;}
            new AlertDialog.Builder(this).setTitle("Forget this camera on the phone?").setMessage("The camera’s own list, manual Wi-Fi settings and photos are unchanged.").setNegativeButton("Cancel",null).setPositiveButton("Forget",(d,w)->forget()).show();
        },false);
        for(int j=details;j<box.getChildCount();j++)box.getChildAt(j).setVisibility(8);
        more.setOnClickListener(v->{
            boolean open=box.getChildAt(details).getVisibility()!=0;
            for(int j=details;j<box.getChildCount();j++)box.getChildAt(j).setVisibility(open?0:8);
            more.setText(open?"Hide details":"Details & recovery");
        });
        setContentView(scroll);
        if(b==null&&paired&&!confirm&&Link.live==null&&getIntent().getBooleanExtra("resumeLink",false)){
            getIntent().removeExtra("resumeLink");ask(false);
        }
    }
    void forget(){Resume.disable(a.prefs);a.prefs.edit().remove("quick26").remove("due26").remove("handoff26").remove("paired7").remove("pending7").remove("channel20").remove("learned38").remove("ordinary39").remove("timing41").remove("later41").remove("linkWifi").remove("linkStatus").remove("configured18").remove("approx33").remove("gps18").remove("auto18").remove("live27").apply();recreate();}
    String error="";
    void ask(boolean pair){
        error="";requestPair=pair;if(pair)recover=false;
        if(Transfer.live!=null||Link.live!=null){error="Finish the current session first";return;}
        if(pair&&(ssid.length()==0&&pass.length()>0||pass.length()>0&&(pass.length()<8||pass.length()>63))){error="Check camera Wi-Fi name and password";return;}
        ArrayList<String> perms=new ArrayList<>();
        for(String p:new String[]{BLUETOOTH_SCAN,BLUETOOTH_CONNECT,NEARBY_WIFI_DEVICES,POST_NOTIFICATIONS})
            if(checkSelfPermission(p)!=0)perms.add(p);
        if(!pair&&!recover&&gps.isChecked()&&checkSelfPermission(ACCESS_FINE_LOCATION)!=0){
            perms.add(ACCESS_COARSE_LOCATION);perms.add(ACCESS_FINE_LOCATION);
        }
        if(!perms.isEmpty()){requestPermissions(perms.toArray(new String[0]),7);return;}
        launch();
    }
    public void onRequestPermissionsResult(int code,String[] p,int[] results){
        super.onRequestPermissionsResult(code,p,results);
        if(code!=7||results.length==0)return;
        for(int r:results)if(r!=0){error="Allow Nearby devices and notifications. For GPS choose precise location, or uncheck GPS.";return;}
        launch();
    }
    void launch(){
        if(Link.live!=null||Transfer.live!=null)return;
        try{
            if(requestPair&&!a.prefs.edit().remove("channel20").remove("learned38").remove("ordinary39").remove("timing41").remove("later41").remove("handoff26").putString("linkWifi",a.vault(ssid.getText()+"\n"+pass.getText(),true)).commit())throw new IllegalStateException();
            if(!requestPair&&!recover&&!a.prefs.edit().putBoolean("keep21",true).putLong("enabledAt21",System.currentTimeMillis())
                .putBoolean("configured18",true).putBoolean("gps18",gps.isChecked()).putBoolean("auto18",auto.isChecked()).putBoolean("live27",shots.isChecked()).commit())throw new IllegalStateException();
            startForegroundService(new Intent(this,Link.class).putExtra("pair",requestPair)
                .putExtra("gps",!requestPair&&!recover&&gps.isChecked()).putExtra("auto",!requestPair&&!recover&&auto.isChecked()).putExtra("restore",recover));
            if(!requestPair&&!recover)finish();
        }catch(Exception e){error="Unable to start camera link";}
    }
    final Runnable refresh=new Runnable(){public void run(){
        Link l=Link.live;
        if(confirm!=a.prefs.contains("pending7")||paired!=a.prefs.contains("paired7")){recreate();return;}
        status.setText(l!=null?l.status:!error.isEmpty()?error:a.prefs.getString("linkStatus",paired?"Ready":"Waiting for setup"));
        if(restoreButton!=null)restoreButton.setVisibility(l==null?0:8);
        if(start!=null)start.setVisibility(l==null?0:8);
        stop.setText(!paired?"Cancel pairing":"Turn off camera link");
        stop.setVisibility(l!=null||a.prefs.getBoolean("keep21",false)?0:8);
        if(sync!=null){sync.setVisibility(l!=null&&!l.shots&&l.eligible&&!l.launched?0:8);
            shots.setEnabled(l==null);gps.setEnabled(l==null);auto.setEnabled(l==null);
            if(l!=null){shots.setChecked(l.shots);gps.setChecked(l.gps||l.gpsDeferred);auto.setChecked(l.auto);if(l.eligible&&!l.launched)status.setText("Connected   •   GPS "+l.gpsSummary()+"\n"+l.transferResult);}}
        if(ssid!=null){
            String next=l==null?"":l.proposed;
            if(!next.equals(offered)){
                offered=next;replacement.setText("");
                int v=next.isEmpty()?8:0;
                compare.setText("Camera reports   "+next+"\nOnly continue if the camera screen matches exactly. Enter its password again, or leave blank only for an open network.");
                compare.setVisibility(v);replacement.setVisibility(v);use.setVisibility(v);
            }
            ssid.setEnabled(l==null);pass.setEnabled(l==null);
        }
        ui.postDelayed(this,1000);
    }};
    public void onResume(){super.onResume();if(Link.live!=null)Link.live.restoreGps();refresh.run();}
    public void onPause(){ui.removeCallbacks(refresh);super.onPause();}
}
