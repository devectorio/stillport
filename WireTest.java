package dev.stillport;

import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;

/** Optional loopback-only test. Real HTTP framing and client, synthetic JPEGs.
 * Run separately from the offline unit suite on a Mac or Linux host. */
final class WireTest {
    static void check(boolean v){if(!v)throw new AssertionError();}
    static byte[] image(int w,int h,int length)throws Exception{
        BufferedImage field=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        ImageIO.write(field,"jpg",out);
        check(out.size()<length);field.flush();
        byte[] bytes=Arrays.copyOf(out.toByteArray(),length);
        bytes[length-1]=79;
        return bytes;
    }
    static void reply(Socket socket,boolean range,byte[] payload)throws Exception{
        BufferedReader client=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.US_ASCII));
        check("GET /DO000001.JPG?a=1&b=2 HTTP/1.1".equals(client.readLine()));
        Map<String,String> headers=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        String line;
        while((line=client.readLine())!=null&&!line.isEmpty()){
            String[] parts=line.split(":",2);
            headers.put(parts[0],parts[1].trim());
        }
        check("identity".equals(headers.get("Accept-Encoding"))&&!headers.containsKey("X-CONVERT"));
        if(range){
            check(("bytes=0-"+(payload.length-1)).equals(headers.get("Range")));
            check("1".equals(headers.get("getcontentFeatures.dlna.org")));
        }else {
            check(!headers.containsKey("Range")&&"Apache-HttpClient".equals(headers.get("User-Agent")));
            check(!headers.getOrDefault("Cache-Control","").contains("no-transform"));
            check(!headers.containsKey("X-SESSION_ID")&&!headers.containsKey("Authorization"));
        }
        String response="HTTP/1.1 "+(range?"206 Partial Content":"200 OK")+"\r\n"+
            "Accept-Ranges: bytes\r\nConnection: close\r\nTransfer-Encoding: chunked\r\nContent-Type: image/jpeg\r\n"+
            (range?"Content-Range: bytes 0-"+(payload.length-1)+"/"+payload.length+"\r\n":"")+"\r\n";
        OutputStream stream=new BufferedOutputStream(socket.getOutputStream());
        stream.write(response.getBytes(StandardCharsets.US_ASCII));
        for(int i=0;i<payload.length;i+=12287){
            int n=Math.min(12287,payload.length-i);
            stream.write((Integer.toHexString(n)+"\r\n").getBytes(StandardCharsets.US_ASCII));
            stream.write(payload,i,n);stream.write(13);stream.write(10);
        }
        stream.write("0\r\n\r\n".getBytes(StandardCharsets.US_ASCII));stream.flush();
    }
    public static void main(String[] args)throws Exception{
        final byte[] small=image(3456,2592,2774530),full=image(4864,3648,5735936);
        ExecutorService io=Executors.newSingleThreadExecutor();
        try(ServerSocket server=new ServerSocket(50001,2,InetAddress.getByName("127.0.0.1"))){
            server.setSoTimeout(6500);
            Future<Boolean> ok=io.submit(()->{
                for(int pass=0;pass<3;pass++)try(Socket socket=server.accept()){
                    socket.setSoTimeout(3500);reply(socket,pass==1,pass==0?small:full);
                }
                return true;
            });
            Camera c=new Camera("127.0.0.1",url->(HttpURLConnection)url.openConnection(Proxy.NO_PROXY));
            Camera.Photo p=new Camera.Photo();
            p.url="http://127.0.0.1:50001/DO000001.JPG?a=1&b=2";p.kind="CAM_ORG";p.size=full.length;
            p.full.listed("http-get:*:image/jpeg:DLNA.ORG_OP=01;DLNA.ORG_CI=0","4864x3648");
            ShotQueue q=new ShotQueue();
            q.publishOriginal(c,new ShotQueue.Store(){
                public boolean published(Camera.Photo item){return false;}
                public void publish(Camera.Photo item)throws Exception{
                    ByteArrayOutputStream output=new ByteArrayOutputStream();
                    c.download(item,output,(read,total)->{});
                    check(Arrays.equals(full,output.toByteArray()));
                }
            },p,0);
            check(q.retried&&c.rangeWorked&&c.downloadStatus==206);
            c.rangeWorked=false;
            q.publishOriginal(c,new ShotQueue.Store(){
                public boolean published(Camera.Photo item){return false;}
                public void publish(Camera.Photo item)throws Exception{
                    ByteArrayOutputStream o=new ByteArrayOutputStream();
                    c.download(item,o,(read,total)->{});
                    check(Arrays.equals(full,o.toByteArray()));
                }
            },p,0);
            check(ok.get()&&c.downloadStatus==200&&c.received==full.length&&c.transport.contains("plain GET"));
            System.out.println("PASS plain GET on the unchanged original URL, generic client token, no resize or range, full 4864x3648 byte match");
            System.out.println("PASS real loopback HTTP • chunked 200 (2774530) → chunked 206 (5735936) • exact synthetic original incl. trailer");
        }finally{io.shutdownNow();}
    }
}
