package dev.stillport;
import java.util.*;
import static java.nio.charset.StandardCharsets.US_ASCII;
class NetworkTest{
 static void check(boolean x){if(!x)throw new AssertionError();}
 public static void main(String[] args){
  String n="TZ300-ABC123";
  byte[] raw=n.getBytes(US_ASCII);
  for(int len:new int[]{12,20,32,33}){
   byte[] b=Arrays.copyOf(raw,len);
   check(CameraNetwork.parse(b).matches(n));
   Arrays.fill(b,12,len,(byte)255);
   check(CameraNetwork.parse(b).matches(n));
  }
  for(int p:new int[]{0,1,12}){
   byte[] b=new byte[32];b[0]=(byte)p;System.arraycopy(raw,0,b,1,raw.length);
   check(CameraNetwork.parse(b).matches(n));
  }
  CameraNetwork network=CameraNetwork.parse(raw);
  check(!network.matches(n.toLowerCase())&&!network.matches(n+" ")&&network.candidate());
  check(!network.description.contains(n)&&!network.comparison(n).contains(n));
  check(!CameraNetwork.parse("HomeNet".getBytes()).candidate());
  check(!CameraNetwork.parse(new byte[]{0,0}).matches(""));
  check(CameraNetwork.parse(null).retry(0,1)&&!CameraNetwork.parse(null).retry(0,3));
  check(!CameraNetwork.parse(null).retry(5,1)&&!network.retry(0,1));
  check(CameraNetwork.parse(new byte[]{-12,66,65}).name.isEmpty());
  System.out.println("PASS exact names, padding, prefixes, case, mismatch, unknown, bounded retries and redaction");
 }
}
