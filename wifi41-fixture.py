"""Disposable emulator only. Exercise the actual join loop, replacing the system radio boundary."""
from pathlib import Path
assert 'package="dev.stillport.linksim"' in Path('AndroidManifest.xml').read_text()
p=Path('src/Main.java')
s=p.read_text().replace('''album.vault("StillportMock",true)''',r'''album.vault("StillportMock\nfixture123",true)''')
s=s.replace('.putBoolean("live27",true)',r'''.putBoolean("live27",true)
                .putBoolean("quickWifi38",true).putInt("channel20",2437)
                .putString("learned38",album.vault("StillportMock\n10:00:00:00:00:01\n1",true))
                .putString("handoff26","BLE drop none observed • Wi-Fi joined 29654 ms • Paused")
                .remove("ordinary39").remove("later41")
                .putBoolean("early41",getIntent().getBooleanExtra("early41",false))''')
p.write_text(s)
p=Path('src/Link.java')
s=p.read_text()
s=s.replace('if(k.equals(START)&&!album.prefs.getBoolean("joinFail35",false))events.onCharacteristicChanged(null,chars.get(ACK),new byte[]{0});','''if(k.equals(START)){
            turn++;
            trace("Fixture start "+turn);
            if(turn==3||turn==4)
                ui.postDelayed(()->events.onCharacteristicChanged(null,chars.get(ACK),new byte[]{0}),turn==3?6900:2100);
            if(turn==5)ui.postDelayed(()->events.onCharacteristicChanged(null,chars.get("e182ec43"),new byte[]{2}),1850);
        }''')
s=s.replace('    long lastVerifiedJoin;', '''    int turn;
    void cycle(){
        if(stopping||!eligible||turn>=4)return;
        if(Transfer.live!=null&&Transfer.live.receiving){ui.postDelayed(this::cycle,150);return;}
        trace("Fixture release "+turn);
        events.onCharacteristicChanged(null,chars.get("e182ec43"),new byte[]{2});
        ui.postDelayed(()->events.onCharacteristicChanged(null,chars.get("e182ec43"),new byte[]{1}),550);
    }
    long lastVerifiedJoin;''')
s=s.replace('if(!album.prefs.getBoolean("delaySim",false))','if(album.prefs.getBoolean("early41",false))')
p.write_text(s)
p=Path('src/Transfer.java')
s=p.read_text()
real=Path('../src/Transfer.java').read_text()
assoc=real[real.index('    boolean join('):real.index('    void awaitWifi(')]
assoc=assoc.replace('cm.requestNetwork(request,next,timeout);','fixture(cm,request,next,timeout);')
assoc=assoc.replace('cm.requestNetwork(cameraRequest(saved,0),next,timeout);','throw new AssertionError("Invalid test request",e);')
assoc=assoc.replace('cm.unregisterNetworkCallback(next);','android.util.Log.i("StillportLink","Fixture release silent request");')
assoc=assoc.replace('cm.unregisterNetworkCallback(old);','throw new AssertionError("Multiple radio requests");')
s=s[:s.index('    boolean join(')]+assoc+s[s.index('    void awaitWifi('):]
s=s[:s.index('    boolean wifiPresent()')]+r'''    boolean wifiPresent(){return !routeLost&&route!=null;}
    void fixture(ConnectivityManager cm,NetworkRequest r,ConnectivityManager.NetworkCallback cb,int timeout){
        if(r.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)||!r.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
            throw new AssertionError("Not a local network");
        android.net.wifi.WifiNetworkSpecifier spec=(android.net.wifi.WifiNetworkSpecifier)r.getNetworkSpecifier();
        int[] hints=spec.getPreferredChannelFrequenciesMhz();
        int stage=Link.live.turn, index=androidAttempts;
        int[] expected=stage==2&&index==2?new int[]{}:stage<3?new int[]{2437}:new int[]{2462,2437};
        boolean wantTarget=stage>1&&index==1;
        NetworkRequest check=cameraRequest(new String[]{"StillportMock","fixture123"},expected,wantTarget?"10:00:00:00:00:01":"");
        if(!r.equals(check)||!java.util.Arrays.equals(hints,expected)||timeout<=0||timeout>90000)
            throw new AssertionError("Wrong channel, deadline or address "+stage+"/"+index);
        android.util.Log.i("StillportLink","Fixture request "+stage+"/"+index+" channels "+hints.length+" budget "+timeout);
        if(stage==2&&index==1||stage==5)return;
        if(stage==4){
            ui.postDelayed(cb::onUnavailable,180);
            ui.postDelayed(()->{
                if(Link.live.turn!=4||Link.live.launched||Link.live.joined||Transfer.live!=null)
                    throw new AssertionError("Retried rejected association");
                Link.live.trace("Fixture refusal verified");
                Link.live.events.onCharacteristicChanged(null,Link.live.chars.get("e182ec43"),new byte[]{1});
            },1900);
            return;
        }
        ui.postDelayed(()->{
            Network token=cm.getActiveNetwork();
            if(token==null)throw new AssertionError("Emulator requires its virtual network");
            cb.onAvailable(token);
            observedRadio=new Radio("10:00:00:00:00:01",stage==1?2437:2462);
        },stage==3?6350:330);
    }
''' + s[s.index('    // A single exact-SSID request.'):]
# Use emulator cap or simulate a five-channel limit on builds lacking the API.
s=s[:s.index('    int channelLimit()')]+'''    int channelLimit(){return 5;}
''' +s[s.index('    String previousAP()'):]
s=s.replace('getApplicationContext().getSystemService(ConnectivityManager.class).unregisterNetworkCallback(callback);','android.util.Log.i("StillportLink","Fixture release request");')
s=s.replace('shots.directory=directory;verifiedRadio();releaseSession();','''shots.directory=directory;verifiedRadio();releaseSession();
                    if(Link.live.turn==1&&!album.prefs.getBoolean("early41",false))
                        Link.live.shotSignal("48669da0",1);
                    ui.postDelayed(Link.live::cycle,900);''')
# Deliver the first queue notification at readiness, after installing the directory.
s=s.replace('Link.live.shotSignal("48669da0",1);','shots.sequence++;')
assert 'cm.requestNetwork' not in s
p.write_text(s)
