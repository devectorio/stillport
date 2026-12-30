package dev.stillport;
import java.nio.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

final class Legacy {
    static final String ID="8d08a420",NAME="cd7a71a0",AP="0d6f1880",START="e182ec40",ACK="e182ec41",
        GPS="daff1bc0",REQUEST="37701b80",SSID="e206a5c0",CLOCK="4cf487c0";
    static final String SESSION=Signals.SESSION, LOCATION="1d74afe0-3214-11e6-8ab4-0002a5d5c51b",
        TIME="34738720-3214-11e6-b66b-0002a5d5c51b",WIFI="5ae57260-3214-11e6-979e-0002a5d5c51b";
    static final String[][] profile={
        {SESSION,ID,"3213-11e6-8aca","8"},{SESSION,NAME,"3213-11e6-8f56","8"},
        {SESSION,SSID,"3214-11e6-afe4","2"},{SESSION,START,"3213-11e6-ab07","8"},
        {SESSION,ACK,"3213-11e6-ab07","16"},{WIFI,AP,"3217-11e6-a4cb","8"},
        {LOCATION,GPS,"3216-11e6-91c8","8"},{LOCATION,REQUEST,"32a7-11e6-bb83","16"},
        {TIME,CLOCK,"32a7-11e6-a50d","16"}};
    static final String[][] notices={
        {WIFI,"18345be1-3217-11e6-b56c-0002a5d5c51b"},
        {"6b005f20-3214-11e6-a5ac-0002a5d5c51b","48669da0-3217-11e6-b08d-0002a5d5c51b"},
        {SESSION,"e182ec43-3213-11e6-ab07-0002a5d5c51b"},
        {SESSION,"e182ec42-3213-11e6-ab07-0002a5d5c51b"},
        {"7be5faae-475b-11e7-a919-92ebcb67fe33","7be5fe6e-475b-11e7-a919-92ebcb67fe33"}};
    static final String[] subscriptions={CLOCK,REQUEST,"18345be1","48669da0","e182ec43",ACK,"e182ec42","7be5fe6e"};
    static final UUID STANDARD=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    static final UUID INTRO=UUID.fromString("03e23a31-a54c-40fa-a668-de9acdc910bb");
    static <T> T notificationDescriptor(UUID characteristic,java.util.function.Function<UUID,T> lookup){
        T own=lookup.apply(characteristic);
        return own!=null?own:lookup.apply(STANDARD);
    }
    static boolean noResponse(String key,int properties){
        return (key.equals(ID)||key.equals(NAME))&&(properties&4)!=0;
    }
    static String uuid(String[] p){return p[1]+"-"+p[2]+"-0002a5d5c51b";}
    static boolean matches(Map<String,Integer> actual){
        for(String[] p:profile)if((actual.getOrDefault(p[0]+"/"+uuid(p),0)&Integer.parseInt(p[3]))==0)return false;
        for(String k:actual.keySet())if(k.startsWith(Signals.PROFILE+"/")||k.contains("/bb5d2a8c-"))return false;
        return true;
    }
    static String identity(String original){
        return identity(original,false);
    }
    static String identity(String original,boolean existingLegacyPair){
        String suffix=UUID.fromString(original).toString().substring(24).toUpperCase(Locale.ROOT);
        // Use only our installation UUID for the four variable bytes.
        if(!existingLegacyPair)suffix="02"+suffix.substring(4,6)+"00"+suffix.substring(6);
        return "4D454930-0100-1000-8001-"+suffix;
    }
    static byte[] idBytes(String id){
        return wireBytes(identity(id));
    }
    static byte[] wireBytes(String linkedId){
        UUID u=UUID.fromString(linkedId);
        return ByteBuffer.allocate(16).putLong(u.getMostSignificantBits()).putLong(u.getLeastSignificantBits()).array();
    }
    static String fingerprint(byte[] m){
        if(m==null||m.length!=6)return "";
        int bits=0;for(int i=1;i<6;i++)bits|=m[i];
        return bits==0?"":Base64.getEncoder().encodeToString(Arrays.copyOfRange(m,1,6));
    }
    static byte[] filterData(boolean pairing,boolean restoring,String known){
        if(pairing||restoring)return new byte[]{(byte)(pairing?3:0)};
        byte[] suffix=Base64.getDecoder().decode(known);
        if(suffix.length!=5)throw new IllegalArgumentException();
        byte[] exact=new byte[6];System.arraycopy(suffix,0,exact,1,5);return exact;
    }
    static boolean allowed(boolean pairing,boolean model,boolean service,boolean connectable,long age,byte[] m,String known){
        return model&&service&&connectable&&age>=0&&age<=2000&&Signals.code(m)==(pairing?3:0)
            &&!fingerprint(m).isEmpty()&&(pairing||fingerprint(m).equals(known));
    }
    static boolean sameSsid(byte[] bytes,String expected){
        int n=bytes.length;while(n>0&&bytes[n-1]==0)n--;
        return n>0&&n<=32&&Arrays.equals(Arrays.copyOf(bytes,n),expected.getBytes(StandardCharsets.UTF_8));
    }
    static byte[] fix(long now,long age,double lat,double lon,double alt,float accuracy){
        long t=now-315964800L;
        if(age<0||age>10000||t<0||t>0xffffffffL||!(accuracy>0&&accuracy<=35)||
            !(Math.abs(lat)<=90&&Math.abs(lon)<=180&&alt>=-500&&alt<=12000))return null;
        return ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN).putInt((int)t)
            .putInt((int)Math.round(lat*1e7)).putInt((int)Math.round(lon*1e7)).putShort((short)Math.round(alt))
            .put((byte)65).put((byte)0).array();
    }
    boolean paired,verified,requested,started;
    boolean maySend(){return paired&&verified&&requested;}
    boolean beginWifi(boolean optIn,boolean accepted,boolean busy){
        if(!paired||!verified||!optIn||!accepted||busy||started)return false;
        started=true;return true;
    }
}
