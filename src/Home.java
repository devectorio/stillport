package dev.stillport;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import static android.view.ViewGroup.LayoutParams.*;
import static dev.stillport.Main.*;

/** Saved choices describe intent. Only live services can report a camera connection. */
final class Home {
    final Main a;
    final ScrollView root;
    final LinearLayout body,grid,first,second;
    final TextView bluetoothStage,networkStage,saveStage;
    final LinearLayout stages;
    final TextView radio,savedStatus,badge,title,caption,quality,gps,connection,history,latest,about,eyebrow,lastHeading;
    final Button action;
    final CameraArt art;
    final ProgressBar progress;
    final LinearLayout historyCard;
    boolean manual;
    Dialog cardResult;
    volatile int cardGeneration;
    final android.window.OnBackInvokedCallback back=()->toggle(false);
    final SharedPreferences.OnSharedPreferenceChangeListener changed=(prefs,key)->{
        if(key==null||key.startsWith("missing32."))dirty=true;
    };
    boolean dirty=true;
    int missing;
    int dp(int value){return a.dp(value);}
    LinearLayout line(LinearLayout parent,int top){
        LinearLayout l=a.add(parent,new LinearLayout(a),top,WRAP_CONTENT);
        l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    void weight(View v){
        v.setLayoutParams(new LinearLayout.LayoutParams(0,WRAP_CONTENT,1));
    }
    void mark(LinearLayout host,String id,int size,int tint){
        host.addView(new Mark(a,id,tint),dp(size),dp(size));
    }
    void pad(View view,int x,int y){view.setPadding(dp(x),dp(y),dp(x),dp(y));}
    TextView caption(LinearLayout host,String value,int size,int tint){
        TextView t=a.label(host,value,size,tint,0);t.setLayoutParams(new LinearLayout.LayoutParams(WRAP_CONTENT,WRAP_CONTENT));
        t.setIncludeFontPadding(false);return t;
    }
    void tap(View v,Runnable r){
        v.setFocusable(true);v.setOnClickListener(x->r.run());
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x33498675),null,a.fill(white,16)));
    }
    TextView row(LinearLayout host,String icon,String title,Runnable press){
        LinearLayout row=line(host,0);row.setMinimumHeight(dp(52));pad(row,0,7);
        mark(row,icon,21,mint);
        TextView label=caption(row,title,15,white);pad(label,10,0);weight(label);
        TextView subtitle=caption(row,"",14,gray);
        subtitle.setMaxWidth(dp(126));subtitle.setGravity(Gravity.END);mark(row,"arrow",17,gray);
        tap(row,press);return subtitle;
    }
    void divider(LinearLayout host){
        View v=a.add(host,new View(a),0,1);v.setBackgroundColor(0x12effff9);
    }
    TextView stage(String name){
        TextView t=caption(stages,name,13,gray);weight(t);
        t.setGravity(Gravity.CENTER);t.setMinHeight(dp(31));t.setTypeface(Typeface.create("sans-serif-medium",0));return t;
    }
    void stageState(TextView t,int color){
        t.setTextColor(color);
        boolean highlight=color==mint||color==amber;
        if(t.getTag()==null||(Integer)t.getTag()!=color){
            t.setBackground(a.fill(highlight?(0x1bffffff&color):0x08ffffff,8));t.setTag(color);
        }
    }
    Home(Main context){
        a=context;
        a.album.prefs.registerOnSharedPreferenceChangeListener(changed);
        root=new ScrollView(a);root.setBackgroundColor(ink);root.setFillViewport(true);root.setVerticalScrollBarEnabled(false);
        root.setOnApplyWindowInsetsListener((v,w)->{
            Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            int margin=Math.max(dp(10),(a.getResources().getDisplayMetrics().widthPixels-dp(970))/2);
            v.setPadding(margin+i.left,dp(9)+i.top,margin+i.right,dp(18)+i.bottom);return w;
        });
        body=a.stack();root.addView(body);
        LinearLayout head=line(body,0);head.setPadding(dp(10),0,dp(4),0);
        mark(head,"lens",29,mint);
        TextView name=caption(head,"Stillport",25,white);weight(name);pad(name,9,0);
        name.setAccessibilityHeading(true);name.setLetterSpacing(-.035f);name.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout settings=new LinearLayout(a);settings.setGravity(Gravity.CENTER);
        head.addView(settings,dp(48),dp(48));mark(settings,"settings",23,white);
        settings.setContentDescription("Settings");tap(settings,this::settings);
        grid=a.add(body,a.stack(),0,WRAP_CONTENT);
        first=a.stack();second=a.stack();grid.addView(first);grid.addView(second);
        LinearLayout hero=a.card(first);
        hero.setPadding(dp(18),dp(17),dp(18),dp(18));
        GradientDrawable surface=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xff213a37,0xff182b2a,0xff142223});
        surface.setCornerRadius(dp(25));surface.setStroke(dp(1),0x214fbfa3);
        hero.setBackground(surface);
        LinearLayout top=line(hero,0);
        badge=caption(top,"",12,mint);weight(badge);badge.setLetterSpacing(.06f);
        eyebrow=caption(top,"",11,gray);eyebrow.setLetterSpacing(.08f);
        art=a.add(hero,new CameraArt(a),5,140);
        stages=line(hero,8);bluetoothStage=stage("Bluetooth");
        stages.addView(new View(a),dp(5),1);networkStage=stage("Wi-Fi");
        stages.addView(new View(a),dp(5),1);saveStage=stage("Saved");
        title=a.label(hero,"",26,white,12);title.setTypeface(Typeface.DEFAULT_BOLD);title.setLetterSpacing(-.025f);
        caption=a.label(hero,"",15,0xffbcd0cb,5);caption.setLineSpacing(dp(3),1);
        savedStatus=a.label(hero,"",14,mint,9);
        savedStatus.setTypeface(Typeface.create("sans-serif-medium",0));
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        progress=a.add(hero,new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal),10,7);
        progress.setIndeterminateTintList(ColorStateList.valueOf(mint));
        progress.setProgressTintList(ColorStateList.valueOf(mint));
        action=a.button(hero,"",true,this::primary);action.setTypeface(Typeface.DEFAULT_BOLD);
        action.setPadding(dp(9),dp(11),dp(9),dp(11));
        LinearLayout status=group("CAMERA LINK");
        connection=row(status,"sync","Auto Transfer",this::transferHelp);
        divider(status);radio=row(status,"wifi","Quick Wi-Fi",this::quickWifi);
        divider(status);gps=row(status,"location","GPS",this::gpsHelp);
        LinearLayout tools=group("PHOTO TOOLS");
        quality=row(tools,"photos","Photo quality",this::qualityHelp);
        if(android.os.Build.VERSION.SDK_INT>=34){
            divider(tools);row(tools,"hdr","Ultra HDR",()->new PhoneHdr(this).start()).setText("Make a copy");
        }
        divider(tools);row(tools,"card","Memory card",()->CardReview.open(this)).setText("Review");
        historyCard=a.card(second);historyCard.setPadding(dp(18),dp(17),dp(18),dp(17));
        LinearLayout folder=line(historyCard,0);
        lastHeading=caption(folder,"PICTURES  /  LUMIX",11,mint);weight(lastHeading);mark(folder,"arrow",17,gray);
        latest=a.label(historyCard,"",18,white,9);latest.setTypeface(Typeface.create("sans-serif-medium",0));
        history=a.label(historyCard,"",14,gray,4);
        about=a.label(historyCard,"",14,amber,6);
        tap(historyCard,this::library);
        layout();
        FrameLayout pages=new FrameLayout(a);pages.addView(a.scroll);pages.addView(root);
        a.scroll.setVisibility(View.GONE);a.setContentView(pages);
    }
    LinearLayout group(String title){
        LinearLayout box=a.card(second);
        box.setPadding(dp(18),dp(15),dp(14),dp(4));
        TextView t=a.label(box,title,11,mint,0);t.setAccessibilityHeading(true);
        t.setTypeface(Typeface.create("sans-serif-medium",0));
        return box;
    }
    void layout(){
        boolean wide=a.getResources().getConfiguration().screenWidthDp>=680;
        grid.setOrientation(wide?0:1);
        for(LinearLayout col:new LinearLayout[]{first,second}){
            col.setLayoutParams(new LinearLayout.LayoutParams(wide?0:MATCH_PARENT,WRAP_CONTENT,wide?1:0));
            col.setPadding(dp(6),0,dp(6),0);
        }
        int height=a.getResources().getConfiguration().screenHeightDp;
        art.getLayoutParams().height=dp(wide?Math.min(186,height/4):Math.max(86,Math.min(133,height/7)));art.requestLayout();
        grid.setGravity(Gravity.CENTER_VERTICAL);
        body.setGravity(wide?Gravity.CENTER_VERTICAL:Gravity.TOP);
        body.setPadding(0,0,0,dp(wide?38:0));
    }
    void toggle(boolean show){
        if(show==manual)return;
        manual=show;a.scroll.setVisibility(show?0:8);root.setVisibility(show?8:0);
        if(show)a.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,back);
        else a.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(back);
        a.getWindow().getDecorView().requestApplyInsets();refresh();
    }
    void open(boolean resume){
        a.startActivity(new Intent(a,LinkScreen.class).putExtra("resumeLink",resume));
    }
    final class Sheet {
        final Dialog dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar);
        final LinearLayout body=a.stack();
        Sheet(String heading,String description){
            ScrollView content=new ScrollView(a);
            content.addView(body);body.setPadding(dp(22),dp(21),dp(22),dp(23));
            content.setBackground(a.fill(panel,25));dialog.setContentView(content);dialog.setTitle(heading);
            dialog.setCanceledOnTouchOutside(true);
            Window w=dialog.getWindow();w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.68f);
            TextView h=a.label(body,heading,23,white,0);h.setAccessibilityHeading(true);h.setTypeface(Typeface.DEFAULT_BOLD);
            if(!description.isEmpty())a.label(body,description,15,0xffc1d1cf,10);
        }
        void add(String text,boolean main,Runnable r){
            Button b=a.button(body,text,main,()->{dialog.dismiss();r.run();});b.setPadding(dp(13),dp(10),dp(13),dp(10));
        }
        void view(String text,boolean main,Runnable r){
            Button b=a.button(body,text,main,r);b.setPadding(dp(13),dp(10),dp(13),dp(10));
        }
        void show(){
            dialog.show();
            Window w=dialog.getWindow();
            int width=a.getResources().getDisplayMetrics().widthPixels;
            w.setLayout(Math.min(width-dp(30),dp(445)),WRAP_CONTENT);
        }
    }
    void toast(String s){Toast.makeText(a,s,Toast.LENGTH_SHORT).show();}
    void settings(){
        Sheet s=new Sheet("Settings","Stillport 0.42   ·   Pictures/Lumix");
        s.add("Camera link & permissions",false,()->open(false));
        s.add("Set full size on camera",false,this::originalGuide);
        if(a.album.missingOriginals()>0)s.add("Recover from card",false,()->CardImport.help(this));
        s.add("Backup in Google Photos",false,this::library);
        s.add("Manual import & diagnostics",false,()->toggle(true));
        if(Link.live!=null||a.album.prefs.getBoolean("keep21",false))s.add("Turn off camera link",false,()->{
            Sheet confirm=new Sheet("Turn off camera link?","This stops background connections and camera GPS until you enable the link again. Your pairing stays saved.");
            confirm.add("Keep link on",true,()->{});
            confirm.add("Turn off",false,()->{
                if(Transfer.live!=null&&!idle(Transfer.live)){toast("Finish the current transfer first.");return;}
                if(Link.live!=null)Link.live.finishLink("Stopped");else Resume.disable(a.album.prefs);
                refresh();
            });
            confirm.show();
        });
        s.add("Done",true,()->{});s.show();
    }
    void quickWifi(){
        SharedPreferences p=a.album.prefs;
        boolean active=p.getBoolean("quickWifi38",false);
        boolean allowed=a.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
        String status="Off";
        if(active){
            status=allowed?"Learning your Lumix":"Standard connection · location permission needed";
            if(allowed&&p.getBoolean("ordinary39",false))status="Rechecking on next connection";
            else if(allowed&&p.contains("learned38"))try{
                String name=a.album.vault(p.getString("linkWifi",""),false).split("\n",-1)[0];
                status=QuickJoin.approved(name,a.album.vault(p.getString("learned38",""),false)).isEmpty()?
                    "One more matching connection needed":"Learned · ready for next request";
            }catch(Exception ignored){}
        }
        String last=active?p.getString("timing41",""):"";
        Sheet s=new Sheet("Quick Wi-Fi",status+(last.isEmpty()?"":"\n\nLast verified connection\n"+last)+
            "\n\nAfter two matching connections, Stillport can ask Android for this camera by address. A first connection may still take 30 seconds or more."+
            "\n\nThe address and channel history are encrypted on this phone. Turning this off clears them. Android may still ask you to connect."+
            (allowed?"":"\n\nNeeds existing precise location access. Otherwise normal Wi-Fi is used."));
        s.add(active?"Turn off and forget address":"Enable Quick Wi-Fi",!active,()->{
            p.edit().remove("learned38").remove("ordinary39").remove("later41").remove("timing41").remove("channel20").putBoolean("quickWifi38",!active).apply();
            toast(active?"Standard Wi-Fi restored":"Enabled for future connections");
        });
        s.add(active?"Done":"Cancel",active,()->{});s.show();
    }
    void library(){
        String tags=a.album.prefs.getString("newGps","");
        Sheet s=new Sheet("Pictures / Lumix",(tags.isEmpty()?"":"Last batch   ·   "+tags+"\n\n")+
            "In Google Photos, open Collections → On this device → Lumix. Enable Backup once. When internet returns, swipe up on a photo to check its backup.\n\nLumix GPS and Lumix HDR have separate backup settings.");
        s.add("Open Google Photos",true,()->{
            Intent i=a.getPackageManager().getLaunchIntentForPackage("com.google.android.apps.photos");
            if(i!=null)try{a.startActivity(i);return;}catch(ActivityNotFoundException ignored){}
            toast("Open your gallery and look for Lumix.");
        });
        s.add("Memory card & restore",false,()->CardReview.open(this));
        s.add("Done",false,()->{});s.show();
    }
    void transferHelp(){
        boolean nativeMode=a.album.delivery()==Delivery.LIVE;
        Sheet s=new Sheet("Auto Transfer","On your Lumix, turn on Bluetooth and Auto Transfer. Keep shooting while photos arrive. Before power-off, wait for the camera’s send indicator to clear.\n\nFor originals, set Size to Original in Fn4 while Wi-Fi is connected. After shooting, use Playback for a full card check.\n\nPhotos you remove from this phone stay off. Choose Memory card to restore them.");
        if(!a.album.prefs.contains("paired7"))s.add("Pair camera",true,()->open(false));
        else if(!nativeMode)s.add("Use Auto Transfer",true,()->{
            if(!a.album.select(Delivery.LIVE))toast("Finish the current transfer first.");
            refresh();
        });
        else if(Link.live!=null)s.add("Check for missing photos",true,this::check);
        else s.add("Camera link",true,()->open(false));
        s.add("Close",false,()->{});s.show();
    }
    void originalGuide(){
        Sheet s=new Sheet("Send full-size originals",
            "On the TZ300, stay in shooting mode with Auto Transfer on. Wait until the camera’s Wi-Fi icon is connected.\n\n1   Tap the Fn tab on the right edge of the touchscreen.\n\n2   Tap Fn4 (Wi-Fi) → Change Settings for Sending Images.\n\n3   Choose Size → Original and confirm with Set.\n\nFor older photos, switch to Playback and tap Check for missing photos. Removed copies stay off the phone.");
        s.add("Done",true,()->{});s.show();
    }
    void qualityHelp(){
        boolean approx=a.album.prefs.getBoolean("approx33",false);
        SharedPreferences p=a.album.prefs;
        int w=p.getInt("offeredW34",0),h=p.getInt("offeredH34",0);
        String detail=missing>0&&w>0?"Last smaller copy   ·   "+w+" × "+h+"\n"+
            String.format(java.util.Locale.getDefault(),"%.1f MB received of %.1f MB expected.\n\n",p.getLong("offered34",0)/1e6,p.getLong("asked34",0)/1e6):"";
        Sheet s=new Sheet("Full originals only",detail+"Only verified full-size JPEGs are saved. Smaller copies stay pending. Camera files never change.\n\n"+
            (approx?"Early GPS is on. A missing tag can be estimated on the phone copy. Turn off early GPS in GPS options to keep the exact file.":"Early GPS is off. Only tags recorded by the camera are kept."));
        s.add("How to set Original on Lumix",true,this::originalGuide);
        if(android.os.Build.VERSION.SDK_INT>=34)s.add("Make an Ultra HDR copy",false,()->new PhoneHdr(this).start());
        boolean recover=p.getBoolean("recover35",true);
        s.add("Playback recovery  ·  "+(recover?"On":"Off"),false,()->{
            Sheet r=new Sheet("Playback recovery","If the camera sends a smaller copy, Stillport can request the full-size gallery once on that connection. It first checks that you’ve already selected Playback and the camera is idle.\n\nAuto Transfer stays on. Some cameras may still send smaller files.");
            r.add(recover?"Turn recovery off":"Turn recovery on",true,()->{
                p.edit().putBoolean("recover35",!recover).apply();qualityHelp();
            });
            r.add("Cancel",false,()->{});r.show();
        });
        s.add("GPS options",false,this::gpsHelp);
        s.add("Done",true,()->{});s.show();
    }
    void gpsHelp(){
        boolean approx=a.album.prefs.getBoolean("approx33",false);
        Sheet s=new Sheet("Location on photos","Turn on Location Logging in the camera’s Bluetooth menu. Wait for a solid GPS icon for the best accuracy. A phone fix alone doesn’t confirm a tag on the photo.\n\n"+
            (approx?"Early GPS is on. Photos taken up to 60 seconds before the first fix can get an approximate tag on this connection.":"Early GPS is off. Only location recorded by the camera is kept."));
        s.add("Review missing GPS",true,()->GpsReview.start(this));
        s.add(approx?"Turn off early GPS":"Fill early GPS gaps",false,this::toggleApprox);
        s.add("Camera link & permissions",false,()->open(false));s.add("Done",false,()->{});s.show();
    }
    void toggleApprox(){
        SharedPreferences p=a.album.prefs;
        boolean enabled=p.getBoolean("approx33",false);
        Sheet s=new Sheet(enabled?"Keep exact files?":"Add approximate GPS?",enabled?
            "Future imports will keep only the location recorded by the camera. Existing photos stay as they are.":
            "If a photo lacks GPS, use the first good phone fix taken up to 60 seconds later on this connection. It can be wrong if you move or the camera clock is off.\n\nOnly the phone copy’s metadata changes. Backups and shared files can reveal this location. One fix stays in memory until disconnect.");
        s.add(enabled?"Use exact file":"Enable early GPS",true,()->{
            p.edit().putBoolean("approx33",!enabled).apply();
            if(Link.live!=null)Link.live.early.clear();refresh();
        });s.add("Cancel",false,()->{});s.show();
    }
    static boolean idle(Transfer t){
        return t!=null&&t.shots!=null&&t.shots.directory!=null&&!t.receiving;
    }
    void check(){
        Link l=Link.live;
        if(l==null||!l.shots){open(false);return;}
        if(l.checkQueued()&&Transfer.live==null)l.card.clearRequest();
        else toast(l.checkMissing());
        refresh();
    }
    void primary(){
        Link l=Link.live;Transfer t=Transfer.live;
        if(t!=null&&!idle(t)){
            Sheet s=new Sheet("Pause this transfer?","Finished originals stay on the phone. The next transfer skips verified files.");
            s.add("Pause",false,()->{if(Transfer.live==t)t.cancel();});
            s.add("Keep going",true,()->{});s.show();return;
        }
        if(l==null||l.pair||l.restore){
            open(l==null&&a.album.prefs.getBoolean("configured18",false)&&a.album.prefs.contains("paired7"));return;
        }
        if(l.canRejoin()&&l.rejoinNative(false)){toast("Retrying camera Wi-Fi");refresh();return;}
        if(l.shots)check();else if(l.card.nativeRequest)transferHelp();else l.queueAfterShooting();
        refresh();
    }
    String time(long value){
        if(System.currentTimeMillis()-value>=0&&System.currentTimeMillis()-value<60000)return "Just now";
        return android.text.format.DateUtils.getRelativeTimeSpanString(value,System.currentTimeMillis(),60000,android.text.format.DateUtils.FORMAT_ABBREV_RELATIVE).toString();
    }
    static boolean liveRetry(Link l){return l!=null&&l.canRejoin();}
    void refresh(){
        if(manual)return;
        SharedPreferences p=a.album.prefs;Link l=Link.live;Transfer t=Transfer.live;
        boolean paired=p.contains("paired7"),pending=p.contains("pending7"),on=l!=null,connected=on&&l.eligible;
        boolean setup=on&&(l.pair||l.restore);
        boolean retry=liveRetry(l);
        boolean active=t!=null&&!idle(t);
        boolean live=on?l.shots:a.album.delivery()==Delivery.LIVE;
        boolean queued=on&&!setup&&(live?l.checkQueued():l.quick());

        if(dirty){missing=a.album.missingOriginals();dirty=false;}
        int count=missing;
        String pendingTitle=count+(count==1?" original pending":" originals pending");
        String state=retry?"WI-FI OFFLINE":active?(t.joined26==0?"CONNECTING":t.receiving?"RECEIVING":"CHECKING"):idle(t)?"WI-FI CONNECTED":connected?"CONNECTED":on?"LISTENING":paired?"LINK OFF":"WELCOME";
        int color=retry?amber:active||connected||idle(t)?mint:paired&&!on?amber:0xffafd2c5;
        badge.setText("●   "+state);badge.setTextColor(color);art.signal(color);
        eyebrow.setText(paired?"LUMIX":"SETUP");
        stages.setVisibility(paired&&(connected||t!=null)?0:8);
        stageState(bluetoothStage,connected?mint:gray);
        stageState(networkStage,t!=null&&t.joined26>0?mint:gray);
        boolean some=connected&&l.saves>0||t!=null&&t.album!=null&&t.album.jpegSaved>0;
        stageState(saveStage,active?gray:count>0?amber:some?mint:gray);
        saveStage.setText(active&&t.joined26==0?"Save":active?"Checking":count>0?"Pending":some?"Saved":"Save");
        String heading,body,button;
        if(active){
            boolean joining=t.joined26==0&&t.linked;
            heading=joining?"Joining camera Wi-Fi":t.heading;
            body=joining?"Leave the camera on. Approve the connection if Android asks.":
                t.receiving&&"Receiving originals…".equals(t.heading)?"Keep shooting. Wait for the camera’s send icon to clear before switching off.":t.message;
            button="Pause transfer";
        }else if(pending||setup){
            heading=pending?"Confirm pairing":"Pairing your Lumix";
            body=pending?"Check your camera’s pairing message.":l.status;
            button="Continue setup";
        }else if(!paired){
            heading="Connect your Lumix";
            body="Pair once to save full-size JPEGs as you shoot. Your photos stay on the camera too.";
            button="Pair camera";
        }else if(!on){
            heading=count>0?pendingTitle:"Camera link off";
            body="Turn the link on to listen for your paired camera in the background.";
            button="Enable camera link";
        }else if(on&&l.radioOff){
            heading="Bluetooth is off";body="Turn on Bluetooth on your phone. Stillport will reconnect automatically.";button="Camera link";
        }else if(!live&&l.card.nativeRequest){
            heading="Auto Transfer detected";body="Your camera is ready to send photos as you shoot.";button="Set up Auto Transfer";
        }else if(retry){
            heading="Wi-Fi didn’t connect";
            body="Bluetooth is still connected. If the camera is waiting to send photos, keep it on and try again.";
            button="Retry camera Wi-Fi";
        }else if(queued){
            heading="Waiting for Wi-Fi";body=live&&l.card.inspecting(l.now())?"Camera settings check queued for up to five minutes. Keep Stillport open and leave the camera in Playback.":"The check is queued for up to five minutes. Your Lumix must request Wi-Fi before Stillport can read the card.";button="Cancel check";
        }else if(connected&&l.launched&&!idle(t)){
            heading="Starting camera Wi-Fi";body="Leave your Lumix on and approve the connection if Android asks.";button="Connection details";
        }else if(count>0){
            heading=pendingTitle;
            boolean offered=p.getLong("offered34",0)>0;
            body=!idle(t)&&connected&&l.transferResult.startsWith("Wi-Fi unavailable")?
                "The camera declined Wi-Fi. Waiting for its next Auto Transfer request.":
                !idle(t)&&connected&&l.transferResult.equals("Camera Wi-Fi unavailable")?
                "Bluetooth connected. Wi-Fi didn’t join. Approve the camera network when prompted.":
                idle(t)&&t.shots.checkedGallery&&offered?"Choose Original via Fn4 in shooting mode. See Photo quality for the steps.":
                (offered?"Smaller copy skipped. ":"")+"When you finish shooting, press Playback and check the card. Keep the camera on.";
            button="Check for missing photos";

        }else if(idle(t)){
            boolean saved=t.album.jpegSaved>0;
            boolean complete=t.heading.equals("Card checked"),incomplete=t.heading.equals("Removed photos skipped")||t.heading.equals("Check paused")||t.heading.equals("Waiting for next photo");
            heading=complete||incomplete?t.heading:saved?"Originals received":"Ready for photos";
            body=complete?p.getString("summary34",t.message):incomplete?t.message:saved?"Keep shooting. Wait for the send icon to clear before switching off.":t.message;
            button="Check for missing photos";
        }else if(connected){
            heading=live?(l.saves>0?"Ready for more":"Camera connected"):l.transferResult.startsWith("Up to date")?"Card checked":"Ready to sync";
            body=live?"Keep shooting. Your camera starts Wi-Fi when it has photos to send.":
                "Choose Playback on the camera and leave it on while the originals transfer.";
            if(live&&l.transferResult.startsWith("Wi-Fi unavailable")){
                heading="Wi-Fi request declined";
                body="Bluetooth is still connected. Check for a prompt on your camera. Stillport will listen for another request.";
            }else if(live&&l.transferResult.equals("Camera Wi-Fi unavailable")){
                heading="Wi-Fi didn’t connect";
                body="Keep your camera on and check for a connection prompt on this phone.";
            }
            button=live?"Check for missing photos":"Sync originals";
        }else{
            heading="Waiting for Lumix";
            body="Turn on your Lumix to start. Stillport listens in the background while the camera link is on.";
            button=live?"Check for missing photos":"Queue original sync";
        }
        boolean session=connected&&l.saves>0;
        savedStatus.setVisibility(session?0:8);
        if(session){
            String tags=l.estimates>0&&l.estimates==l.withGps?l.withGps+" with estimated GPS":
                l.withGps+" with GPS"+(l.estimates==0?"":" ("+l.estimates+" approx.)");
            savedStatus.setText(l.saves+" saved   ·   "+tags);
        }
        if(!title.getText().toString().equals(heading))title.setText(heading);
        caption.setText(body);action.setText(button);
        action.setOnClickListener(v->{
            if("Camera link".equals(button)||"Connection details".equals(button))open(false);else primary();
        });
        progress.setVisibility(active?0:8);
        if(active){progress.setIndeterminate(t.progress<0);if(t.progress>=0)progress.setProgress(t.progress);}
        connection.setText(!paired?"Set up":!live?"Off":!on?"Paused":idle(t)?"Ready":active?"In progress":"On");
        connection.setTextColor(paired&&live&&on?mint:gray);
        boolean quick=p.getBoolean("quickWifi38",false);
        radio.setText(!quick?"Off":a.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)!=0?"Needs location":
            connected&&t!=null&&t.joined26>0?"Connected":!p.contains("learned38")?"Learning":"On");
        radio.setTextColor(quick?mint:gray);
        quality.setText(count>0?"Check size":"Full originals");
        gps.setTextColor(connected&&l.gps&&l.located&&Cadence.fresh(l.now(),l.lastFix)?mint:gray);
        gps.setText(!paired?"Set up":!on?p.getBoolean("gps18",false)?"Paused":"Off":!connected?(l.gps?"Standby":l.gpsDeferred?"Resume GPS":"Off"):l.gpsSummary());
        long saved=p.getLong("lastSave34",0);
        String last=p.getString("last","").replace("   •   ","  ·  ");
        long lastTime=p.getLong("lastTime",0);
        latest.setText(saved!=0?"Last save  ·  "+time(saved):lastTime!=0?"Last check  ·  "+time(lastTime):"Your photo folder");
        int width=p.getInt("width34",0),height=p.getInt("height34",0);
        history.setText(saved>0&&width>0?width+" × "+height+"  ·  "+String.format(java.util.Locale.getDefault(),"%.1f MB",p.getLong("size34",0)/1000000.0)+(p.getBoolean("tagged34",false)?"  ·  Approx. GPS":""):
            last.isEmpty()?"Set up backup in Google Photos":last);
        long checked=p.getLong("checked34",0);
        String summary=p.getString("summary34","");
        boolean marker=count>0&&!active&&!heading.equals(pendingTitle);
        about.setVisibility(marker||checked>0&&!summary.isEmpty()&&checked>=saved&&!heading.equals("Card checked")?0:8);
        about.setTextColor(marker?amber:gray);about.setText(marker?pendingTitle:summary);
    }
}
