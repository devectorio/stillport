# Only run in link-test.sh's disposable simulator. Synthetic credentials and camera data only.
from pathlib import Path
assert 'package="dev.stillport.linksim"' in Path('AndroidManifest.xml').read_text()
p=Path('src/Main.java')
s=p.read_text().replace('        scroll=new ScrollView(this);','''        if(getIntent().getBooleanExtra("fixture20",false))try{
            NetworkRequest test=Transfer.cameraRequest(new String[]{"StillportMock","fixture123"},2412);
            if(test.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)||!test.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))throw new AssertionError();
            NetworkRequest directed=Transfer.cameraRequest(new String[]{"StillportMock","fixture123"},2412,"10:00:00:00:00:01");
            if(directed.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)||!directed.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||directed.equals(test))throw new AssertionError();
            album.prefs.edit().putString("paired7",album.vault("fixture",true))
                .putString("linkWifi",album.vault("StillportMock",true)).putBoolean("structured13",true)
                .putBoolean("noFix",getIntent().getBooleanExtra("noFix",false)).commit();
            getWindow().getDecorView().postDelayed(()->startForegroundService(new Intent(this,Link.class)
                .putExtra("gps",true).putExtra("auto",true)),500);
        }catch(Exception e){throw new AssertionError(e);}
        scroll=new ScrollView(this);''',1)
p.write_text(s)
p=Path("src/Link.java")
p.write_text(p.read_text().replace("},12000);","},1100);").replace("fixSample=now();write(GPS,fix(", 'if(album.prefs.getBoolean("noFix",false))return;fixSample=now();write(GPS,fix('))
p.write_text(p.read_text().replace('events.onCharacteristicChanged(null,chars.get(REQUEST),new byte[]{2});','/* Keep requesting until GPS freshness expires. */'))
