package dev.stillport;
import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.lang.ref.WeakReference;

public class Transfer extends Service {
    static WeakReference<Main> view=new WeakReference<>(null);
    static Transfer live;
    static volatile ConnectivityManager.NetworkCallback handoff;
    volatile ConnectivityManager.NetworkCallback callback;
    Album album;
    String id,diagnostic="",badge="●   WI-FI",heading="Connecting",message="Checking camera…";
    int progress=-1;
    Camera cam;
    static final ExecutorService worker=Executors.newSingleThreadExecutor();
    Handler ui=new Handler(Looper.getMainLooper());
    PowerManager.WakeLock wake;
    volatile CountDownLatch association;
    void holdForSession(){
        if(wake.isHeld())return;
        wake.acquire(60*60*1000L);
        PowerStats.app.lock.start();
    }
    void releaseSession(){
        if(wake!=null&&wake.isHeld())wake.release();
        PowerStats.app.lock.stop();
    }
    NotificationManager nm;
    long notified;
    boolean running,one;
    volatile Network route;
    volatile boolean routeLost;
    boolean linked,registration,pairOk;
    long requested26,joined26,bleLost26;
    void bluetoothLost(){
        if(!linked||registration||!running)return;
        bleLost26=SystemClock.elapsedRealtime();
        if(joined26==0)update("●   WI-FI","Bluetooth disconnected","Still waiting for Wi-Fi. Leave your camera on.");
        record26("Bluetooth disconnected");
    }
    void record26(String outcome){
        if(!linked||registration||album==null)return;
        String value="BLE drop "+(bleLost26==0?"none observed":Math.max(0,bleLost26-requested26)+" ms")
            +" • Wi-Fi "+(joined26==0?"no join observed":"joined "+(joined26-requested26)+" ms")
            +" • "+outcome+" • elapsed "+(SystemClock.elapsedRealtime()-requested26)+" ms";
        album.prefs.edit().putString("handoff26",value).apply();
        if(Link.live!=null)Link.live.trace(value);
    }
    int checkNumber;
    boolean waitingForWifi,ownedRequest,automaticRun,retryable;
    volatile boolean ending;
    int recoveries;
    StringBuilder recoveryLog=new StringBuilder();
    void note(String line){
        if(recoveryLog.length()<2300)recoveryLog.append("\n").append(line);
    }
    HttpURLConnection open(URL url)throws IOException{
        Network current=route;
        if(current==null||routeLost)throw new NoRouteToHostException("ENETDOWN");
        return (HttpURLConnection)current.openConnection(url,java.net.Proxy.NO_PROXY);
    }
    boolean wifiPresent(){
        NetworkCapabilities caps=route==null?null:getSystemService(ConnectivityManager.class).getNetworkCapabilities(route);
        return !routeLost&&caps!=null&&caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
    }
    // A single exact-SSID request. The Android approval UI can still be required.
    static NetworkRequest cameraRequest(String[] saved,int channel){
        return cameraRequest(saved,channel,"");
    }
    static NetworkRequest cameraRequest(String[] saved,int channel,String ap){
        return cameraRequest(saved,channel==0?new int[0]:new int[]{channel},ap);
    }
    static NetworkRequest cameraRequest(String[] saved,int[] channels,String ap){
        android.net.wifi.WifiNetworkSpecifier.Builder wifi=new android.net.wifi.WifiNetworkSpecifier.Builder().setSsid(saved[0]);
        if(!saved[1].isEmpty())wifi.setWpa2Passphrase(saved[1]);
        if(QuickJoin.usable(ap))wifi.setBssid(MacAddress.fromString(ap));
        if(Build.VERSION.SDK_INT>=34&&channels.length>0)wifi.setPreferredChannelsFrequenciesMhz(channels);
        return new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).setNetworkSpecifier(wifi.build()).build();
    }
    static final class Radio {
        final String ap;
        final int channel;
        Radio(String ap,int f){this.ap=ap;channel=QuickJoin.cameraChannel(f)?f:0;}
    }
    volatile Radio observedRadio;
    boolean quickWarm,quickFirst;
    volatile boolean cameraResponded;
    long activation;
    volatile int androidAttempts,firstHints;
    volatile boolean firstTarget,unavailable;
    volatile long requestStarted,availableAt;
    // Only elapsed intervals and the strategy name are included. No network identifiers.
    void verifiedRadio(){
        Link l=Link.live;
        if(l==null||shots==null||l.queue!=shots||shots.closed||!l.eligible||ending||live!=this)return;
        long ready=availableAt>0?availableAt:joined26;
        l.lastVerifiedJoin=ready;
        if(!quickAllowed()||activation<=0||ready<activation)return;
        long total=ready-activation;
        long radioMs=ready-(requestStarted>0?requestStarted:requested26);
        String mode=quickWarm?"Recent reconnect":quickFirst?"First connection":"Reconnect";
        String line=mode+" · "+QuickJoin.seconds(total)+" to join\n"+
            (androidAttempts>1?"Joined by name after retry":firstTarget?"Used the saved camera address":"Joined by camera name")+
            (firstHints>0&&androidAttempts==1?" · channel hint":"");
        album.prefs.edit().putString("timing41",line).remove("later41").apply();
        l.trace("Wi-Fi verified • activation to join "+total+" ms • Android "+radioMs+
            " ms • requests "+androidAttempts+" • hints "+firstHints+" • directory "+(SystemClock.elapsedRealtime()-ready)+" ms after join");
    }
    int channelLimit(){
        if(Build.VERSION.SDK_INT<34)return 0;
        try{return getApplicationContext().getSystemService(android.net.wifi.WifiManager.class)
            .getMaxNumberOfChannelsPerNetworkSpecifierRequest();}
        catch(RuntimeException ignored){return 0;}
    }
    String previousAP(){
        String value=album.prefs.getString("learned38","");
        if(!value.isEmpty())try{return album.vault(value,false);}catch(Exception ignored){}
        return "";
    }
    boolean quickAllowed(){
        return QuickJoin.use(album.prefs.getBoolean("quickWifi38",false),linked&&shots!=null,
                registration,checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED,recoveries);
    }
    void rememberAP(){
        // Called only after the bound camera's HTTP access, model and native
        // transfer directory were verified. No ambient Wi-Fi scans.
        if(!quickAllowed())return;
        Radio r=observedRadio;
        String observed=r==null?"":r.ap;
        if(!QuickJoin.usable(observed)){
            if(album.prefs.getBoolean("ordinary39",false))
                album.prefs.edit().remove("learned38").remove("ordinary39").apply();
            return;
        }
        try{
            String name=album.vault(album.prefs.getString("linkWifi",""),false).split("\n",-1)[0];
            int mhz=r.channel!=0?r.channel:routeFrequency();
            String next=QuickJoin.learned(name,observed,previousAP(),mhz);
            if(next.isEmpty())return;
            String encrypted=album.vault(next,true);
            ui.post(()->{
                if(ending||live!=this||!quickAllowed()||shots.closed||Link.live==null||Link.live.queue!=shots)return;
                album.prefs.edit().putString("learned38",encrypted).remove("ordinary39").apply();
                Link.live.trace("Verified radio • channel seen "+QuickJoin.cameraChannel(mhz)+
                    " • address confirmed "+!QuickJoin.approved(name,next).isEmpty());
            });
        }catch(Exception ignored){}
    }
    int routeFrequency(){
        if(Build.VERSION.SDK_INT<34||route==null||routeLost)return 0;
        try{
            NetworkCapabilities caps=getSystemService(ConnectivityManager.class).getNetworkCapabilities(route);
            if(caps!=null&&caps.getTransportInfo() instanceof android.net.wifi.WifiInfo)
                return ((android.net.wifi.WifiInfo)caps.getTransportInfo()).getFrequency();
        }catch(RuntimeException ignored){}
        return 0;
    }
    void rememberChannel(){
        if(!linked||registration||quickAllowed())return;
        int mhz=routeFrequency();
        if(Cadence.channelHint(Build.VERSION.SDK_INT,true,false,0,mhz))
            album.prefs.edit().putInt("channel20",mhz).apply();
    }
    boolean join(int timeout)throws Exception{
        if(ending||!ownedRequest)return false;
        String[] saved=album.vault(album.prefs.getString(linked?"linkWifi":"wifi",""),false).split("\n",-1);
        if(saved.length!=2||saved[0].isEmpty())return false;
        boolean learn=quickAllowed();
        String record=learn?previousAP():"";
        int channel=album.prefs.getInt("channel20",0);
        boolean retryOrdinary=learn&&album.prefs.getBoolean("ordinary39",false);
        String peer=learn&&!retryOrdinary?QuickJoin.approved(saved[0],record):"";
        boolean legacy=Cadence.channelHint(Build.VERSION.SDK_INT,linked,registration,recoveries,channel);
        int[] bands=learn?(retryOrdinary?new int[0]:QuickJoin.channels(saved[0],record,channel,channelLimit())):
            legacy?new int[]{channel}:new int[0];
        // A consumed one-shot hint never erases the encrypted, camera-specific history.
        if(legacy)album.prefs.edit().remove("channel20").apply();
        return associate(saved,bands,timeout,peer,learn);
    }
    boolean associate(String[] saved,int[] channels,int timeout,String peer,boolean learn)throws Exception{
        observedRadio=null;
        if(ending||!ownedRequest||(shots!=null&&shots.closed))return false;
        int hints=channels.length;
        NetworkRequest request;
        try{request=cameraRequest(saved,channels,peer);}
        catch(IllegalArgumentException|UnsupportedOperationException e){
            if(hints==0&&peer.isEmpty())throw e;
            hints=0;peer="";request=cameraRequest(saved,0);
        }
        ConnectivityManager cm=getApplicationContext().getSystemService(ConnectivityManager.class);
        CountDownLatch done=new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicBoolean rejected=new java.util.concurrent.atomic.AtomicBoolean();
        final String cameraName=saved[0];
        int flags=learn?ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO:0;
        ConnectivityManager.NetworkCallback next=new ConnectivityManager.NetworkCallback(flags){
            public void onCapabilitiesChanged(Network net,NetworkCapabilities caps){
                if(!learn||callback!=this||ending||!net.equals(route)||!quickAllowed())return;
                if(caps.getTransportInfo() instanceof android.net.wifi.WifiInfo){
                    android.net.wifi.WifiInfo info=(android.net.wifi.WifiInfo)caps.getTransportInfo();
                    if(("\""+cameraName+"\"").equals(info.getSSID())&&QuickJoin.usable(info.getBSSID()))
                        observedRadio=new Radio(info.getBSSID(),info.getFrequency());
                }
            }
            public void onAvailable(Network net){
                synchronized(Transfer.this){
                    if(callback!=this||ending||rejected.get())return;
                    availableAt=SystemClock.elapsedRealtime();
                    route=net;routeLost=false;done.countDown();
                }
            }
            public void onLost(Network net){if(callback==this&&net.equals(route))ui.post(()->{if(callback==this&&net.equals(route))lost();});}
            public void onUnavailable(){
                synchronized(Transfer.this){
                    if(callback!=this||ending)return;
                    unavailable=true;rejected.set(true);done.countDown();
                }
            }
        };
        long requestAt=SystemClock.elapsedRealtime();
        synchronized(this){
            if(ending)return false;
            ConnectivityManager.NetworkCallback old=callback;
            callback=next;route=null;routeLost=true;availableAt=0;
            if(old!=null)try{cm.unregisterNetworkCallback(old);}catch(IllegalArgumentException ignored){}
            association=done;
            if(androidAttempts++==0)requestStarted=requestAt;
            PowerStats.app.requests.incrementAndGet();
            try{cm.requestNetwork(request,next,timeout);}
            catch(IllegalArgumentException|UnsupportedOperationException e){
                if(hints==0&&peer.isEmpty())throw e;
                peer="";hints=0;cm.requestNetwork(cameraRequest(saved,0),next,timeout);
            }
        }
        try{
            boolean target=!peer.isEmpty();
            if(androidAttempts==1){firstTarget=target;firstHints=hints;}
            int window=QuickJoin.window(quickWarm,target);
            boolean signaled=done.await(target?Math.min(timeout,window):timeout+1000L,TimeUnit.MILLISECONDS);
            // The TZ300's positive notification often precedes Android by just 0.1 s.
            // Don't tear down a network completing right at the fallback boundary.
            if(target&&!signaled&&!ending&&cameraResponded&&SystemClock.elapsedRealtime()-requestAt+1500<timeout)
                signaled=done.await(1500,TimeUnit.MILLISECONDS);
            boolean available=!ending&&wifiPresent();
            long elapsed=SystemClock.elapsedRealtime()-requestAt;
            String trace="Android request "+elapsed+" ms • channel hints "+hints+" • camera address "+target+" • joined "+available;
            note(trace);
            if(learn)ui.post(()->{if(Link.live!=null&&Link.live.queue==shots)Link.live.trace(trace);});
            // A delayed AP or a Bluetooth teardown does not invalidate its identity.
            // On timeout suspend targeting for one verified ordinary join. The
            // fallback learns the address too. Retain a match, demote a change.
            // Only a still-unanswered attempt gets one ordinary SSID request,
            // inside the original deadline. No retry on a returned refusal.
            if(QuickJoin.allowFallback(target,!signaled,ending||callback!=next||shots==null||shots.closed,
                    rejected.get(),available||route!=null)&&elapsed+2000<timeout){
                synchronized(this){
                    if(ending||callback!=next||rejected.get()||route!=null)return !ending&&wifiPresent();
                    callback=null;
                    cm.unregisterNetworkCallback(next);
                    if(quickAllowed())album.prefs.edit().putBoolean("ordinary39",true).apply();
                }
                return associate(saved,new int[0],timeout-(int)elapsed,"",learn&&quickAllowed());
            }
            return available||(!ending&&route!=null&&wifiPresent());
        }finally{if(association==done)association=null;}
    }
    void awaitWifi(Intent i,int n){
        generation=n;waitingForWifi=true;ownedRequest=true;
        diagnostic="Stillport 0.42 • Wi-Fi wait • pending";
        update("●   WAITING",registration?"Pairing with camera":"Waiting for camera",linked?"Approve the camera network if Android asks.":"Enable Remote Shooting & View within 90 seconds. Unlock if Android requests approval.");
        worker.execute(()->{
            try{
                boolean connected=join(90000);
                post(n,()->{
                    if(connected){
                        try{begin(i,route,"192.168.54.1",n);}
                        catch(RuntimeException e){end("Could not start","Try Connect & sync.");}
                    }else{
                        diagnostic="Wi-Fi wait ended before association"+recoveryLog;
                        end("Camera Wi-Fi unavailable","Check the saved camera network and retry while unlocked.");
                    }
                });
            }catch(Exception e){post(n,()->{diagnostic=Recovery.reason(e);end("Wi-Fi wait unavailable","Reconnect normally to save and approve the camera first.");});}
        });
    }
    boolean recover(int n,Camera c,java.util.List<Camera.Photo> queue,int index,int attempt)throws Exception{
        if(++recoveries>4){note("Session recovery limit reached");return false;}
        int delay=attempt==0?3:8;
        post(n,()->update("●   RESUMING","Connection interrupted","Waiting "+delay+" seconds before checking camera Wi-Fi. Finished files are safe."));
        Recovery.delay(c,delay*1000L);
        boolean connected=wifiPresent();
        note("Wi-Fi "+(connected?"available":"lost")+" • retry after "+delay+"s");
        if(!connected||attempt>0&&ownedRequest&&!c.existing){
            if(!ownedRequest||c.existing){note("Manual connection required");return false;}
            post(n,()->update("●   RESUMING","Rejoining camera…","Android may require approval."));
            if(!join(30000)){note("Wi-Fi rejoin unavailable");return false;}
            c.check();note("Wi-Fi reassociated");
            c.session="";c.registered=false;c.connect(id);c.info();
        }
        if(!Recovery.ready(c)){note("Session check: "+c.state+" • "+c.stateText());return false;}
        note("Camera control reachable • "+c.stateText());
        int moved=Recovery.refresh(c,queue,index);
        if(moved<0){note("Queue changed • identity missing");return false;}
        note("Refreshed by identity • "+moved+" moved");
        return true;
    }
    public IBinder onBind(Intent intent){return null;}
    Notification notification(){
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,Main.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,Transfer.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,"camera")
            .setSmallIcon(getApplicationInfo().icon).setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE).setContentTitle("Stillport • "+heading)
            .setContentText(message).setOnlyAlertOnce(true).setOngoing(true)
            .setContentIntent(open).setProgress(100,Math.max(0,progress),progress<0)
            .addAction(new Notification.Action.Builder(null,"Stop",stop).build()).build();
    }
    public int onStartCommand(Intent i,int flags,int startId){
        if(i==null||"stop".equals(i.getAction())){
            if(running)cancel();else stopSelf();return START_NOT_STICKY;
        }
        if(running)return START_NOT_STICKY;
        retryable=false;running=true;ending=false;waitingForWifi=false;recoveries=0;recoveryLog.setLength(0);live=this;callback=handoff;handoff=null;
        album=new Album(this);id=album.prefs.getString("id",UUID.randomUUID().toString());
        try{
            linked=i.getBooleanExtra("link",false);
            shots=null;receiving=false;retries27=0;
            androidAttempts=firstHints=0;activation=requestStarted=availableAt=0;
            firstTarget=quickWarm=quickFirst=cameraResponded=unavailable=false;
            observedRadio=null;
            if(i.getBooleanExtra("shoot27",false)){
                if(!linked||Link.live==null||!Link.live.shots||!Link.live.joined||Link.live.queue.closed){
                    end("Auto Transfer ended","Reconnect camera");return START_NOT_STICKY;
                }
                shots=Link.live.queue;
                activation=Link.live.wifiAt;
                quickWarm=Link.live.warmJoin;quickFirst=Link.live.firstJoin;
                cameraResponded=Link.live.ackSeen;
            }
            registration=linked&&i.getBooleanExtra("registration",false);pairOk=false;
            requested26=SystemClock.elapsedRealtime();bleLost26=joined26=0;
            record26("Starting request");
            if(linked){
                if(Link.live==null||!Link.live.joined){end("Link ended","Open Stillport to reconnect.");return START_NOT_STICKY;}
                id=album.linkIdentity();
                if(!registration&&Link.live.gps)album.early=Link.live.early;
            }
            nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("camera","Camera transfers",NotificationManager.IMPORTANCE_LOW));
            startForeground(7,notification(),android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Stillport:camera");
            // Android handles initial association. Hold the CPU only from camera session start.
            ownedRequest=callback!=null;
            if(i.getBooleanExtra("await",false))awaitWifi(i,startId);
            else begin(i,i.getParcelableExtra("net",Network.class),i.getStringExtra("ip"),startId);
        }catch(RuntimeException e){
            diagnostic=e.getClass().getSimpleName();end("Service unavailable","Open Stillport and reconnect.");
        }
        return START_NOT_STICKY;
    }
    void post(int n,Runnable r){ui.post(()->{if(running&&n==generation)r.run();});}
    int generation;
    void update(String b,String h,String d){
        badge=b;heading=h;message=d;
        Main v=view.get();if(v!=null)v.render(this);
        if(linked&&Link.live!=null&&Link.live.joined&&!h.equals(Link.live.status))Link.live.show(h);
        long now=SystemClock.elapsedRealtime();
        if(now-notified>=500){nm.notify(7,notification());notified=now;}
    }
    ShotQueue shots;
    boolean receiving;
    int retries27;
    ShotQueue.Store storeFor(Album a,Camera c){
        return new ShotQueue.Store(){
                    public boolean published(Camera.Photo p)throws Exception{return a.done(a.key(p.identity()),p);}
                    public boolean removed(Camera.Photo p)throws Exception{return a.removed(a.key(p.identity()));}
                    public boolean pending(Camera.Photo p)throws Exception{return a.prefs.contains("missing32."+a.key(p.identity()));}
                    public void publish(Camera.Photo p)throws Exception{
                        String k=a.key(p.identity());
                        // The camera can remove its queue entry on the first GET.
                        // Retain only a digest until the exact original is published.
                        if(!a.prefs.contains("missing32."+k)&&!a.prefs.edit().putBoolean("missing32."+k,true).commit())
                            throw new IOException("Cannot retain pending import");
                        int beforeGps=a.taggedWithTime,beforeEstimates=a.approximate;
                        try{a.save(k,p,c,(bytes,total)->c.check());}
                        catch(IOException problem){
                            if("smaller JPEG than listed".equals(c.issue)||"converted representation".equals(c.issue)||"different dimensions than listed".equals(c.issue)){
                                a.prefs.edit().putBoolean("missing32."+k,true)
                                    .putLong("asked34",p.size).putLong("offered34",c.received)
                                    .putInt("offeredW34",c.framing==null?0:c.framing.width)
                                    .putInt("offeredH34",c.framing==null?0:c.framing.height).commit();
                                post(generation,()->{
                                    if(Link.live!=null)Link.live.trace("Smaller JPEG • original required");
                                    update("●   AUTO TRANSFER","Checking original size","A smaller copy was discarded.");
                                });
                            }
                            throw problem;
                        }
                        c.check();
                        final ShotQueue batch=shots;
                        boolean hasGps=a.taggedWithTime>beforeGps,estimated=a.approximate>beforeEstimates;
                        ui.post(()->{
                            Link l=Link.live;
                            if(l!=null&&l.shots&&batch==l.queue){
                                l.newOriginal(hasGps,estimated);
                                if(live==Transfer.this&&receiving&&!ending)
                                    update("●   AUTO TRANSFER","Receiving originals…",
                                        l.saves+" saved on this connection. Keep your camera on.");
                            }
                        });
                        a.prefs.edit().putString("last",a.jpegSaved==1?"1 photo saved":a.jpegSaved+" photos saved")
                            .putString("newGps",a.gpsReport()).putLong("lastSave34",System.currentTimeMillis())
                            .putLong("lastTime",System.currentTimeMillis()).putLong("success18",System.currentTimeMillis()).apply();
                    }
                };
    }
    void checkBacklog(boolean manual){
        ShotQueue q=shots;
        if(!running||q==null||q.closed||q.directory==null||receiving)return;
        if(q.sequence!=q.handled){pump();return;}
        Link owner=Link.live;
        if(manual&&owner!=null)owner.card.clearRequest();
        boolean reduced=album.missingOriginals()>0;
        // Keep the camera-authorized network. A native send and the gallery
        // purpose conflicted in two observed TZ300 requests.
        boolean checkCard=manual||owner!=null&&owner.card.canObserve()&&
            !cam.shooting&&Signals.idle(cam.model,cam.mode,cam.sd);
        if(checkCard&&owner!=null)owner.card.checked=true;
        receiving=true;holdForSession();
        long token=q.sequence;
        int n=generation;Camera c=cam;Album a=album;
        update("●   AUTO TRANSFER","Checking for missing photos…","Saved originals will be skipped.");
        worker.execute(()->{
            String result;
            try{
                if(q.sequence!=token||q.closed)throw new InterruptedIOException();
                boolean recover=reduced&&a.prefs.getLong("offered34",0)>0&&a.prefs.getBoolean("recover35",true);
                result=q.backfill(c,storeFor(a,c),token,checkCard,recover);
            }
            catch(Exception e){
                result="Check incomplete • "+c.stage+" • "+Recovery.reason(e);
                if(c.downloadStatus>0)q.detail+=" • "+c.stats();
            }
            final String line=result;
            post(n,()->{
                receiving=false;releaseSession();
                diagnostic=summary(c)+"\n"+q.detail+"\n"+line;
                a.prefs.edit().putString("report",diagnostic).apply();
                if(Link.live!=null)Link.live.trace(line+" • "+q.detail);
                if(c.stage.equals("Session lost")||c.status==401||c.status==403){end("Session ended","Check camera authorization.");return;}
                if(q.sequence!=token){
                    if(owner!=null&&owner.queue==q&&checkCard)owner.card.checked=false;
                    pump();return;
                }
                if(Link.live!=null&&Link.live.queue==q)Link.live.observedQueue(line.startsWith("No queued photos"));
                if(owner!=null&&owner.queue==q&&checkCard&&!q.checkedGallery)owner.card.checked=false;
                if(q.checkedGallery&&line.startsWith("Card •"))
                    a.prefs.edit().putLong("checked34",System.currentTimeMillis())
                        .putString("summary34",line.replace("invalid","pending"))
                        .putBoolean("played35","ok".equals(c.playResult)).apply();
                if(a.missingOriginals()>0){
                    update("●   AUTO TRANSFER","Original pending",q.checkedGallery?
                        "The card check left originals pending. Keep the card.":"Press Playback on the camera to check the card.");
                    if(!q.checkedGallery)watchForPlayback(q,token,n);
                }else update("●   AUTO TRANSFER",line.startsWith("Check incomplete")?"Check paused":q.checkedGallery?"Card checked":"Ready for photos",
                    line.startsWith("No queued")?"The camera queue is empty. You can keep shooting.":
                    line.startsWith("Check incomplete")?"The check paused. Keep the camera on and retry.":line);
            });
        });
    }
    // Bounded, read-only opportunities on the existing Wi-Fi session.
    // Never keep the processor awake, wake the camera, or poll the idle link.
    void watchForPlayback(ShotQueue q,long token,int n){
        // One bounded schedule per camera event. A check starting in rec must
        // still be able to notice Playback after an explicit Wi-Fi retry.
        if(q.watched==token)return;
        q.watched=token;
        for(int delay:new int[]{2400,7600,14200})ui.postDelayed(()->post(n,()->{
            Link l=Link.live;
            if(q!=shots||q.closed||q.sequence!=token||receiving||l==null||l.queue!=q||
                (delay==14200&&!l.album.prefs.getBoolean("recover35",true))||
                !l.card.canObserve()||album.missingOriginals()==0||!wifiPresent())return;
            receiving=true;Camera c=cam;
            worker.execute(()->{
                boolean ready=false;
                try{ready=CardPass.idle(c);}catch(Exception ignored){}
                boolean idle=ready;
                post(n,()->{
                    receiving=false;
                    if(q.sequence!=token){pump();return;}
                    if(c.denied(c.state)||c.status==401||c.status==403){end("Session ended","Check camera authorization.");return;}
                    if(idle&&Link.live==l&&!q.closed&&l.queue==q){
                        l.trace("Playback detected after shot");
                        checkBacklog(false);
                    }
                });
            });
        }),delay);
    }
    void pump(){
        ShotQueue q=shots;
        if(!running||q==null||q.closed||q.directory==null||receiving||q.sequence==q.handled)return;
        receiving=true;holdForSession();
        long token=q.sequence;
        Camera c=cam;Album a=album;
        int n=generation;
        update("●   AUTO TRANSFER","Receiving originals…","You can keep shooting.");
        worker.execute(()->{
            try{
                q.receive(c,storeFor(a,c),token);
                post(n,()->{
                    receiving=false;releaseSession();retries27=0;
                    if(q.advanced>0&&Link.live!=null)Link.live.trace("Queue advanced "+q.advanced+" • saved "+a.jpegSaved);
                    if(q.more&&q.sequence==token&&!q.closed){
                        ui.post(()->post(n,this::pump));return;
                    }
                    q.handled=token;
                    if(q.sequence!=token||Link.live!=null&&Link.live.checkQueued()){
                        if(q.sequence!=token)pump();else checkBacklog(true);return;
                    }
                    String outcome=q.leftOff>0?"Previously removed • no new receipt":q.localOnly?"Original saved • queue cleared":"Delivery confirmed";
                    if(q.retried&&Link.live!=null)Link.live.trace("Original retry verified • HTTP "+c.downloadStatus+" • bytes "+c.received);
                    diagnostic=summary(c)+"\n"+q.detail+"\n"+outcome+" • "+a.jpegSaved+" new originals • "+a.gpsReport()+
                        (q.retried?"\n"+c.stats():"");
                    a.prefs.edit().putString("report",diagnostic).apply();
                    if(Link.live!=null)Link.live.trace(outcome+" • saved "+a.jpegSaved+" • GPS and time "+a.taggedWithTime);
                    if(a.missingOriginals()>0)watchForPlayback(q,token,n);
                    if(q.leftOff>0){
                        update("●   AUTO TRANSFER","Removed photos skipped","Deliberately removed copies stay off this phone. Use Memory card to restore them.");
                        return;
                    }
                    update("●   AUTO TRANSFER",a.jpegSaved==0?"Already saved":a.jpegSaved==1?"Photo saved":a.jpegSaved+" photos saved",
                        "Full size in Pictures/Lumix. Ready for more.");
                });
            }catch(Exception e){
                post(n,()->{
                    receiving=false;releaseSession();
                    diagnostic=summary(c)+"\n"+q.detail+"\nAuto Transfer • "+c.stage+" • "+Recovery.reason(e)+(c.downloadStatus>0?"\n"+c.stats():"");
                    if(Link.live!=null)Link.live.trace(q.detail+" • "+c.stage+" • HTTP "+c.status+" • "+c.issue);
                    if(c.stage.equals("Session lost")||c.status==401||c.status==403){end("Session ended","Check camera authorization.");return;}
                    if(q.sequence!=token){retries27=0;pump();return;}
                    if(e instanceof ShotQueue.OriginalMissing){
                        q.handled=token;retries27=0;
                        if(Link.live!=null&&Link.live.queue==q)Link.live.card.checked=false;
                        a.prefs.edit().putString("report",diagnostic).putString("result","Original pending").apply();
                        update("●   AUTO TRANSFER","Original pending","Smaller copies skipped. Auto Transfer stays on.");
                        watchForPlayback(q,token,n);
                        return;
                    }
                    if(!c.stage.equals("Auto Transfer confirmation")&&retries27++<2){
                        ui.postDelayed(()->post(n,this::pump),retries27*1200L);return;
                    }
                    if(c.stage.equals("Auto Transfer confirmation")){
                        end("Delivery unconfirmed","Originals saved. Check camera send status.");return;
                    }
                    q.handled=token;retries27=0;
                    a.prefs.edit().putString("report",diagnostic).putString("result","Waiting for next photo").apply();
                    update("●   AUTO TRANSFER","Waiting for next photo","Delivery unconfirmed. Originals remain on the card.");
                    if(a.missingOriginals()>0)watchForPlayback(q,token,n);
                });
            }
        });
    }
    void cameraStopped(){
        end("Camera finished sending","Waiting for the next camera request. Saved files are safe.");
    }
    void cancel(){end("Paused","Connect again to resume. Finished photos are safe.");}
    void lost(){
        if(!running)return;
        if(shots!=null){end("Auto Transfer interrupted","Keep camera on. Saved originals are safe.");return;}
        routeLost=true;
        if(cam==null||!cam.registered){end("Wi-Fi lost","Reconnect to resume.");return;}
        update("●   CONNECTION LOST","Camera disconnected","Checking whether the transfer can resume…");
        HttpURLConnection old=cam.current;
        if(old!=null)new Thread(old::disconnect).start();
    }
    void end(String t,String d){
        if(!running)return;
        if(shots!=null){
            shots.closed=true;
            if(album.missingOriginals()>0&&diagnostic.isEmpty())diagnostic=album.prefs.getString("report","");
        }
        running=false;ending=true;live=null;
        if(cam!=null){
            cam.stopped=true;
            HttpURLConnection old=cam.current;
            if(old!=null)new Thread(old::disconnect).start();
        }
        synchronized(this){if(callback!=null)try{getApplicationContext().getSystemService(ConnectivityManager.class).unregisterNetworkCallback(callback);}catch(Exception ignored){}callback=null;}
        CountDownLatch pendingJoin=association;
        if(pendingJoin!=null)pendingJoin.countDown();
        releaseSession();
        if("Up to date".equals(t)&&!registration)album.prefs.edit().putLong("success18",System.currentTimeMillis()).apply();
        if(linked&&!registration){
            record26(t);
            diagnostic+="\n"+album.prefs.getString("handoff26","");
            if(t.equals("Up to date")||t.equals("No matching photos")||t.equals("Paused")||t.equals("Camera finished sending"))
                album.prefs.edit().remove("due26").apply();
            if(joined26==0&&!t.equals("Paused")&&!t.equals("Camera finished sending"))d="Wi-Fi did not connect. Keep your camera on through the transfer.";
        }
        diagnostic+=PowerStats.app.report();
        album.prefs.edit().putString("report",diagnostic).putString("result",t).putString("message",d).apply();
        Main v=view.get();if(v!=null)v.finished(t,d,diagnostic);
        stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
        if(registration&&Link.live!=null)Link.live.registration(pairOk);
        else if(linked&&Link.live!=null){
            if(unavailable&&Link.live.queue==shots)Link.live.noAutoRejoin=true;
            Link.live.completed(t,retryable);
        }
    }
    public void onDestroy(){if(running)cancel();super.onDestroy();}
    void begin(Intent intent,Network net,String ip,int n){
        joined26=SystemClock.elapsedRealtime();record26("Checking HTTP");
        holdForSession();
        checkNumber=intent.getIntExtra("checkNumber",0);
        automaticRun=intent.getBooleanExtra("automatic",false);route=net;routeLost=false;generation=n;progress=-1;one=intent.getBooleanExtra("one",false);
        diagnostic="Stillport 0.42 • Android "+Build.VERSION.SDK_INT+"\nWi-Fi: associated\nHTTP: checking";
        Camera c=cam=new Camera(ip,this::open);
        boolean playback=!linked&&!automaticRun&&!waitingForWifi&&intent.getBooleanExtra("play",false),include=intent.getBooleanExtra("raw",false),check=intent.getBooleanExtra("check",false);
        c.existing=intent.getBooleanExtra("reuse",false);
        c.step=msg->post(n,()->{diagnostic=summary(c);update("●   CAMERA REACHED",c.registered?"Checking camera…":"Starting session…",msg);});
        if(linked&&Link.live!=null&&Link.live.joined&&!registration)
            Link.live.trace("Android Wi-Fi join "+((availableAt>0?availableAt:joined26)-Link.live.wifiAt)+" ms");
        update("●   WI-FI CONNECTED","Finding camera…","Checking the local connection.");
        worker.execute(()->{
            c.stage="Camera IP";c.tcp="unreachable";
            for(int attempt=0;attempt<3&&!c.stopped;attempt++){
                try(Socket sock=net.getSocketFactory().createSocket()){
                    sock.connect(new InetSocketAddress(c.host,80),2400);
                    c.tcp="reachable";break;
                }catch(IOException|SecurityException e){
                    c.tcp=e.getClass().getSimpleName();
                    SystemClock.sleep(600);
                }
            }
            if(c.stopped)return;
            if(!c.tcp.equals("reachable")){
                post(n,()->{diagnostic=summary(c);end("Camera not reachable","Wi-Fi joined, but the camera’s HTTP port did not open. Check the camera network and Remote Shooting & View. Retry after the QR screen appears.");});return;
            }
            importSession(n,c,playback,include,check);
        });
    }
    String summary(Camera c){
        return "Stillport 0.42 • Android "+Build.VERSION.SDK_INT+"\nWi-Fi: associated • "+(callback==null?"existing network":"Android request")
            +"\nCamera route: "+(c.host.equals("192.168.54.1")?"Lumix default":"Wi-Fi gateway")
            +"\nTCP port 80: "+c.tcp+"\nSession HTTP: "+(c.handshakeHttp>0?c.handshakeHttp:"no reply")
            +"\nSession path: "+(c.existing?"existing • no registration":"direct")+"\nAccess: "+c.access+"\nPhone name: "+c.nameResult+"\nState: "+c.state
            +"\nSession header issued: "+(!c.session.isEmpty()?"yes":"no")
            +"\nModel: "+c.model+" • Firmware: "+c.firmware+"\nItems: "+c.items+" • JPEG: "+c.jpeg+" • RAW: "+c.raw
            +c.listingReport()+"\nLast HTTP status: "+c.status+" • timed wait: "+waitingForWifi;
    }
    void importSession(int n,Camera c,boolean playback,boolean include,boolean check){
        try{
            if(registration){
                c.connect(id,true);
                post(n,()->{diagnostic=summary(c);pairOk=true;end("Camera authorized","Confirm the camera pairing message in Camera link.");});return;
            }
            c.connect(id);c.info();
            if(linked&&!c.model.matches("(?i)(DC-)?(TZ300|ZS300)")){
                post(n,()->{diagnostic=summary(c);end("Camera model unavailable","Check your camera network.");});return;
            }
            if(c.registered)rememberChannel();
            if(shots!=null){
                c.stage="Auto Transfer directory";
                String directory=ShotQueue.directory(c.capability);
                rememberAP();
                post(n,()->{
                    shots.directory=directory;verifiedRadio();releaseSession();
                    diagnostic=summary(c)+"\nAuto Transfer directory available";
                    update("●   AUTO TRANSFER","Ready for photos","Keep shooting. Wait for delivery before switching off.");
                    if(shots.sequence!=shots.handled)pump();
                    else checkBacklog(Link.live!=null&&Link.live.checkQueued());
                });
                return;
            }
            boolean passive=waitingForWifi||automaticRun||(!playback&&!c.existing&&!"play".equalsIgnoreCase(c.mode));
            if(linked&&automaticRun){
                // A camera mode is only authoritative after Wi-Fi authorization.
                post(n,()->update("●   CONNECTED","Checking Playback","Wi-Fi will be released if the camera is busy."));
                if(!Recovery.idleTwice(c,1200)){
                    boolean canRetry=Cadence.retry(automaticRun,checkNumber,c.shooting,
                        "ok".equals(c.state)&&("rec".equalsIgnoreCase(c.mode)||"play".equalsIgnoreCase(c.mode)));
                    post(n,()->{
                        retryable=canRetry;
                        diagnostic=summary(c)+"\nNo playback command • no listing"+recoveryLog;
                        end("Camera busy","Wi-Fi released. Select Playback when finished.");
                    });return;
                }
            }else if(passive||c.shooting||"on".equals(c.sd)){
                post(n,()->update("●   CONNECTED","Waiting for idle playback","Finish shooting, then select playback on the camera. Stillport will wait up to 45 seconds."));
                boolean previous=!c.shooting&&Signals.idle(c.model,c.mode,c.sd),ready=false;
                for(int poll=0;poll<15;poll++){
                    Recovery.delay(c,previous?1200:3000);
                    boolean current=Recovery.ready(c)&&Signals.idle(c.model,c.mode,c.sd);
                    if(c.denied(c.state))throw new IOException();
                    if(previous&&current){ready=true;break;}
                    previous=current;
                }
                if(!ready){
                    post(n,()->{diagnostic=summary(c)+"\nIdle playback timeout";end("Camera busy","No mode change was requested. After shooting, choose Playback & sync.");});return;
                }
            }
            c.passiveImport=linked||automaticRun||waitingForWifi;
            post(n,()->update("●   AUTHORIZED","Reading card…",playback?"Switching to playback once.":"Looking for original photos."));
            long listStart=SystemClock.elapsedRealtime();
            // Both linked paths have observed idle Playback twice. Never initialize on refresh.
            boolean initialize=playback||(linked&&!c.existing&&c.passiveImport);
            java.util.List<Camera.Photo> all=c.list(include,initialize);
            long listMs=SystemClock.elapsedRealtime()-listStart, fileMs=0;
            if(c.items>0&&c.jpeg+c.raw==0){
                post(n,()->{diagnostic=summary(c)+"\nNo recognized original resources";end("No originals found","The card listing has no supported originals. Check the file types or try playback.");});return;
            }
            String result=summary(c)+"\nListing: complete"+"\nPlayback requested: "+initialize;
            post(n,()->diagnostic=result);
            if(check||all.isEmpty()){
                post(n,()->end(check?"Camera checked":"No matching photos",c.jpeg+" JPEG  •  "+c.raw+" RAW  •  "+c.items+" card items\nNo files imported."));return;
            }
            // Process previously rejected full-size resources ahead of new work.
            // Keep the camera's index attached to each Photo for refresh and resume.
            if(!one&&album.missingOriginals()>0){
                java.util.ArrayList<Camera.Photo> priority=new java.util.ArrayList<>(),rest=new java.util.ArrayList<>();
                for(Camera.Photo photo:all){
                    c.check();
                    (album.prefs.contains("missing32."+album.key(photo.identity()))?priority:rest).add(photo);
                }
                all.clear();all.addAll(priority);all.addAll(rest);
                note("Previous originals first • "+priority.size()+" found");
            }
            int saved=0,skipped=0,failed=0;boolean interrupted=false;StringBuilder errors=new StringBuilder();
            for(int index=0;index<all.size();index++){
                c.check();Camera.Photo p=all.get(index);
                if((waitingForWifi||automaticRun)&&(c.shooting||!"play".equalsIgnoreCase(c.mode)||"on".equals(c.sd))){
                    interrupted=true;note("Camera left idle playback");break;
                }
                String k=album.key(p.identity());
                c.stage="Ledger lookup";if(album.skip(k,p)){skipped++;continue;}
                if(c.passiveImport)c.guardPlayback();
                int i=index;String first="";
                post(n,()->{progress=i*100/all.size();
                    update("●   IMPORTING","Photo "+(i+1)+" of "+all.size(),"Downloading original…");});
                long[] last={0};
                for(int attempt=0;attempt<3;attempt++){
                    try{
                        long fileStart=SystemClock.elapsedRealtime();
                        album.save(k,p,c,(bytes,total)->{
                            long now=SystemClock.elapsedRealtime();
                            if(now-last[0]<200)return;
                            last[0]=now;post(n,()->{
                                progress=Math.min(99,(int)(100*(i+(total>0?(double)bytes/total:0))/all.size()));
                                update("●   IMPORTING","Photo "+(i+1)+" of "+all.size(),String.format(Locale.US,"%.1f MB",bytes/1e6));
                            });
                        });
                        fileMs+=SystemClock.elapsedRealtime()-fileStart; saved++;break;
                    }catch(Exception e){
                        c.check();
                        if(e instanceof Camera.LeftPlayback){interrupted=true;note("Camera left idle playback");break;}
                        String failure="\n#"+(i+1)+" try "+(attempt+1)+" • "+Recovery.reason(e)+"\n"+c.stats();
                        if(Recovery.network(e,c)||routeLost){
                            note(failure);
                            int pendingNow=all.size()-skipped-saved;
                            note("Paused • "+pendingNow+" pending");
                            if(attempt<2){
                                try{
                                    if(recover(n,c,all,index,attempt))continue;
                                }catch(Exception reconnect){
                                    c.check();note("Recovery "+c.stage+" • "+Recovery.reason(reconnect));
                                    if(attempt==0&&reconnect instanceof IOException&&!c.denied(c.state)&&!c.denied(c.access)&&
                                       !c.stage.equals("Camera authorization")&&!(reconnect instanceof Camera.BrowseFailure)){
                                        try{if(recover(n,c,all,index,1)){attempt=1;continue;}}
                                        catch(Exception lastError){c.check();note("Rejoin failed • "+Recovery.reason(lastError));}
                                    }
                                }
                            }
                            interrupted=true;failed++;break;
                        }
                        if("Session lost".equals(c.stage)||c.downloadStatus==401||c.downloadStatus==403){
                            interrupted=true;failed++;errors.append(failure);break;
                        }
                        if("smaller JPEG than listed".equals(c.issue)||"converted representation".equals(c.issue)||"different dimensions than listed".equals(c.issue)){
                            album.prefs.edit().putBoolean("missing32."+k,true).commit();
                            failed++;errors.append(failure);break;
                        }
                        if(attempt>=1){failed++;errors.append(first).append(failure);break;}
                        first=failure;
                        Recovery.delay(c,2000);
                        if(c.stage.equals("Validate original")||c.stage.equals("Decode check")||c.stage.equals("Download request")){
                            c.refresh(p);
                            if(!c.refreshResult.endsWith("matched")||c.refreshResult.contains("not matched")){
                                failed++;errors.append(failure);break;
                            }
                        }
                    }
                }
                if(interrupted||one||failed>=8)break;
            }
            boolean didOne=one&&saved>0;int pending=one?failed:all.size()-saved-skipped;
            boolean paused=interrupted;
            String stats=(one?"One photo test • ":"")+saved+" imported   •   "+skipped+" skipped   •   "+pending+" pending";
            String tags=album.jpegSaved==0?"":album.gpsReport()+(album.tagUnknown>0?" • "+album.tagUnknown+" unreadable":"");
            String timing="\nListing "+listMs+" ms • successful file saves "+fileMs+" ms";
            String transfer=errors.length()>0?errors.toString():(saved>0?"\nLast file: "+c.stats():"");
            String hint=(errors.toString().contains("MediaStore")||errors.toString().contains("Verify original bytes"))?"Phone storage failed. Check available space.":"Download or validation failed.";
            post(n,()->{
                SharedPreferences.Editor report=album.prefs.edit().putString("last",stats).putLong("lastTime",System.currentTimeMillis());
                if(album.jpegSaved>0)report.putString("newGps",tags).putLong("lastSave34",System.currentTimeMillis());
                if(!one){
                    report.putLong("checked34",System.currentTimeMillis())
                        .putString("summary34",stats);
                }
                report.apply();
                diagnostic=summary(c)+"\nPlayback requested: "+initialize+"\nListing: complete\n"+stats+(tags.isEmpty()?"":"\n"+tags)+transfer+timing+recoveryLog;
                if(!didOne&&pending==0&&album.missingOriginals()>0){
                    end("Original pending","Some originals are still unavailable. Keep the card.");return;
                }
                if(paused){end("Transfer paused",pending+" pending. Reopen camera Wi-Fi and tap Connect & sync to resume.");return;}
                end(pending>0?"Transfer incomplete":didOne?"One photo saved":"Up to date",pending>0?hint+" See diagnostic report. Retry to resume.":didOne?"Check Pictures/Lumix. Tap Connect & sync for the rest.":"Finished checking the card. Originals go to Pictures/Lumix.");
            });
        }catch(Exception e){
            post(n,()->{
                diagnostic=summary(c)+(c.resource.equals("none")?"":"\n"+c.stats())+"\nFailed: "+c.stage+" • "+e.getClass().getSimpleName();
                if(e instanceof Camera.LeftPlayback)end("Camera busy","Wi-Fi released. Finished originals are safe.");
                else if(!c.answered)end("No HTTP reply","The camera port opened but no session response arrived. Keep the camera awake and approve any prompt.");
                else if(c.stage.equals("Camera authorization"))end("Session not started",c.existing?"Turn off Use an already active session to request access directly.":"Check the camera prompt. If direct access fails, copy the report. To compare, start Image App once and enable Use an already active session.");
                else if(c.stage.equals("Session lost"))end("Camera session ended","Reconnect and approve access. Completed files will be skipped.");
                else if(c.stage.equals("Card busy"))end("Card still busy","Wait for the camera to finish saving photos, then retry.");
                else if(c.stage.equals("Card index empty"))end("Card index empty","The camera reports files but its Wi-Fi directory is empty. Copy the report.");
                else if(c.stage.equals("Card listing")||c.stage.equals("Playback"))end("Card unavailable",c.browseTrace.contains("UPnP 701")?
                    (c.existing?"Active session could not read the directory. Copy the report.":(playback?"Direct playback could not read the card. Copy the report to compare sessions.":"Finish shooting and try Direct playback • 1 JPEG.")):
                    "Check the card and camera mode. See the diagnostic report.");
                else end("Transfer stopped","Check phone storage and camera Wi-Fi. Retry to resume.");
            });
        }
    }
}
