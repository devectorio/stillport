#!/bin/bash
# Build a disposable emulator app. Replace only the camera and radio boundaries.
set -eu
dir=$(mktemp -d ./link.XXXXXX)
cp -R src res AndroidManifest.xml build.sh "$dir"
cp test-only/PreviewFixture.java "$dir/src/"
# Simulator upgrades use a separate test-only key. Never copy the real signing key.
if [ -f sim38.jks ]; then cp sim38.jks "$dir/debug.jks"; fi
cd "$dir"
sed -i.bak 's/package="dev.stillport"/package="dev.stillport.linksim"/;s/android:name=".Main"/android:name="dev.stillport.Main"/;s/label="Stillport"/label="Stillport Sim"/' AndroidManifest.xml
python3 - <<'PY'
p="src/Link.java"
s=open(p).read()
s=s[:s.index("    void scanNow()")]+'''    void scanNow(){
        show("Simulated camera • waiting");
        ui.postDelayed(()->{
            candidate="fixture";
            if(!pair&&!candidate.equals(known))throw new AssertionError();
            gate=new Legacy();gate.paired=!pair;
            for(String[] p:profile)chars.put(p[1],new BluetoothGattCharacteristic(UUID.fromString(uuid(p)),Integer.parseInt(p[3]),0));
            for(String[] q:notices)chars.put(q[1].substring(0,8),new BluetoothGattCharacteristic(UUID.fromString(q[1]),16,0));
            int index=0;
            for(String key:subscriptions){
                BluetoothGattCharacteristic c=chars.get(key);
                if(index%3!=2)c.addDescriptor(new BluetoothGattDescriptor(index%3==0?c.getUuid():STANDARD,16));
                index++;
            }
            step=0;advance();
        },12000);
    }
'''+s[s.index("    void stopScan()"):]
s=s.replace('if(!link.setCharacteristicNotification(c,true))','if(false)').replace('if(!g.readCharacteristic(chars.get(SSID)))fail("Network name unavailable");','events.onCharacteristicRead(null,chars.get(SSID),"StillportMock".getBytes(),0);if(!pair){events.onCharacteristicChanged(null,chars.get(CLOCK),new byte[]{1});events.onCharacteristicChanged(null,chars.get(REQUEST),new byte[]{1});}')
s=s.replace('!ok||link==null','!ok').replace('!eligible||link==null','!eligible')
s=s.replace('if(link.writeDescriptor(d,BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)!=0)fail("Cannot subscribe • "+k);','events.onDescriptorWrite(null,d,0);')
a=s.index("                BluetoothGattCharacteristic info=g.getService")
b=s.index("            else if(k.equals(AP))",a)
s=s[:a]+'''                expect("Initial information",7000);
                events.onCharacteristicRead(null,new BluetoothGattCharacteristic(INTRO,2,0),new byte[4],0);
            }
''' +s[b:]
a=s.index('        if(link.writeCharacteristic')
b=s.index('    EarlyFix early=',a)
s=s[:a]+'''        if(k.equals(GPS)){
            if(!gate.maySend()||!gps||bytes.length!=16)throw new AssertionError();
            album.prefs.edit().putBoolean("fixtureFix",true).commit();
            events.onCharacteristicChanged(null,chars.get(REQUEST),new byte[]{2});
        }
        if(k.equals(ID)&&(bytes[10]!=2||bytes[12]!=0||!Arrays.equals(bytes,idBytes(album.prefs.getString("id","")))))throw new AssertionError();
        if(k.equals(AP)&&bytes[0]!=1||k.equals(START)&&bytes[0]!=3)throw new AssertionError();
        events.onCharacteristicWrite(null,chars.get(k),0);
        if(k.equals(START))events.onCharacteristicChanged(null,chars.get(ACK),new byte[]{0});
    }
'''+s[b:]
a=s.index("            LocationManager lm=")
b=s.index("        }\n    }\n    // This does not start",a)
s=s[:a]+"""            located=true;
            fixSample=now();write(GPS,fix(1700000000,100,0,0,100,2));
"""+s[b:]
open(p,'w').write(s)
p="src/Transfer.java"
s=open(p).read()
a=s.index("    boolean join(")
b=s.index("    void awaitWifi(",a)
s=s[:a]+'''    boolean join(int timeout){
        SystemClock.sleep(1200);return !ending;
    }
''' +s[b:]
a=s.index('        Camera c=cam=')
b=s.index('        boolean playback=',a)
s=s[:a]+'''        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(128,96,android.graphics.Bitmap.Config.ARGB_8888);
        image.compress(android.graphics.Bitmap.CompressFormat.JPEG,95,bytes);image.recycle();
        Trial mock=new Trial(bytes.toByteArray());
        Camera c=cam=new Camera(ip,mock);
        if(!id.equals(Legacy.identity(album.prefs.getString("id",""))))throw new AssertionError();
''' +s[b:]
a=s.index('            c.stage="Camera IP"')
b=s.index('            importSession',a)
s=s[:a]+'''            c.tcp="simulation";
''' +s[b:]
open(p,'w').write(s)
PY
if [ "${1:-}" = "dual" ] || [ "${1:-}" = "wifi" ]; then
    python3 ../link20-fixture.py
    python3 ../dual-fixture.py
    if [ "${1:-}" = "wifi" ]; then python3 ../wifi41-fixture.py; fi
fi
unset STILLPORT_DEBUG_KEY
STILLPORT_DEBUG=1 STILLPORT_DEBUG_KEY=debug.jks bash build.sh
echo "$dir"
