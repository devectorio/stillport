"""Disposable Android simulator only. No user data, radio, or real position."""
from pathlib import Path
assert 'package="dev.stillport.linksim"' in Path("AndroidManifest.xml").read_text()
p=Path('src/Main.java')
s=p.read_text().replace('.putBoolean("structured13",true)', '''.putBoolean("structured13",true).putBoolean("live27",true)
                .putBoolean("gps18",true).putBoolean("approx33",getIntent().getBooleanExtra("approx",false))
                .putBoolean("interruptSim",getIntent().getBooleanExtra("interrupt",false))
                .putBoolean("smallSim",getIntent().getBooleanExtra("smaller",false))
                .putBoolean("playSim",getIntent().getBooleanExtra("playback",false))
                .putBoolean("delaySim",getIntent().getBooleanExtra("delay",false))
                .putBoolean("brokenSim",getIntent().getBooleanExtra("broken",false))
                .putBoolean("repeatSim",getIntent().getBooleanExtra("repeat",false))
                .putBoolean("preview39",getIntent().getBooleanExtra("preview39",false))
                .putBoolean("audit38",getIntent().getBooleanExtra("audit38",false))
                .putBoolean("rolling42",getIntent().getBooleanExtra("rolling42",false))
                .putBoolean("fourSim",getIntent().getBooleanExtra("four",false))
                .putBoolean("menuSim37",getIntent().getBooleanExtra("menu37",false))
                .putBoolean("newOffer37",getIntent().getBooleanExtra("change37",false))
                .putBoolean("noRaw37",getIntent().getBooleanExtra("noRaw37",false))
                .putBoolean("manualSim",getIntent().getBooleanExtra("manual",false))
                .putBoolean("recSim",getIntent().getBooleanExtra("recording",false))''')
p.write_text(s)
p=Path('src/Link.java')
s=p.read_text().replace('stopping||link==null||launched','stopping||launched').replace('!gps||!located||link==null||!eligible','!gps||!located||!eligible')
s=s.replace('k.equals(START)&&bytes[0]!=3','k.equals(START)&&bytes[0]!=1')
s=s.replace('            located=true;', '''            located=true;
            if(album.prefs.getBoolean("interruptSim",false))
                ui.postDelayed(()->events.onCharacteristicChanged(null,chars.get("48669da0"),new byte[]{1}),8100);
            detectedAt=now()-30000;
            if(album.prefs.getBoolean("repeatSim",false))
                ui.postDelayed(()->events.onCharacteristicChanged(null,chars.get("48669da0"),new byte[]{1}),7500);
            if(!album.prefs.getBoolean("manualSim",false)){
                ui.postDelayed(()->events.onCharacteristicChanged(null,chars.get("e182ec43"),new byte[]{1}),350);
                if(!album.prefs.getBoolean("delaySim",false))
                    ui.postDelayed(()->events.onCharacteristicChanged(null,chars.get("48669da0"),new byte[]{1}),600);
            }
            Location example=new Location("fixture");
            example.setAccuracy(7);example.setAltitude(10);
            example.setLatitude(-12.34567);example.setLongitude(45.67891);
            example.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
            deliver(example,false);''').replace('fixSample=now();write(GPS,fix(1700000000,100,0,0,100,2));','')
p.write_text(s)
p=Path('src/Transfer.java')
s=p.read_text().replace('Trial mock=new Trial(bytes.toByteArray());','''Trial mock;
        try{
            File file=new File(getCacheDir(),"fixture.jpg");
            java.nio.file.Files.write(file.toPath(),bytes.toByteArray());
            android.media.ExifInterface ex=new android.media.ExifInterface(file);
            ex.setAttribute("DateTimeOriginal",album.prefs.getBoolean("audit38",false)?"2026:01:01 10:00:00":java.time.LocalDateTime.now().minusSeconds(30).format(java.time.format.DateTimeFormatter.ofPattern("uuuu:MM:dd HH:mm:ss",Locale.ROOT)));
            ex.saveAttributes();
            byte[] lumix=java.util.Arrays.copyOf(java.nio.file.Files.readAllBytes(file.toPath()),5735936);
            if(album.prefs.getBoolean("preview39",false)){
                android.graphics.Bitmap thumb=android.graphics.Bitmap.createBitmap(1440,1080,android.graphics.Bitmap.Config.ARGB_8888);
                bytes.reset();thumb.compress(android.graphics.Bitmap.CompressFormat.JPEG,92,bytes);thumb.recycle();
                lumix=PreviewFixture.withPacket(PreviewFixture.padded(java.nio.file.Files.readAllBytes(file.toPath()),bytes.toByteArray(),5735936-1024),java.nio.ByteOrder.LITTLE_ENDIAN,PreviewFixture.cameraPacket());
            }
            mock=new Trial(lumix);mock.declared="6000x4000";
        }catch(Exception failed){throw new AssertionError(failed);}
        if(shots!=null){
            mock.shootingFixture=!album.prefs.getBoolean("playSim",false);
            mock.rangeResponse=album.prefs.getBoolean("smallSim",false)?"ignore":album.prefs.getBoolean("brokenSim",false)?"part":"full";
            mock.drainOnRead=album.prefs.getBoolean("repeatSim",false);
            if(album.prefs.getBoolean("fourSim",false)){
                mock.fourFiles=true;mock.queueCount="4";
                try{
                    for(int nFile=1;nFile<=4;nFile++){
                        String k=album.key("DO100000"+nFile+".JPG|2026-01-01T10:00:00|5735936");
                        if(!album.prefs.contains(k))album.prefs.edit().putBoolean("missing32."+k,true).commit();
                    }
                }catch(Exception e){throw new AssertionError(e);}
            }
            android.graphics.Bitmap tiny=android.graphics.Bitmap.createBitmap(3456,2592,android.graphics.Bitmap.Config.ARGB_8888);
            bytes.reset();tiny.compress(android.graphics.Bitmap.CompressFormat.JPEG,95,bytes);tiny.recycle();
            mock.smaller=java.util.Arrays.copyOf(bytes.toByteArray(),2774530);
            mock.smallLeft=album.prefs.getBoolean("smallSim",false)?100:2;mock.chunked=true;
            if(!album.prefs.getBoolean("preview39",false)&&!album.prefs.getBoolean("recSim",false))ui.postDelayed(()->mock.shootingFixture=false,1900);
        }else throw new AssertionError("Auto Transfer only");''')
s=s.replace('||!wifiPresent())return;',')return;').replace('createBitmap(128,96','createBitmap(6000,4000')
p.write_text(s)

# Additional recovery boundaries for the disposable emulator package only.
p=Path('src/Main.java')
s=p.read_text().replace('.putBoolean("live27",true)', '.putBoolean("live27",true).putBoolean("fullSim35",getIntent().getBooleanExtra("full35",false)).putBoolean("unknownSim36",getIntent().getBooleanExtra("unknown36",false)).putBoolean("shortSim36",getIntent().getBooleanExtra("short36",false))')
s=s.replace('        scroll=new ScrollView(this);','''        if(getIntent().getBooleanExtra("card35",false))worker.execute(()->{
            try{CardFixture.generate(this);}catch(Exception bad){throw new AssertionError(bad);}
        });
        scroll=new ScrollView(this);''')
p.write_text(s)
p=Path('src/Transfer.java')
s=p.read_text().replace('mock.chunked=true;', '''mock.chunked=true;
            if(album.prefs.getBoolean("audit38",false))mock.smallLeft=0;
            if(album.prefs.getBoolean("rolling42",false)){
                mock.rolling=7;mock.fourFiles=false;mock.queueCount="1";mock.smallLeft=0;
            }
            if(album.prefs.getBoolean("menuSim37",false)){
                mock.menuFixture=true;mock.unknownPlayback=true;mock.smallLeft=100;mock.fileHint=""+mock.smaller.length;
                mock.noRaw=album.prefs.getBoolean("noRaw37",false);
                mock.newOffer=album.prefs.getBoolean("newOffer37",false);
            }
            if(album.prefs.getBoolean("fullSim35",false)){
                mock.originalInPlayback=true;mock.rangeResponse="refuse";mock.smallLeft=100;
                mock.unknownPlayback=album.prefs.getBoolean("unknownSim36",false);
            }
            if(album.prefs.getBoolean("shortSim36",false)){
                mock.unknownPlayback=true;mock.fileHint=""+mock.smaller.length;mock.smallLeft=100;
            }''')
p.write_text(s)
Path("src/CardFixture.java").write_text('''package dev.stillport;
import android.content.*;
import android.provider.MediaStore;
import android.media.ExifInterface;
import android.net.Uri;
import java.io.*;
import java.util.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
final class CardFixture {
    static void generate(Main main)throws Exception{
        Album a=main.album;
        a.prefs.edit().putBoolean("live27",true).putString("paired7",a.vault("fixture",true)).commit();
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(6000,4000,android.graphics.Bitmap.Config.ARGB_8888);
        image.compress(android.graphics.Bitmap.CompressFormat.JPEG,94,out);image.recycle();
        File tmp=new File(main.getCacheDir(),"sample.jpg");
        int n=0;
        for(int delay:new int[]{-35,-30,0,100}){
            ++n;
            java.nio.file.Files.write(tmp.toPath(),out.toByteArray());
            ExifInterface ex=new ExifInterface(tmp);
            LocalDateTime shot=LocalDateTime.of(2026,1,1,10,1,0).plusSeconds(delay);
            ex.setAttribute("DateTimeOriginal",shot.format(DateTimeFormatter.ofPattern("uuuu:MM:dd HH:mm:ss",Locale.ROOT)));
            ex.setAttribute("Make","Panasonic");ex.setAttribute("Model","DC-TZ300");
            if(delay==0){
                ex.setAttribute("GPSLatitude","12/1,20/1,10/1");ex.setAttribute("GPSLatitudeRef","N");
                ex.setAttribute("GPSLongitude","23/1,40/1,15/1");ex.setAttribute("GPSLongitudeRef","W");
            }
            ex.saveAttributes();
            byte[] original=Arrays.copyOf(java.nio.file.Files.readAllBytes(tmp.toPath()),5735936);
            original[original.length-1]=(byte)n;
            String id="100080"+n;
            String k=a.key("DO"+id+".JPG|"+shot.format(DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss",Locale.ROOT))+"|"+original.length);
            a.prefs.edit().putBoolean("missing32."+k,true).commit();
            ContentValues v=new ContentValues();
            v.put("_display_name","P"+id+".JPG");v.put("mime_type","image/jpeg");
            v.put("relative_path","Download/Stillport Test/");v.put("is_pending",1);
            Uri card=a.db.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
            try(OutputStream f=a.db.openOutputStream(card)){f.write(original);}
            v.clear();v.put("is_pending",0);a.db.update(card,v,null,null);
        }
        tmp.delete();
        android.util.Log.i("StillportLink","Test files ready");
    }
}
''')
p=Path('src/Main.java')
p.write_text(p.read_text().replace('.putBoolean("live27",true)', '.putBoolean("live27",true).putBoolean("joinFail35",getIntent().getBooleanExtra("rejoin35",false))'))
p=Path('src/Link.java')
p.write_text(p.read_text().replace('if(k.equals(START))events.onCharacteristicChanged', 'if(k.equals(START)&&!album.prefs.getBoolean("joinFail35",false))events.onCharacteristicChanged'))
p=Path('src/Transfer.java')
p.write_text(p.read_text().replace('SystemClock.sleep(1200);return !ending;', '''SystemClock.sleep(1200);
        if(album.prefs.getBoolean("joinFail35",false)){
            album.prefs.edit().putBoolean("joinFail35",false).commit();
            return false;
        }
        return !ending;'''))

# Give fixture JPEGs the same 3+4 digit numbering as Lumix DCF sequences.
p=Path("src/Trial.java")
p.write_text(p.read_text().replace("DO10000","DO100000"))

# HDR highlight test with synthetic shadow-to-sunlight ramp on the disposable app.
p=Path("src/Transfer.java")
s=p.read_text().replace("image.compress(android.graphics.Bitmap.CompressFormat.JPEG,95,bytes);image.recycle();","""
        if(album.prefs.getBoolean("preview39",false)){
            android.graphics.Canvas canvas=new android.graphics.Canvas(image);
            android.graphics.Paint paint=new android.graphics.Paint();
            paint.setShader(new android.graphics.LinearGradient(0,0,6000f,0,0xff0a1d28,0xfffffaf0,android.graphics.Shader.TileMode.CLAMP));
            canvas.drawRect(0,0,6000,4000,paint);
            paint.setShader(null);paint.setColor(0xffffffff);canvas.drawCircle(4600,1400,490,paint);
            if(album.prefs.getBoolean("rolling42",false)){
                // A generated landscape, entirely on the emulator. No photo assets.
                paint.setShader(new android.graphics.LinearGradient(0,0,0,2550,new int[]{0xff173b54,0xff6f9eb2,0xffffc393,0xffffe8b4},null,android.graphics.Shader.TileMode.CLAMP));
                canvas.drawRect(0,0,6000,2470,paint);
                paint.setShader(null);paint.setColor(0xfffffce5);canvas.drawCircle(3860,1380,460,paint);
                paint.setColor(0xff205468);canvas.drawRect(0,2460,6000,4000,paint);
                paint.setColor(0xffc7bd91);
                for(int i=0;i<33;i++){
                    int x=3860+(int)(Math.sin(i*4.1)*290),w=80+(i*213)%530;
                    canvas.drawRoundRect(x-w,2470+i*46,x+w,2489+i*46,8,8,paint);
                }
                for(int j=0;j<3;j++){
                    paint.setColor(new int[]{0xff637d8f,0xff32566a,0xff123444}[j]);
                    android.graphics.Path ridge=new android.graphics.Path();
                    ridge.moveTo(j==1?6000:0,2465);
                    for(int x=0;x<=4900-j*1200;x+=100){
                        float y=1000+j*420+x*.36f+(float)Math.sin(x*.004+j*2)*120;
                        ridge.lineTo(j==1?6000-x:x,y);
                    }
                    ridge.lineTo(j==1?1800:5300-j*1200,2465);ridge.close();canvas.drawPath(ridge,paint);
                }
            }
        }
        image.compress(android.graphics.Bitmap.CompressFormat.JPEG,95,bytes);image.recycle();""")
p.write_text(s)
p=Path("src/PhoneHdr.java")
p.write_text(p.read_text().replace("catch(IOException|RuntimeException failed){}","catch(IOException|RuntimeException failed){android.util.Log.e(\"SimHDR\",\"Synthetic export failed\",failed);}"))
