package dev.stillport;

import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.Typeface;
import java.util.*;

public final class BluetoothCheck extends Activity {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private BluetoothLeScanner scanner;
    private BluetoothGatt link;
    private BluetoothDevice selected;
    private ScanCallback callback;
    private Signals signals=new Signals();
    private long lastPair;
    private boolean running,canInspect;
    private TextView status,details;
    private Button scan,inspect,copy;
    private int density(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
    private TextView row(LinearLayout parent,String text,int size){
        TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(0xffc5dbd7);v.setLineSpacing(density(3),1);
        v.setPadding(0,density(12),0,density(10));parent.addView(v);return v;
    }
    private Button action(LinearLayout parent,String label,Runnable task){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(0xffb4f4cd);
        b.setOnClickListener(v->task.run());b.setMinHeight(density(50));b.setTextSize(16);
        android.graphics.drawable.GradientDrawable fill=new android.graphics.drawable.GradientDrawable();
        fill.setColor(0xff243536);fill.setCornerRadius(density(16));
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x44889999),fill,null));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=density(8);
        parent.addView(b,lp);return b;
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xff0c1213);
        scroll.setOnApplyWindowInsetsListener((v,w)->{
            android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            int margin=Math.max(density(22),(getResources().getDisplayMetrics().widthPixels-density(640))/2);
            v.setPadding(i.left+margin,i.top+density(14),i.right+margin,i.bottom+density(18));return w;
        });
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);scroll.addView(box);
        row(box,"STILLPORT    /    DIAGNOSTICS",12).setLetterSpacing(.12f);
        row(box,"Bluetooth check",27).setTypeface(Typeface.DEFAULT_BOLD);
        row(box,"Close Image App. Leave Bluetooth on and Remote Wakeup off on your camera. This page scans for up to 90 seconds.",15);
        scan=action(box,"Scan for Lumix",()->{if(running)stop("Stopped");else ask();});
        status=row(box,"Ready to scan",17);status.setTextColor(0xffb4f4cd);
        details=row(box,"To compare states, scan while the camera is on, switch it off and back on, then open its Bluetooth pairing screen. Keep this page visible.",14);
        inspect=action(box,"Inspect pairing services",this::confirm);inspect.setEnabled(false);
        row(box,"Optional. This needs a fresh pairing advertisement and your confirmation. Only service identifiers and supported operations are inspected. No bonding, subscriptions, characteristic reads or writes.",14);
        copy=action(box,"Copy Bluetooth report",()->{
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Stillport Bluetooth",report()));
            Toast.makeText(this,"Report copied",Toast.LENGTH_SHORT).show();
        });
        copy.setEnabled(false);
        row(box,"The report excludes names, addresses, serial numbers, raw packets, signal strength, photos and passwords. It stays here until you copy it or leave.",13);
        action(box,"Back to Stillport",this::finish);
        setContentView(scroll);
    }
    private String report(){return signals.report()+"\nAndroid "+Build.VERSION.SDK_INT+" • "+status.getText();}
    private void ask(){
        String perm=android.Manifest.permission.BLUETOOTH_SCAN;
        if(checkSelfPermission(perm)!=0){requestPermissions(new String[]{perm},1);return;}
        begin();
    }
    public void onRequestPermissionsResult(int code,String[] perms,int[] grants){
        super.onRequestPermissionsResult(code,perms,grants);
        if(grants.length==0||grants[0]!=0){stop("Nearby devices permission denied");return;}
        if(code==1)begin();else if(code==2)connect();
    }
    private void begin(){
        if(Transfer.live!=null){stop("Wait for the current transfer to finish");return;}
        signals=new Signals();selected=null;lastPair=0;canInspect=false;
        copy.setEnabled(false);details.setText("Waiting for a TZ300 / ZS300 name or recognized Lumix service…");
        try{
            BluetoothManager manager=getSystemService(BluetoothManager.class);
            BluetoothAdapter a=manager==null?null:manager.getAdapter();
            scanner=a==null?null:a.getBluetoothLeScanner();
            if(scanner==null){stop("Bluetooth unavailable. Check your phone settings.");return;}
            running=true;scan.setText("Stop scan");status.setText("Listening for up to 90 seconds…");
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            callback=new ScanCallback(){
                public void onScanResult(int type,ScanResult r){if(this==callback)received(r);}
                public void onScanFailed(int err){if(this==callback)stop("Scan failed • Android "+err);}
            };
            scanner.startScan(null,new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_BALANCED).build(),callback);
            ui.postDelayed(()->stop(signals.seen==0?"No matching advertisement":"Scan complete"),90000);
        }catch(RuntimeException e){stop("Scan unavailable • "+e.getClass().getSimpleName());}
    }
    private void received(ScanResult result){
        ScanRecord r=result.getScanRecord();if(r==null||!running)return;
        boolean name=Signals.model(r.getDeviceName());
        List<ParcelUuid> ids=r.getServiceUuids();
        boolean classic=ids!=null&&ids.contains(ParcelUuid.fromString(Signals.SESSION));
        boolean newer=ids!=null&&ids.contains(ParcelUuid.fromString(Signals.PROFILE));
        byte[] m=r.getManufacturerSpecificData(Signals.COMPANY);
        if(!Signals.candidate(name,classic,newer,m))return;
        if(selected!=null&&!selected.equals(result.getDevice())){
            stop("Multiple addresses seen. Isolate the camera and retry.");return;
        }
        selected=result.getDevice();
        long now=SystemClock.elapsedRealtime();
        signals.observe(name,classic,newer,m,now);
        canInspect=Signals.pairing(name,classic,m)&&result.isConnectable();
        if(canInspect)lastPair=result.getTimestampNanos()/1000000L;
        inspect.setEnabled(fresh());copy.setEnabled(true);
        status.setText(canInspect?"Pairing signal seen • confirm on camera":"Lumix candidate • scanning");
        details.setText(signals.report());
    }
    private boolean fresh(){
        long age=SystemClock.elapsedRealtime()-lastPair;
        return running&&callback!=null&&selected!=null&&canInspect&&age>=0&&age<=2000;
    }
    private void confirm(){
        if(!fresh()){status.setText("Wait for a fresh pairing signal");inspect.setEnabled(false);return;}
        new AlertDialog.Builder(this).setTitle("Is this your powered-on camera?")
            .setMessage("Continue only with your TZ300 or ZS300 on its pairing screen, Remote Wakeup off and no other Lumix nearby. Keep the camera on. This opens one short Bluetooth connection for service discovery. Cancel any unexpected pairing prompt.")
            .setNegativeButton("Cancel",null).setPositiveButton("Inspect once",(d,w)->{
                String p=android.Manifest.permission.BLUETOOTH_CONNECT;
                if(checkSelfPermission(p)!=0)requestPermissions(new String[]{p},2);else connect();
            }).show();
    }
    private void connect(){
        if(!fresh()||isFinishing()||isDestroyed()){stop("No fresh pairing signal. Scan again.");return;}
        BluetoothDevice target=selected;stopScan();ui.removeCallbacksAndMessages(null);
        inspect.setEnabled(false);scan.setText("Disconnect");status.setText("Discovering services…");
        try{
            link=target.connectGatt(this,false,new BluetoothGattCallback(){
                public void onConnectionStateChange(BluetoothGatt g,int code,int state){
                    ui.post(()->{
                        if(g!=link||!running)return;
                        if(code!=0||state==BluetoothProfile.STATE_DISCONNECTED){stop("Connection closed • Android "+code);return;}
                        if(state==BluetoothProfile.STATE_CONNECTED)try{
                            if(!g.discoverServices())stop("Discovery unavailable");
                        }catch(RuntimeException e){stop("Discovery permission unavailable");}
                    });
                }
                public void onServicesDiscovered(BluetoothGatt g,int code){
                    ui.post(()->{
                        if(g!=link||!running)return;
                        if(code!=0){stop("Discovery failed • Android "+code);return;}
                        try{
                            for(BluetoothGattService s:g.getServices()){
                                signals.service(s.getUuid());
                                for(BluetoothGattCharacteristic c:s.getCharacteristics())signals.characteristic(c.getUuid(),c.getProperties());
                            }
                            signals.result="discovery complete";stop("Discovery complete • disconnected");
                        }catch(RuntimeException e){stop("Unable to inspect services");}
                    });
                }
            },BluetoothDevice.TRANSPORT_LE);
            if(link==null){stop("Unable to connect");return;}
            ui.postDelayed(()->stop("Discovery timed out"),12000);
        }catch(RuntimeException e){stop("Connection unavailable");}
    }
    private void stopScan(){
        ScanCallback old=callback;callback=null;
        if(scanner!=null&&old!=null)try{scanner.stopScan(old);}catch(RuntimeException ignored){}
        scanner=null;
    }
    private void stop(String reason){
        running=false;ui.removeCallbacksAndMessages(null);stopScan();selected=null;canInspect=false;
        BluetoothGatt old=link;link=null;
        if(old!=null){
            try{old.disconnect();}catch(RuntimeException ignored){}
            try{old.close();}catch(RuntimeException ignored){}
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        inspect.setEnabled(false);scan.setText("Scan for Lumix");copy.setEnabled(true);
        status.setText(reason);details.setText(signals.report());
    }
    public void onStop(){if(running)stop("Stopped when page left");super.onStop();}
}
