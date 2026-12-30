package dev.stillport;

import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.location.*;
import android.os.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import static dev.stillport.Legacy.*;

public final class Link extends Service implements LocationListener {
    static Link live;
    final Handler ui=new Handler(Looper.getMainLooper());
    final Map<String,BluetoothGattCharacteristic> chars=new HashMap<>();
    Album album;
    NotificationManager nm;
    BluetoothLeScanner scanner;
    ScanCallback scan;
    BluetoothGatt link;
    int reads,earlyRetries;
    String proposed="";
    void trace(String message){
        log+="\n"+now()+"ms  "+message;
        if(log.length()>3600)log=log.substring(log.length()-3400);
        android.util.Log.i("StillportLink",message);
    }
    String known="",candidate="",ssid="",status="",pending="",log="";
    boolean shots,requestedShot;
    final CardPass card=new CardPass();
    long emptyAt,lastNativeSave;
    // These counters follow the verified Bluetooth link across Wi-Fi handoffs.
    // No photo identifiers, signal payloads, timestamps or coordinates.
    int saves,withGps,estimates;
    void newOriginal(boolean tagged,boolean estimate){
        lastNativeSave=now();emptyRuns=0;saves++;
        if(tagged)withGps++;
        if(estimate)estimates++;
        trace("Phone saves "+saves+" • GPS and time "+withGps+" • estimated "+estimates);
    }
    boolean canRejoin(){
        return eligible&&shots&&accepted&&!joined&&!launched&&!stopping&&startIssued&&
            card.nativeRequest&&lateUntil>0&&now()<=lateUntil&&!lateUsed&&Transfer.live==null;
    }
    int emptyRuns;
    final Runnable deferredShot=()->{if(this.requestedShot&&this.eligible&&!this.launched)activate(false);};
    void observedQueue(boolean empty){
        emptyRuns=empty?emptyRuns+1:0;
        emptyAt=now();
    }
    void expediteShot(){
        emptyRuns=0;
        ui.removeCallbacks(deferredShot);
        if(requestedShot&&eligible&&!launched)activate(false);
    }
    boolean checkQueued(){return card.queued(now());}
    String checkMissing(){
        if(!shots||stopping)return "Camera link is off";
        Transfer t=Transfer.live;
        if(t!=null&&t.receiving)return "Already checking photos";
        card.request(now());
        if(t!=null&&t.shots==queue&&queue.directory!=null&&!queue.closed){
            t.checkBacklog(true);
            return "Checking camera";
        }
        if(!eligible)visibleAgain();
        else if(requestedShot)expediteShot();
        else if(rejoinNative(false))return "Retrying camera Wi-Fi";
        return "Ready to check on the next camera request";
    }
    boolean nativeWifi(){return shots;}
    ShotQueue queue=new ShotQueue();
    void use(Delivery next){
        ui.removeCallbacks(wifiDelay);ui.removeCallbacks(joinLater);ui.removeCallbacks(deferredShot);
        boolean incoming=requestedShot;
        card.clearRequest();card.checked=false;lastVerifiedJoin=0;warmJoin=firstJoin=false;
        lateUntil=0;wifiAttempted=false;checks=0;transferResult="";
        queue.closed=true;queue=new ShotQueue();
        shots=next.live;auto=next.automatic;requestedShot=false;
        if(!eligible)return;
        if(shots){
            show("Waiting for Auto Transfer");
            if(incoming){requestedShot=true;expediteShot();}
        }else if(!card.canStartGallery()){
            show("Waiting for the next camera connection");
        }else{
            show("Ready for Playback");
            scheduleWifi();
        }
    }
    void shotSignal(String key,int code){
        if(key.equals("e182ec43")&&code==1){
            card.nativeRequest=true;
            if(!shots){
                requestedShot=true;
                ui.removeCallbacks(wifiDelay);
                trace("Camera requested Auto Transfer • direct check held");
                if(eligible&&!launched)show("Camera Auto Transfer is on");
                return;
            }
        }
        if(!shots){
            if(key.equals("e182ec43")&&code==2||key.equals("48669da0")&&code==3)requestedShot=false;
            if(key.equals("48669da0")&&(code==1||code==2)&&joined&&Transfer.live!=null&&Transfer.live.linked)
                Transfer.live.cancel();
            return;
        }
        if(key.equals("e182ec43")){
            if(code==1&&!launched){
                if(queue.closed)queue=new ShotQueue();
                requestedShot=true;trace("Auto Transfer requested");
                long delay=Cadence.nextNative(emptyRuns,emptyAt,now(),checkQueued()||queue.sequence>queue.handled,lastNativeSave);
                if(emptyRuns==2&&delay==0)trace("Recent capture • joining on camera request");
                if(eligible&&delay>0){
                    ui.removeCallbacks(deferredShot);
                    ui.postDelayed(deferredShot,delay);
                    trace("Repeated empty queue • waiting "+delay+" ms");
                }else if(eligible)activate(false);
            }else if(code==2){trace("Camera ended Wi-Fi request");stopShots();}
        }else if(key.equals("48669da0")){
            if(code==1||code==2){
                if(queue.closed)queue=new ShotQueue();
                queue.sequence++;trace("Photo queue signalled");expediteShot();
                // A real pending photo can arrive before our delayed Android request.
                if(eligible&&launched&&startIssued&&!joined&&ui.hasCallbacks(joinLater)){
                    wifiGuard=0;trace("Photo available • joining now");joinWifi();
                }
                if(Transfer.live!=null&&Transfer.live.shots==queue)Transfer.live.pump();
            }else if(code==3){trace("Camera ended transfer queue");stopShots();}
        }
    }
    void stopShots(){
        startIssued=false;
        lateUntil=0;ui.removeCallbacks(deferredShot);requestedShot=false;queue.closed=true;ui.removeCallbacks(joinLater);
        if(Transfer.live!=null&&Transfer.live.shots==queue)Transfer.live.cameraStopped();
        else if(shots&&launched){launched=joined=false;gate.started=false;}
    }
    boolean restore,pair,gps,auto,accepted,located,registered,launched,joined,eligible,stopping;
    int failures,step;
    long nextAuto,connectedAt,lastFix,scanStart,detectedAt,wifiAt,fixSample;
    static final Cadence scans=new Cadence();
    boolean boost=true,reconnecting,wifiAttempted,tail,extend,automaticCheck;
    int checks;
    String scanTier="off";
    long scanPhase,connectNanos;
    int boot(){return android.provider.Settings.Global.getInt(getContentResolver(),"boot_count",-1);}
    boolean quick(){
        SharedPreferences p=album.prefs;
        return p.contains("quick26")&&Cadence.expedited(now(),p.getLong("quick26",-1),boot(),p.getInt("boot26",-2));
    }
    void runQueued(){
        if(shots||!eligible||stopping||launched||Transfer.live!=null)return;
        if(!quick()){scheduleWifi();return;}
        if(!pending.isEmpty()){ui.postDelayed(this::runQueued,200);return;}
        activate(false);
    }
    void queueAfterShooting(){
        if(shots||pair||restore||stopping||Transfer.live!=null||launched)return;
        if(quick()){album.prefs.edit().remove("quick26").apply();scheduleWifi();return;}
        if(eligible){activate(false);return;}
        album.prefs.edit().putLong("quick26",now()).putInt("boot26",boot()).apply();
        visibleAgain();
    }
    void skipCheck(){
        if(!eligible||launched||!auto)return;
        ui.removeCallbacks(wifiDelay);
        album.prefs.edit().remove("quick26").remove("due26").apply();
        wifiAttempted=true;
        transferResult="GPS only this connection • sync when finished";
        show(transferResult);
    }
    final Runnable settle=()->{PowerStats.app.scanTimers++;if(scan!=null&&!stopping){boolean next=extend;stopScan();tail=next;scanNow();}};
    long now(){return SystemClock.elapsedRealtime();}
    boolean gpsDeferred,continuous,watching,radioOff;
    final BroadcastReceiver bluetoothState=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){
            if(stopping||!BluetoothAdapter.ACTION_STATE_CHANGED.equals(i.getAction()))return;
            try{
                int state=getSystemService(BluetoothManager.class).getAdapter().getState();
                if(state==BluetoothAdapter.STATE_TURNING_OFF||state==BluetoothAdapter.STATE_OFF)waitBluetooth();
                else if(state==BluetoothAdapter.STATE_ON&&radioOff){
                    radioOff=false;failures=0;boost=false;scanStart=now();scanNow();
                }
            }catch(SecurityException e){finishLink("Allow Nearby devices to resume");}
        }
    };
    void waitBluetooth(){
        if(!continuous){finishLink("Bluetooth off");return;}
        if(radioOff)return;
        radioOff=true;closeRadio();show("Waiting for Bluetooth");
    }
    void promote(boolean withGps){
        startForeground(17,notification(),android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE|
            (withGps?android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION:0));
    }
    void visibleAgain(){
        restoreGps();
        // A visible launch is an explicit opportunity, never a periodic wake-up.
        if(stopping||pair||restore||radioOff||link!=null||scan==null||!"low".equals(scanTier)
            ||failures!=0||now()-scanPhase<31000||!scans.canBoost(now()))return;
        stopScan();reconnecting=false;boost=true;scanNow();
    }
    void restoreGps(){
        if(!gpsDeferred||!Resume.location(this,true)||stopping)return;
        try{
            promote(true);gpsDeferred=false;gps=true;
            if(eligible)ready();
            refreshNotice();
        }catch(SecurityException ignored){gps=false;gpsDeferred=true;haltGps();refreshNotice();}
    }
    String gpsSummary(){
        if(gpsDeferred)return "Open Stillport for GPS";
        if(!gps)return "Off";
        if(!eligible)return "Waiting for camera";
        if(!located)return gate!=null&&gate.requested?"Check phone location":"Paused by camera";
        if(lastFix==0)return "No fix sent yet";
        return Cadence.fresh(now(),lastFix)?"Sent "+Math.max(0,(now()-lastFix)/1000)+"s ago":"Waiting for fix";
    }
    void scheduleWifi(){
        if(!auto||!eligible||launched||stopping||wifiAttempted||!card.canStartGallery())return;
        ui.removeCallbacks(wifiDelay);
        long t=now();
        ui.postDelayed(wifiDelay,Cadence.waitForWifi(t,connectedAt,nextAuto));
    }
    String transferResult="";
    Legacy gate;
    final Runnable deadline=()->fail("Timeout during "+pending);
    final Runnable scanLimit=()->fail(restore?"Turn on the registered camera in shooting mode":"No pairing signal • check the pairing screen");
    final Runnable confirmLimit=()->finishLink("No readiness signal • check Location Logging on camera");
    final Runnable wifiDelay=()->activate(true);
    final Runnable scanAgain=()->{PowerStats.app.scanTimers++;scanNow();};
    public IBinder onBind(Intent i){return null;}
    void refreshNotice(){
        if(!stopping&&live==this)try{nm.notify(17,notification());}catch(RuntimeException ignored){}
    }
    final Runnable staleFix=()->refreshNotice();
    Notification notification(){
        PendingIntent open=PendingIntent.getActivity(this,20,new Intent(this,pair||restore?LinkScreen.class:Main.class),PendingIntent.FLAG_IMMUTABLE);
        String location=gpsDeferred?"Open Stillport to resume GPS":"";
        if(gps&&eligible){
            location=!located?"GPS "+gpsSummary():Cadence.fresh(now(),lastFix)?
                "GPS sent • check camera icon":"GPS not ready • wait for solid icon";
        }
        String detail=location.isEmpty()?status:location+"\n"+status;
        boolean idle=!pair&&!restore&&!eligible&&link==null;
        Notification.Builder b=new Notification.Builder(this,"link7").setSmallIcon(getApplicationInfo().icon)
            .setContentTitle(idle?"Stillport":pair?"Pair Lumix":"Lumix")
            .setContentText(idle?(radioOff?"Bluetooth off":gpsDeferred?"Waiting for Lumix • tap for GPS":"Waiting for Lumix"):location.isEmpty()?status:location)
            .setShowWhen(false).setContentIntent(open).setOnlyAlertOnce(true).setOngoing(true);
        if(!idle)b.setStyle(new Notification.BigTextStyle().bigText(detail));
        for(String action:new String[]{"Sync","Skip","Stop"}){
            if(action.equals("Skip")&&(!auto||!eligible||wifiAttempted||launched))continue;
            if(action.equals("Sync")&&(shots||!card.canStartGallery()||!eligible||launched))continue;
            PendingIntent pi=PendingIntent.getService(this,22,new Intent(this,Link.class).setAction(action),PendingIntent.FLAG_IMMUTABLE);
            b.addAction(new Notification.Action.Builder(null,action.equals("Sync")?"Sync now":action.equals("Skip")?"Skip Wi-Fi":"Stop",pi).build());
        }
        return b.build();
    }
    void show(String s){
        if(s.equals(status))return;
        status=s;
        if(!s.startsWith("Photo "))trace(s);
        if(!stopping&&live==this)try{nm.notify(17,notification());}catch(RuntimeException ignored){}
    }
    public int onStartCommand(Intent i,int flags,int startId){
        boolean resume=i==null||"Resume".equals(i.getAction());
        if(i==null)i=new Intent();
        if("Stop".equals(i.getAction())){finishLink("Stopped");return START_NOT_STICKY;}
        if("Skip".equals(i.getAction())){if(live==this)skipCheck();else stopSelf();return continuous?START_STICKY:START_NOT_STICKY;}
        if("Sync".equals(i.getAction())){if(live==this)activate(false);else stopSelf();return continuous?START_STICKY:START_NOT_STICKY;}
        if(live!=null){
            if(i.getBooleanExtra("visible",false))visibleAgain();
            return continuous?START_STICKY:START_NOT_STICKY;
        }
        if(resume){
            SharedPreferences p=getSharedPreferences("album",0);
            if(!Resume.enabled(this,p)){stopSelf();return START_NOT_STICKY;}
            boolean want=p.getBoolean("gps18",false);
            gpsDeferred=want&&!Resume.location(this,i.getBooleanExtra("visible",false));
            i.putExtra("gps",want&&!gpsDeferred).putExtra("auto",p.getBoolean("auto18",false));
            boost=i.getBooleanExtra("visible",false);
        }
        live=this;album=new Album(this);pair=i.getBooleanExtra("pair",false);
        restore=!pair&&i.getBooleanExtra("restore",false)&&!album.prefs.contains("paired7")&&!album.prefs.contains("pending7");
        shots=!pair&&!restore&&album.prefs.getBoolean("live27",false);
        gps=!pair&&!restore&&i.getBooleanExtra("gps",false);auto=!shots&&!pair&&i.getBooleanExtra("auto",false);
        continuous=!pair&&!restore&&album.prefs.getBoolean("keep21",false);
        try{
            nm=getSystemService(NotificationManager.class);
            NotificationChannel channel=new NotificationChannel("link7","Camera link",NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);channel.setSound(null,null);channel.enableVibration(false);
            nm.createNotificationChannel(channel);
            try{promote(gps);}catch(SecurityException e){
                if(!gps||!continuous)throw e;
                gps=false;gpsDeferred=true;promote(false);
            }
            ssid=album.vault(album.prefs.getString("linkWifi",""),false).split("\n",-1)[0];
            if(!pair&&!restore)album.prefs.edit().putString("linkStatus","Link paused • open Stillport to resume").apply();
            if(!pair&&!restore)known=album.vault(album.prefs.getString("paired7",""),false);
            if(!pair&&(ssid.isEmpty()||(!restore&&known.isEmpty())))throw new IllegalStateException();
            if(continuous){
                // Protected Bluetooth system action. Always check actual adapter state.
                registerReceiver(bluetoothState,new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),Context.RECEIVER_EXPORTED);
                watching=true;
            }
            scanStart=now();
            scanNow();
        }catch(Exception e){finishLink("Cannot start • check permissions and saved camera");}
        return continuous&&!stopping?START_STICKY:START_NOT_STICKY;
    }
    void scanNow(){
        if(stopping)return;
        try{
            long delay=scans.delay(now());
            if(delay>0){show("Bluetooth cooling down • retrying shortly");ui.postDelayed(scanAgain,delay);return;}
            boolean fast=scans.begin(now(),boost&&!pair&&!restore);
            boolean afterBurst=tail&&!pair&&!restore;
            tail=false;
            boolean balanced=afterBurst||fast&&reconnecting;
            extend=fast&&!balanced;
            boost=false;
            scanner=getSystemService(BluetoothManager.class).getAdapter().getBluetoothLeScanner();
            if(scanner==null){waitBluetooth();return;}
            show(pair?"Waiting for pairing mode":restore?"Restoring • keep the camera awake and phone unlocked":"Listening for camera");
            scan=new ScanCallback(){
                int previous=-100;boolean firstCallback=true;
                public void onScanFailed(int e){if(scan==this)finishLink("Scan failed • Android "+e);}
                public void onScanResult(int type,ScanResult r){
                    long delivered=SystemClock.elapsedRealtimeNanos();
                    if(scan!=this||stopping)return;
                    long age=delivered-r.getTimestampNanos();
                    if(firstCallback&&!restore&&!pair){
                        firstCallback=false;
                        trace("First filtered callback • result age "+age/1000000+" ms • tier "+scanTier);
                    }
                    PowerStats.app.results++;
                    ScanRecord rec=r.getScanRecord();if(rec==null)return;
                    byte[] m=rec.getManufacturerSpecificData(Signals.COMPANY);
                    if(restore&&Signals.model(rec.getDeviceName())&&previous!=Signals.code(m)){
                        previous=Signals.code(m);
                        trace("Camera signal • code "+previous+" • connectable "+r.isConnectable()+" • service "+
                            (rec.getServiceUuids()!=null&&rec.getServiceUuids().contains(ParcelUuid.fromString(SESSION))));
                    }
                    if(!allowed(pair,Signals.model(rec.getDeviceName()),rec.getServiceUuids()!=null&&
                        rec.getServiceUuids().contains(ParcelUuid.fromString(SESSION)),r.isConnectable(),
                        age<0?-1:age/1000000,m,restore?fingerprint(m):known))return;
                    detectedAt=now();trace("Discovery "+(detectedAt-scanStart)+" ms since listening • requested "+scanTier+
                        " for "+(detectedAt-scanPhase)+" ms • result age "+age/1000000+" ms");
                    candidate=fingerprint(m);stopScan();gate=new Legacy();gate.paired=!pair;
                    show("Checking camera services");
                    try{
                        BluetoothDevice device=r.getDevice();
                        connectNanos=SystemClock.elapsedRealtimeNanos();
                        link=device.connectGatt(Link.this,false,events);
                        trace("Callback to connect call "+(connectNanos-delivered)/1000000+" ms");
                        if(link==null)fail("Bluetooth unavailable");else expect("connecting",18000);
                    }catch(RuntimeException e){fail("Bluetooth permission unavailable");}
                }
            };
            ScanFilter filter=new ScanFilter.Builder().setServiceUuid(ParcelUuid.fromString(SESSION))
                .setManufacturerData(Signals.COMPANY,filterData(pair,restore,known)).build();
            // Foreground recovery listens for a short window including scan-response names.
            scanPhase=now();
            scanTier=restore||fast&&!balanced?"fast":pair||balanced?"balanced":"low";
            scanner.startScan(restore?null:Collections.singletonList(filter),new ScanSettings.Builder().setReportDelay(0).setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES).setScanMode(restore||(fast&&!balanced)?
                ScanSettings.SCAN_MODE_LOW_LATENCY:pair||balanced?
                ScanSettings.SCAN_MODE_BALANCED:ScanSettings.SCAN_MODE_LOW_POWER).build(),scan);
            (fast||balanced||pair||restore?PowerStats.app.boost:PowerStats.app.low).start();
            if(fast||afterBurst)ui.postDelayed(settle,afterBurst?Cadence.TAIL:balanced?Cadence.RECONNECT:Cadence.BURST);
            if(pair||restore)ui.postDelayed(scanLimit,90000);
        }catch(RuntimeException e){finishLink("Bluetooth scan unavailable");}
    }
    void stopScan(){
        tail=extend=false;PowerStats.app.boost.stop();PowerStats.app.low.stop();
        ui.removeCallbacks(settle);ui.removeCallbacks(scanLimit);ScanCallback old=scan;scan=null;
        if(old!=null)try{scanner.stopScan(old);}catch(Exception ignored){}
    }
    void expect(String phase,int ms){
        pending=phase;ui.removeCallbacks(deadline);ui.postDelayed(deadline,ms);
    }
    void clear(){pending="";ui.removeCallbacks(deadline);}
    void dispatch(BluetoothGatt g,Runnable r){
        ui.post(()->{if(g!=link||stopping)return;try{r.run();}catch(RuntimeException e){fail("Bluetooth error • "+pending);}});
    }
    String key(BluetoothGattCharacteristic c){return c.getUuid().toString().substring(0,8);}
    final BluetoothGattCallback events=new BluetoothGattCallback(){
        public void onConnectionStateChange(BluetoothGatt g,int s,int state){dispatch(g,()->{
            if(s!=0||state==BluetoothProfile.STATE_DISCONNECTED){
                if(s==133&&pair&&earlyRetries++==0&&(pending.equals("connecting")||pending.equals("discovery"))){
                    show("Bluetooth interrupted before setup • retrying once");closeRadio();ui.postDelayed(scanAgain,3500);return;
                }
                fail("Link closed • Android "+s+" during "+pending);return;
            }
            if(state==BluetoothProfile.STATE_CONNECTED){expect("discovery",12000);if(!g.discoverServices())fail("Discovery unavailable");}
        });}
        public void onServicesDiscovered(BluetoothGatt g,int s){dispatch(g,()->{
            if(s!=0){fail("Discovery failed • "+s);return;}
            Map<String,Integer> actual=new HashMap<>();
            for(BluetoothGattService svc:g.getServices())for(BluetoothGattCharacteristic c:svc.getCharacteristics()){
                String path=svc.getUuid()+"/"+c.getUuid();
                actual.put(path,c.getProperties());
                for(String[] p:notices)if(path.equals(p[0]+"/"+p[1])&&(c.getProperties()&16)!=0)chars.put(p[1].substring(0,8),c);
                for(String[] p:profile)if(path.equals(p[0]+"/"+uuid(p)))chars.put(p[1],c);
            }
            if(!matches(actual)){
                for(String[] p:profile)if((actual.getOrDefault(p[0]+"/"+uuid(p),0)&Integer.parseInt(p[3]))==0)log+="\nRequired property missing • "+p[1];
                finishLink("Profile mismatch • no commands sent");return;
            }
            trace("Profile matched • identity properties "+chars.get(ID).getProperties()+" • name "+chars.get(NAME).getProperties());
            clear();step=0;advance();
        });}
        public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int s){dispatch(g,()->{
            if(!pending.equals(key(d.getCharacteristic())))return;
            if(s!=0){finishLink("Subscription rejected • "+pending+" • "+s);return;}trace("Subscription enabled "+pending);clear();advance();
        });}
        public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic c,int s){dispatch(g,()->{
            if(!pending.equals(key(c)))return;
            String k=pending;clear();
            if(s!=0){finishLink("Camera declined • "+k+" • "+s);return;}
            if(pair)trace("Write completed "+k);
            if(k.equals(ID))write(NAME,"Stillport".getBytes(StandardCharsets.US_ASCII));
            else if(k.equals(NAME)){
                reads=0;
                BluetoothGattCharacteristic info=g.getService(UUID.fromString(SESSION)).getCharacteristic(INTRO);
                if(info==null||(info.getProperties()&2)==0){finishLink("Initial information not supported");return;}
                expect("Initial information",7000);
                if(!g.readCharacteristic(info))finishLink("Initial information unavailable");
            }
            else if(k.equals(AP)){startIssued=true;write(START,new byte[]{(byte)(nativeWifi()?1:3)});}
            else if(k.equals(START)&&launched){
                show("Camera Wi-Fi requested");
                if(!joined)planJoin();
            }
            else if(k.equals(GPS)&&located){
                boolean first=lastFix==0;
                boolean renewed=!Cadence.fresh(now(),lastFix);
                lastFix=fixSample;cancelQuickFix();cacheDeferred=false;
                ui.removeCallbacks(staleFix);
                ui.postDelayed(staleFix,Math.max(1,15001-(now()-lastFix)));
                if(renewed)refreshNotice();
                if(first){
                    trace("First GPS acknowledgment "+(now()-connectedAt)+" ms");
                    if(!launched&&transferResult.isEmpty())show("Camera connected");
                    scheduleWifi();
                }
            }
            if(cacheDeferred&&pending.isEmpty()&&lastFix==0&&located&&gate.maySend()){
                cacheDeferred=false;
                trace("Checking fresh fix after Wi-Fi setup write");
                tryCached(getSystemService(LocationManager.class));
            }
        });}
        public void onCharacteristicRead(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value,int s){dispatch(g,()->{
            if(pending.equals("Initial information")&&c.getUuid().equals(INTRO)){
                // Never retain or inspect the initialization bytes. No password read.
                clear();trace("Initial information • GATT "+s);
                if(s!=0){finishLink("Camera introduction incomplete • check pairing screen");return;}
                readName(g,0);return;
            }
            if(!pending.equals(SSID)||!key(c).equals(SSID))return;clear();
            CameraNetwork network=CameraNetwork.parse(s==0?value:null);
            trace("SSID read "+reads+" • GATT "+s+" • "+network.description+" • "+network.comparison(ssid));
            if(network.retry(s,reads)){readName(g,reads==1?600:1500);return;}
            if(s!=0){finishLink("Bluetooth name read failed • Android "+s+" • return to camera pairing");return;}
            if(network.empty){finishLink("Camera returned an empty Wi-Fi name • reopen pairing");return;}
            if(network.name.isEmpty()){finishLink("Unknown Wi-Fi name format • copy link diagnostics");return;}
            if(!network.matches(ssid)){
                if(pair&&network.candidate()){
                    proposed=network.name;
                    show("Check the camera network below");
                    expect("network confirmation",90000);
                }else finishLink("Different network • check the camera screen and saved setup");
                return;
            }
            gate.verified=true;
            if(pair)joinWifi();else{
                show("Checking camera authorization");ui.postDelayed(confirmLimit,60000);ready();
            }
        });}
        public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value){dispatch(g,()->{
            String k=key(c);
            BluetoothGattCharacteristic expected=chars.get(k);
            if(expected==null)return;
            if(expected!=c&&(!expected.getUuid().equals(c.getUuid())||expected.getInstanceId()!=c.getInstanceId()||
                c.getService()==null||!expected.getService().getUuid().equals(c.getService().getUuid())))return;
            trace("Notification "+k+" • length "+value.length+((k.equals(CLOCK)||k.equals(REQUEST))&&value.length==1&&value[0]==1?" • requested":""));
            if(!pair&&!restore&&value.length==1)shotSignal(k,value[0]&255);
            if(value.length!=1)return;
            if(k.equals(ACK)&&nativeWifi()&&!launched&&lateUntil>0){
                if(value[0]==0)rejoinNative(true);
                else{
                    lateUntil=0;
                    trace("Camera Wi-Fi declined after timeout • code "+(value[0]&255));
                    transferResult="Wi-Fi unavailable • response "+(value[0]&255);
                    show(transferResult);
                }
                return;
            }
            if(k.equals(ACK)&&launched&&startIssued){
                trace("Wi-Fi response after "+(now()-wifiAt)+" ms • "+(joined?"request started":pending.equals(START)?"before write completion":"after write completion"));
                if(value[0]!=0){
                    startIssued=false;lateUntil=0;
                    trace("Camera Wi-Fi declined • code "+(value[0]&255));
                    if(!shots)card.declined=true;
                    ui.removeCallbacks(joinLater);
                    if(joined&&Transfer.live!=null){
                        // A late radio response cannot overrule an authenticated HTTP session.
                        if(Transfer.live.linked&&Transfer.live.joined26==0)
                            Transfer.live.end("Camera declined Wi-Fi","Check the transfer mode on the camera.");
                        return;
                    }
                    joined=launched=gate.started=requestedShot=false;
                    transferResult="Wi-Fi unavailable • response "+(value[0]&255);
                    show(transferResult);return;
                }
                ackSeen=true;
                if(joined){
                    if(Transfer.live!=null&&Transfer.live.shots==queue)Transfer.live.cameraResponded=true;
                    return;
                }
                trace("Camera Wi-Fi response 0");
                wifiGuard=0;if(!pending.equals(START))joinWifi();return;
            }
            if(!pending.equals(NAME)&&!pending.equals(SSID)&&!pending.equals("Initial information")&&!gate.verified)return;
            if(k.equals(REQUEST)){
                gate.requested=value[0]==1;
                if(!gate.requested){
                    haltGps();
                    if(eligible&&!launched)show("Connected • GPS paused");else refreshNotice();
                    if(eligible&&auto&&!wifiAttempted&&ui.hasCallbacks(wifiDelay)){
                        ui.removeCallbacks(wifiDelay);
                        ui.postDelayed(wifiDelay,Cadence.pauseDelay(now(),connectedAt,nextAuto));
                    }
                }else if(eligible)scheduleWifi();
            }
            if((k.equals(REQUEST)||k.equals(CLOCK))&&value[0]==1){
                accepted=true;if(!pair)ready();
            }
        });}
    };
    void readName(BluetoothGatt g,int delay){
        expect(SSID,delay+7000);
        ui.postDelayed(()->{
            if(g!=link||stopping||!pending.equals(SSID))return;
            reads++;
            try{
                if(!g.readCharacteristic(chars.get(SSID)))fail("Network name unavailable");
            }catch(RuntimeException e){finishLink("Bluetooth name read unavailable");}
        },delay);
    }
    void confirmNetwork(String expected,String password){
        if(!pair||stopping||proposed.isEmpty()||!proposed.equals(expected)||!pending.equals("network confirmation"))return;
        try{
            if(!album.prefs.edit().remove("channel20").remove("learned38").remove("ordinary39").remove("later41").remove("timing41").remove("handoff26").putString("linkWifi",album.vault(proposed+"\n"+password,true)).commit())
                throw new IllegalStateException();
            ssid=proposed;proposed="";clear();trace("Camera network confirmed locally");
            readName(link,200);
        }catch(Exception e){finishLink("Unable to save camera network");}
    }
    void advance(){
        String[] steps=subscriptions;
        while(step<steps.length){
            String k=steps[step++];BluetoothGattCharacteristic c=chars.get(k);if(c==null)continue;
            if(!link.setCharacteristicNotification(c,true)){fail("Notifications unavailable • "+k);return;}
            BluetoothGattDescriptor d=notificationDescriptor(c.getUuid(),c::getDescriptor);
            if(d!=null)trace("Subscription "+k+(d.getUuid().equals(STANDARD)?" • standard":" • matching UUID"));
            if(d==null){trace("Local subscription only "+k);continue;}
            expect(k,6000);
            if(link.writeDescriptor(d,BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)!=0)fail("Cannot subscribe • "+k);
            return;
        }
        show("Introducing Stillport");
        write(ID,wireBytes(album.linkIdentity()));
    }
    void write(String k,byte[] bytes){
        expect(k,7000);
        int type=noResponse(k,chars.get(k).getProperties())?BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE:BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT;
        if(pair)trace("Introduction "+k+" • length "+bytes.length+" • type "+type);
        if(k.equals(GPS))PowerStats.app.gpsWrites++;
        if(link.writeCharacteristic(chars.get(k),bytes,type)!=0)
            fail("Write unavailable • "+k);
    }
    EarlyFix early=new EarlyFix();
    private CancellationSignal fused;
    private boolean cacheDeferred;
    // Only while the paired camera requests location. No second ongoing subscription.
    void quickFix(LocationManager lm){
        if(lastFix!=0||GPS.equals(pending)||fused!=null)return;
        try{
            CancellationSignal call=new CancellationSignal();
            fused=call;
            LocationRequest request=new LocationRequest.Builder(0)
                .setQuality(LocationRequest.QUALITY_HIGH_ACCURACY).setDurationMillis(12000)
                .setMaxUpdates(1).build();
            lm.getCurrentLocation(LocationManager.FUSED_PROVIDER,request,call,getMainExecutor(),fix->{
                if(fused!=call)return;
                fused=null;
                if(lastFix==0&&instantCandidate(fix)){
                    if(!pending.isEmpty()){cacheDeferred=true;return;}
                    deliver(fix,true);
                }
            });
        }catch(RuntimeException unavailable){cancelQuickFix();}
    }
    void cancelQuickFix(){
        CancellationSignal old=fused;fused=null;
        if(old!=null)old.cancel();
    }
    void ready(){
        if(!gate.verified||pair||(!restore&&!accepted))return;
        ui.removeCallbacks(confirmLimit);
        if(restore){
            try{
                if(!album.prefs.edit().putString("pending7",album.vault(candidate,true)).putBoolean("structured13",true).commit())
                    throw new java.io.IOException();
                finishLink("Network matched • confirm on camera");
            }catch(Exception e){finishLink("Unable to save camera");}
            return;
        }
        if(!eligible){
            connectedAt=SystemClock.elapsedRealtime();eligible=true;checks=0;wifiAttempted=false;show("Connected • ready after shooting");
            if(connectNanos>0)trace("Connect call to ready "+(SystemClock.elapsedRealtimeNanos()-connectNanos)/1000000+" ms");
            if(detectedAt!=0)trace("Bluetooth setup "+(connectedAt-detectedAt)+" ms");
            if(auto)album.prefs.edit().putBoolean("due26",true).apply();
            if(shots){
                show("Waiting for camera Auto Transfer");
                if(requestedShot)activate(false);

            }else if(quick())ui.postDelayed(this::runQueued,200);else scheduleWifi();
        }
        if(gps&&gate.maySend()&&!located){
            LocationManager lm=getSystemService(LocationManager.class);
            if(!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)){show("Location off • sync still available");return;}
            located=true;show("Camera requested GPS • finding satellites");
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,Cadence.GPS_INTERVAL,0,this,Looper.getMainLooper());
            PowerStats.app.gps.start();
            cacheDeferred=!pending.isEmpty();
            if(!cacheDeferred)tryCached(lm);
            quickFix(lm);
        }
    }
    // This does not start another subscription or read a location before camera consent.
    void tryCached(LocationManager lm){
        if(!gps||!eligible||!located||!gate.maySend()||!pending.isEmpty())return;
        Location best=null;
        for(String provider:new String[]{LocationManager.GPS_PROVIDER,LocationManager.FUSED_PROVIDER}){
            try{
                Location candidate=lm.getLastKnownLocation(provider);
                if(!instantCandidate(candidate))continue;
                if(best==null||candidate.getElapsedRealtimeNanos()>best.getElapsedRealtimeNanos()||
                    (candidate.getElapsedRealtimeNanos()==best.getElapsedRealtimeNanos()&&candidate.getAccuracy()<best.getAccuracy()))
                    best=candidate;
            }catch(IllegalArgumentException|SecurityException|UnsupportedOperationException ignored){}
        }
        if(best!=null)deliver(best,true);
    }
    boolean instantCandidate(Location l){
        if(l==null||l.isMock()||!l.hasAccuracy()||!l.hasAltitude()||l.getElapsedRealtimeNanos()<=0)return false;
        long sample=l.getElapsedRealtimeNanos()/1000000;
        return Cadence.instant(now()-sample,l.getAccuracy(),l.hasSpeed(),l.getSpeed())&&
            l.getAltitude()>=-500&&l.getAltitude()<=12000&&Math.abs(l.getLatitude())<=90&&Math.abs(l.getLongitude())<=180;
    }
    public void onLocationChanged(Location l){
        PowerStats.app.locations++;
        deliver(l,false);
    }
    void deliver(Location l,boolean cached){
        if(!gps||!located||link==null||!eligible||!gate.maySend()||!pending.isEmpty()||l.isMock()||!l.hasAccuracy()||!l.hasAltitude())return;
        long sample=l.getElapsedRealtimeNanos()/1000000;
        if(sample<=lastFix||(cached&&(lastFix!=0||!instantCandidate(l))))return;
        byte[] payload=fix(System.currentTimeMillis()/1000,now()-sample,
            l.getLatitude(),l.getLongitude(),l.getAltitude(),l.getAccuracy());
        if(payload!=null)try{
            fixSample=sample;
            if(album.prefs.getBoolean("approx33",false)){
                long wall=System.currentTimeMillis(),elapsed=now();
                early.observe(wall-(elapsed-sample),wall-(elapsed-detectedAt),
                    l.getLatitude(),l.getLongitude(),l.getAccuracy(),java.time.ZoneId.systemDefault());
            }
            if(cached)trace("Recent fix eligible • awaiting acknowledgment");
            write(GPS,payload);
        }catch(RuntimeException e){finishLink("Location link unavailable");}
    }
    void haltGps(){
        cancelQuickFix();cacheDeferred=false;
        if(located)try{getSystemService(LocationManager.class).removeUpdates(this);}catch(Exception ignored){}
        PowerStats.app.gps.stop();located=false;lastFix=0;ui.removeCallbacks(staleFix);
    }
    void activate(boolean fromAuto){
        if(nativeWifi()&&!requestedShot||fromAuto&&!auto)return;
        if(!shots&&!card.canStartGallery()){show("Check camera transfer mode");return;}
        if(!eligible||link==null||stopping||launched||(fromAuto&&wifiAttempted))return;
        if(!pending.isEmpty()){ui.postDelayed(()->activate(fromAuto),1000);return;}
        if(Transfer.live!=null){
            trace("Check deferred • previous Wi-Fi session active");return;
        }
        if(!gate.beginWifi(!fromAuto||auto,accepted,Transfer.live!=null))return;
        requestedShot=false;
        if(!shots)album.prefs.edit().remove("quick26").putBoolean("due26",true).apply();
        ui.removeCallbacks(wifiDelay);
        lateUntil=0;lateUsed=false;noAutoRejoin=false;startIssued=ackSeen=false;
        automaticCheck=fromAuto;if(fromAuto)checks++;
        wifiAttempted=true;transferResult="";launched=true;wifiAt=now();nextAuto=wifiAt+Cadence.REST;
        trace("Link to Wi-Fi "+(wifiAt-connectedAt)+" ms • fresh GPS acknowledged "+Cadence.fresh(wifiAt,lastFix));
        trace(nativeWifi()?"Camera requested Wi-Fi":fromAuto?"Automatic Wi-Fi":"Requested from app");
        show("Starting camera Wi-Fi");trace(nativeWifi()?"Auto Transfer • purpose 01":"After shooting • purpose 03");
        try{write(AP,new byte[]{1});}catch(RuntimeException e){finishLink("Wi-Fi request unavailable");}
    }
    long lastVerifiedJoin;
    int wifiGuard=QuickJoin.NORMAL;
    boolean warmJoin,firstJoin,noAutoRejoin;
    boolean startIssued,ackSeen;
    void planJoin(){
        SharedPreferences p=album.prefs;
        boolean tune=QuickJoin.use(p.getBoolean("quickWifi38",false),shots&&accepted&&eligible&&card.nativeRequest,
            pair||restore,checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED,0)
            &&p.contains("learned38")&&!p.getBoolean("ordinary39",false);
        firstJoin=shots&&lastVerifiedJoin==0;
        warmJoin=tune&&QuickJoin.recent(now(),lastVerifiedJoin);
        wifiGuard=QuickJoin.guard(ackSeen||(tune&&queue.sequence>queue.handled));
        if(shots)trace("Join timing • "+(firstJoin?"first":warmJoin?"recent":"repeat")+" • guard "+wifiGuard+" ms");
        if(wifiGuard==0)joinWifi();
        else ui.postDelayed(joinLater,wifiGuard);
    }
    long lateUntil;
    boolean lateUsed;
    final Runnable joinLater=()->{
        if(nativeWifi()&&(!this.eligible||!this.accepted||this.queue.closed||!this.startIssued||!this.launched||this.joined||this.stopping))return;
        trace("Wi-Fi fallback • no response within "+wifiGuard+" ms");joinWifi();};
    // A single additional Android association can follow a late positive
    // response OR an explicit check tap. No second camera activation write.
    boolean rejoinNative(boolean acknowledged){
        if((acknowledged&&noAutoRejoin)||!nativeWifi()||!card.nativeRequest||lateUntil<=0||now()>lateUntil||lateUsed||
           launched||joined||stopping||!eligible||!accepted||!startIssued||pair||restore||
           Transfer.live!=null||!gate.beginWifi(true,accepted,false))return false;
        lateUsed=true;lateUntil=0;ackSeen=acknowledged;transferResult="";
        warmJoin=firstJoin=false;wifiGuard=0;
        if(queue.closed)queue=new ShotQueue();
        launched=true;wifiAt=now();
        trace((acknowledged?"Delayed Wi-Fi ready":"User check")+" • retrying Android join once");
        joinWifi();return true;
    }
    void joinWifi(){
        if(joined||stopping||(!pair&&!launched))return;
        if(Transfer.live!=null){finishLink("A transfer is already active");return;}
        joined=true;ui.removeCallbacks(joinLater);
        show(pair?"Approve Wi-Fi and confirm on camera":nativeWifi()?"Joining for Auto Transfer":"Joining camera Wi-Fi • check playback");
        try{
            Intent t=new Intent(this,Transfer.class).putExtra("link",true).putExtra("shoot27",nativeWifi()).putExtra("registration",pair)
                .putExtra("await",true).putExtra("automatic",automaticCheck).putExtra("checkNumber",checks).putExtra("play",false).putExtra("raw",album.prefs.getBoolean("raw",false));
            startForegroundService(t);
        }catch(RuntimeException e){finishLink("Android blocked Wi-Fi start • open Stillport");}
    }
    void completed(String title,boolean retryable){
        if(pair||stopping)return;
        if(!joined){
            trace("Separate Wi-Fi outcome • "+title);
            if(eligible&&!launched&&!wifiAttempted){
                if(quick())runQueued();
                else if(auto&&!ui.hasCallbacks(wifiDelay)){
                    nextAuto=Math.max(nextAuto,now()+Cadence.REST);
                    scheduleWifi();
                }
            }
            return;
        }
        trace("Wi-Fi to finish "+(now()-wifiAt)+" ms");
        nextAuto=now()+Cadence.REST;
        if(nativeWifi()&&"Camera Wi-Fi unavailable".equals(title)&&!lateUsed&&!ackSeen&&startIssued&&eligible&&!stopping)
            lateUntil=now()+300000;
        transferResult=title;
        if("Up to date".equals(title))transferResult+=" • "+album.prefs.getString("last","");

        joined=launched=false;
        gate.started=false;
        if(retryable&&automaticCheck&&checks==1&&eligible&&auto){
            nextAuto=now()+Cadence.RETRY;
            wifiAttempted=false;
            transferResult="Camera busy • one retry in 90 seconds";
            scheduleWifi();
        }
        show(transferResult);
    }
    void registration(boolean ok){
        if(!pair||!joined||stopping)return;
        if(!ok||link==null){finishLink("Registration incomplete • check transfer report");return;}
        try{
            boolean structured=album.linkIdentity().equals(identity(album.prefs.getString("id","")));
            if(!album.prefs.edit().putString("pending7",album.vault(candidate,true)).putBoolean("structured13",structured).commit())
                throw new java.io.IOException();
            finishLink("Confirm pairing on the camera, then in Stillport");
        }catch(Exception e){finishLink("Could not save this camera");}
    }
    void fail(String why){
        if(joined&&Transfer.live!=null&&!pair){
            Transfer.live.bluetoothLost();
            trace("Bluetooth ended • Wi-Fi request continues independently");
        }
        boolean healthy=eligible&&now()-connectedAt>15000;
        if(healthy)failures=0;
        else failures++;
        if(pair||restore||failures>=5){finishLink(why);return;}
        closeRadio();show(why+" • waiting to reconnect");
        reconnecting=true;boost=healthy;
        scanStart=now()+Cadence.backoff(failures);
        // Re-register while the Bluetooth callback is awake. Failure backoff stays intact.
        if(healthy)scanNow();else ui.postDelayed(scanAgain,Cadence.backoff(failures));
    }
    void closeRadio(){
        emptyRuns=0;lastVerifiedJoin=0;warmJoin=firstJoin=false;
        lastNativeSave=0;saves=withGps=estimates=0;card.disconnect();requestedShot=false;early.clear();early=new EarlyFix();
        if(shots){stopShots();queue=new ShotQueue();}
        haltGps();ui.removeCallbacksAndMessages(null);stopScan();clear();
        BluetoothGatt old=link;link=null;if(old!=null)try{old.disconnect();old.close();}catch(Exception ignored){}
        chars.clear();eligible=accepted=joined=launched=false;transferResult="";
    }
    void finishLink(String s){
        if("Stopped".equals(s))Resume.disable(getSharedPreferences("album",0));
        if(stopping)return;
        stopping=true;
        if(watching){unregisterReceiver(bluetoothState);watching=false;}
        show(s);closeRadio();
        if(album!=null)album.prefs.edit().putString("linkStatus",s).putString("linkLog",log+PowerStats.app.report()).apply();
        if(live==this)live=null;
        if(Transfer.live!=null&&Transfer.live.linked&&(pair||s.equals("Stopped")))Transfer.live.cancel();
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
    }
    protected void dump(java.io.FileDescriptor fd,java.io.PrintWriter w,String[] args){w.println(PowerStats.app.report());}
    public void onDestroy(){finishLink("Service ended • open Camera link to resume");super.onDestroy();}
}
