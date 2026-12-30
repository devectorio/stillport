package dev.stillport;
import java.util.*;
import java.nio.*;
import static dev.stillport.Legacy.*;
class LegacyTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] a){
        String id="02d58212-1d20-4503-8000-0123456789ab";
        check(identity(id).equals("4D454930-0100-1000-8001-0245006789AB"));
        check(identity(id,true).equals("4D454930-0100-1000-8001-0123456789AB"));
        check(HexFormat.of().formatHex(idBytes(id)).equals("4d4549300100100080010245006789ab"));
        for(int n=0;n<100;n++){
            String original=UUID.randomUUID().toString();
            byte[] payload=idBytes(original);
            check(payload.length==16&&payload[10]==2&&payload[12]==0);
            check(Arrays.equals(payload,wireBytes(identity(original,false))));
            check(identity(original,true).endsWith(original.substring(24).toUpperCase(Locale.ROOT)));
        }
        byte[] m={0,1,2,3,4,5};
        String pin=fingerprint(m);
        for(int i=0;i<256;i++){
            m[0]=(byte)i;
            check(allowed(false,true,true,true,200,m,pin)==(i==0));
            check(allowed(true,true,true,true,200,m,"")== (i==3));
            check(!allowed(false,true,true,true,2001,m,pin));
            check(!allowed(false,true,true,true,200,m,"other"));
            check(!allowed(true,true,true,false,200,m,pin));
        }
        Map<String,Integer> fields=new HashMap<>();
        String report="03e23a31 R, 0d6f1880 W, 18345be0 W, 18345be1 N, 37701b80 N, 48669da0 N, 4cf487c0 N, 7be5fd56 W, 7be5fe6e N, 8d08a420 W, c97cf1a5 R, cd7a71a0 W, daff1bc0 W, e1392720 R, e182ec40 W, e182ec41 N, e182ec42 N, e182ec43 N, e206a5c0 R, ead55e60 W";
        for(String[] p:profile){
            int prop=Integer.parseInt(p[3]);check(report.contains(p[1]+" "+(prop==8?"W":prop==16?"N":"R")));
            fields.put(p[0]+"/"+uuid(p),prop);
        }
        for(String k:subscriptions)check(report.contains(k+" N"));
        check(noResponse(ID,12)&&!noResponse(ID,8)&&noResponse(NAME,12)&&!noResponse(GPS,12));
        UUID u=UUID.fromString(uuid(profile[7]));
        Map<UUID,String> descriptor=new HashMap<>();
        check(notificationDescriptor(u,descriptor::get)==null);
        descriptor.put(STANDARD,"standard");check(notificationDescriptor(u,descriptor::get).equals("standard"));
        descriptor.put(u,"matching");check(notificationDescriptor(u,descriptor::get).equals("matching"));
        descriptor.remove(STANDARD);check(notificationDescriptor(u,descriptor::get).equals("matching"));
        check(matches(fields));
        for(String key:new ArrayList<>(fields.keySet())){
            int prop=fields.remove(key);check(!matches(fields));
            fields.put(key,1);check(!matches(fields));fields.put(key,prop);
        }
        fields.put(Signals.PROFILE+"/test",8);check(!matches(fields));
        check(sameSsid(new byte[]{65,66,0,0},"AB")&&!sameSsid(new byte[]{65,66},"A"));
        Legacy gate=new Legacy();
        gate.requested=true;check(!gate.maySend());gate.paired=true;check(!gate.maySend());
        gate.verified=true;check(gate.maySend());gate.requested=false;check(!gate.maySend());
        check(!gate.beginWifi(false,true,false)&&!gate.beginWifi(true,false,false)&&!gate.beginWifi(true,true,true));
        check(gate.beginWifi(true,true,false)&&!gate.beginWifi(true,true,false));
        check(fix(1700000000,11000,0,0,0,2)==null&&fix(1700000000,0,0,0,0,36)==null&&fix(1700000000,0,Double.NaN,0,0,2)==null);
        ByteBuffer b=ByteBuffer.wrap(fix(1700000000,20,-12.25,33.75,125,4)).order(ByteOrder.LITTLE_ENDIAN);
        check(b.getInt()==1384035200&&b.getInt()==-122500000&&b.getInt()==337500000&&b.getShort()==125&&b.get()==65&&b.get()==0);
        System.out.println("PASS advertisement, identity, observed prefixes + reference profile, missing capabilities, GPS consent gates, freshness and format, single Wi-Fi request");
    }
}
