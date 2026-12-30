package dev.stillport;
import java.net.SocketException;
import java.util.UUID;
class DiagnosticsTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Signals s=new Signals();
        byte[] data={0,88,77,66,55,44};
        check(Signals.model("DC-TZ300-1234")&&Signals.model("zs300")&&!Signals.model("S5"));
        for(int i=0;i<=255;i++){
            data[0]=(byte)i;
            check(Signals.pairing(true,true,data)==(i==3));
            check(!Signals.pairing(false,true,data)&&!Signals.pairing(true,false,data));
        }
        check(!Signals.pairing(true,true,new byte[]{3}));
        for(int i:new int[]{0,6,0,3}){
            data[0]=(byte)i;
            s.observe(true,true,false,data,1000+s.seen*2000L);
        }
        s.service(UUID.fromString(Signals.SESSION));
        s.service(UUID.fromString("deadbeef-0000-1234-0000-000000000001"));
        s.characteristic(UUID.fromString("e182ec40-0000-1234-0000-000000000001"),10);
        String text=s.report();
        check(text.contains("06 @2s")&&text.contains("03 @6s")&&text.contains("e182ec40 RW"));
        check(!text.contains("deadbeef")&&!text.contains("1234")&&!text.contains("8877665544"));
        check(Signals.idle("TZ300","play","off")&&!Signals.idle("TZ300","rec","off")&&!Signals.idle("TZ300","play","on"));
        check(!Signals.idle("TZ300","unknown","off")&&!Signals.idle("S5","play","off"));
        check(Recovery.reason(new SocketException("ECONNRESET secret")).equals("SocketException • ECONNRESET"));
        System.out.println("PASS pairing gate, standby exclusion, sanitization, idle gate and transport redaction");
    }
}
