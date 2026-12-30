package dev.stillport;
import java.net.*;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

final class Trial implements Camera.Link {
    boolean shootingFixture,twoFiles,emptyQueue,fourFiles;
    int receipts;
    // Deterministic native-send fixture. Each original GET advances a one-item directory.
    int rolling;
    boolean cycle,holdLast;
    boolean menuFixture, noRaw, newOffer, switchDirectory, lostKeep;
    int setupRequests, refreshCaps, keepAlives, menuReads;
    String setupReply="ok";
    String fixtureDefs="<camrply><result>ok</result><menuset><item id='photo_size' cmd_type='picture_size' cmd_value='original'/><item id='auto_send_size' cmd_mode='setsetting' cmd_type='send_size' cmd_value='original' title_id='PRIVATE'/><item id='local' func_type='sp_embeded_playview_settings_camera_resize_only_original'/><item id='movie_send_size' cmd_mode='setsetting' cmd_type='send_size' cmd_value='org'/></menuset></camrply>";
    String fixtureLive="<camrply><result>ok</result><menuinfo><item id='auto_send_size' enable='yes' value='M'/><item id='photo_size' enable='on' value='original'/></menuinfo></camrply>";
    String queueResult="ok",queueCount="1";
    byte[] image,smaller;
    int smallLeft,gets;
    boolean drainOnRead;
    int ranges;
    boolean originalInPlayback,refusePlayback,unknownPlayback;
    int plainGets;
    String fileHint;
    int leaveOnState;
    String rangeResponse="ignore";
    String declared="",metadataMode="";
    boolean authorized,partial,invalid,reject,delay,named;
    int requests,states,faults,pages,plays,metadata,contentReads,busy;
    String firstBody="";
    boolean metadataFault,chunked;
    String order="";
    String faultBody="<s:Envelope xmlns:s='urn:test'><s:Body><s:Fault><faultcode>s:Client</faultcode><detail><UPnPError xmlns='urn:schemas-upnp-org:control-1-0'><errorCode>501</errorCode><errorDescription>Action Failed</errorDescription><private>SECRET</private></UPnPError></detail></s:Fault></s:Body></s:Envelope>";
    String lastBody="",action="",contentType="";

    boolean tokenSeen;
    Trial(byte[] image){this.image=image;}
    public HttpURLConnection open(URL url){
        return new HttpURLConnection(url){
            public void disconnect(){}
            public boolean usingProxy(){return false;}
            public void connect(){}
            ByteArrayOutputStream payload=new ByteArrayOutputStream();
            public int getResponseCode(){
                if(url.getPort()==50001&&getRequestProperty("Range")!=null){
                    if(!("bytes=0-"+(image.length-1)).equals(getRequestProperty("Range"))||
                        !"1".equals(getRequestProperty("getcontentFeatures.dlna.org"))||
                        getRequestProperty("X-CONVERT")!=null)throw new AssertionError();
                    ranges++;
                    if("denied".equals(rangeResponse))return 403;
                    if("refuse".equals(rangeResponse))return 416;
                    if(!"ignore".equals(rangeResponse))return 206;
                }
                if(url.getPort()==60606){
                    lastBody=new String(payload.toByteArray(),StandardCharsets.UTF_8);
                    if(lastBody.contains(">BrowseMetadata<")){
                        metadata++;
                        return metadataFault?500:200;
                    }
                    order+="B";pages++;if(pages==1)firstBody=lastBody;
                    action=getRequestProperty("SOAPACTION");contentType=getRequestProperty("Content-Type");
                    if(pages<=faults)return 500;
                }
                return 200;
            }
            public InputStream getErrorStream(){return stream(faultBody);}
            public String getHeaderField(String key){
                if("X-FILE_SIZE".equals(key))return fileHint;
                if(getRequestProperty("Range")!=null&&!"ignore".equals(rangeResponse)){
                    if(key.equals("Content-Range")){
                        if("missing".equals(rangeResponse))return null;
                        if("part".equals(rangeResponse))return "bytes 0-21/"+image.length;
                        if("wrong".equals(rangeResponse))return "bytes 0-"+(image.length-1)+"/"+(image.length+1);
                        return "bytes 0-"+(image.length-1)+"/"+image.length;
                    }
                    if("converted".equals(rangeResponse)&&key.equals("contentFeatures.dlna.org"))return "DLNA.ORG_PN=JPEG_MED;DLNA.ORG_CI=1";
                }
                if(chunked&&"Transfer-Encoding".equalsIgnoreCase(key))return "chunked";return "Content-Type".equalsIgnoreCase(key)?"image/jpeg":null;}
            public OutputStream getOutputStream(){return payload;}
            boolean exactRange(){return getRequestProperty("Range")!=null&&"full".equals(rangeResponse);}
            public long getContentLengthLong(){return chunked?-1:(url.getPort()==50001&&!exactRange()&&smallLeft>0?smaller.length:image.length);}
            public InputStream getInputStream(){
                String reply;
                if(menuFixture&&"/cam.cgi".equals(url.getPath())){
                    String query=url.getQuery();
                    if("mode=getinfo&type=capability".equals(query)){
                        refreshCaps++;
                        String dir=switchDirectory&&setupRequests>0?"OTHER":"QUEUE";
                        String feature=noRaw?"<other><camspec>raw_send_enable</camspec></other>":"<camspeclist><camspec>raw_send_enable</camspec></camspeclist>";
                        return stream("<camrply><result>ok</result><model>DC-TZ300</model>"+feature+"<autouploaddirinfo><autouploaddirlist><dir><dir object_id='"+dir+"'/></dir></autouploaddirlist></autouploaddirinfo></camrply>");
                    }
                    if("mode=getinfo&type=allmenu".equals(query)){menuReads++;return stream(fixtureDefs);}
                    if("mode=getinfo&type=curmenu".equals(query)){menuReads++;return stream(fixtureLive);}
                    if("mode=getstate&type=keep_alive".equals(query)){
                        keepAlives++;
                        if(lostKeep)return stream("err_reject");
                    }
                    if(query.startsWith("mode=setsetting")&&!query.contains("type=device_name")){
                        if(!"mode=setsetting&type=raw_img_send&value=enable".equals(query)||!authorized||noRaw||shootingFixture||setupRequests!=0)throw new AssertionError();
                        setupRequests++;
                        if("ok".equals(setupReply)&&newOffer){smallLeft=0;fileHint=""+image.length;}
                        return stream("<camrply><result>"+setupReply+"</result></camrply>");
                    }
                }
                if(shootingFixture){
                    if(url.toString().contains("playmode"))throw new AssertionError();
                    if(url.getPort()==60606&&!lastBody.contains("<ObjectID>QUEUE</ObjectID>"))throw new AssertionError();
                    if(url.toString().contains("notify&type=transfer&value=ok&value2=QUEUE"))receipts++;
                    if(url.toString().contains("get_content_info&value=QUEUE"))return stream("<camrply><result>"+queueResult+"</result><total_content_number>"+queueCount+"</total_content_number></camrply>");
                    if(url.toString().contains("getinfo&type=capability"))return stream("<camrply><result>ok</result><model>DC-TZ300</model><autouploaddirinfo><autouploaddirlist><dir><dir object_id='QUEUE'/></dir></autouploaddirlist></autouploaddirinfo></camrply>");
                }
                if(url.getPort()==50001){
                    gets++;
                    if(getRequestProperty("X-CONVERT")!=null)throw new AssertionError();
                    if("Apache-HttpClient".equals(getRequestProperty("User-Agent"))){
                        plainGets++;
                        if(getRequestProperty("Range")!=null||getRequestProperty("Cache-Control")!=null)throw new AssertionError();
                    }else if(!"no-cache, no-transform".equals(getRequestProperty("Cache-Control")))throw new AssertionError();
                    if(drainOnRead||rolling>0&&gets>=rolling&&!holdLast){emptyQueue=true;queueCount="0";}
                    if(smallLeft>0&&!exactRange()){smallLeft--;return new ByteArrayInputStream(smaller);}
                    return new ByteArrayInputStream(partial?Arrays.copyOf(image,image.length/2):image);
                }
                if(url.getPort()==60606){
                    if(lastBody.contains(">BrowseMetadata<")&&metadataMode.isEmpty())return stream("<page><NumberReturned>1</NumberReturned><TotalMatches>1</TotalMatches><Result>&lt;DIDL-Lite&gt;&lt;container id='0' childCount='1'/&gt;&lt;/DIDL-Lite&gt;</Result></page>");
                    String data="<DIDL-Lite xmlns='urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/' xmlns:dc='http://purl.org/dc/elements/1.1/'><item><dc:title>Test &amp; JPEG</dc:title><dc:date>2026-01-01T10:00:00</dc:date><res size='"+image.length+"' protocolInfo='http-get:*:image/jpeg:DLNA.ORG_PN=JPEG_LRG;DLNA.ORG_CI=0;PANASONIC.COM_PN=CAM_ORG'>http://192.168.54.1:50001/DO100001%2EJPG?a=1&amp;b=2</res><res protocolInfo='PANASONIC.COM_PN=CAM_TN'>http://192.168.54.1:50001/DT100001.JPG</res></item></DIDL-Lite>";
                    if(!metadataMode.isEmpty()){
                        data=data.replace("<item>","<item id='item01'>");
                        if(lastBody.contains(">BrowseMetadata<")){
                            if(!lastBody.contains("<ObjectID>item01</ObjectID>"))throw new AssertionError();
                            data=data.replace("a=1","a=3");
                            if(metadataMode.equals("changed"))data=data.replace("item01","item02");
                            if(metadataMode.equals("external"))data=data.replace("192.168.54.1","192.0.2.1");
                            if(metadataMode.equals("smaller"))data=data.replace("size='"+image.length+"'","size='111'");
                            if(metadataMode.equals("same"))data=data.replace("a=3","a=1");
                        }
                    }
                    if(!declared.isEmpty())data=data.replace("<res size=","<res resolution='"+declared+"' size=");
                    if(rolling>0){
                        int head=cycle?gets%2:Math.min(rolling-1,gets);
                        data=data.replace("DO100001","DO"+(100001+head));
                    }
                    if(shootingFixture&&receipts>0&&!fourFiles&&!twoFiles)data=data.replace("DO100001","DO100002");
                    if(emptyQueue)return stream("<page><NumberReturned>0</NumberReturned><TotalMatches>0</TotalMatches></page>");
                    if(fourFiles){
                        String item=data.substring(data.indexOf("<item>"),data.indexOf("</DIDL-Lite>"));
                        data=data.replace("</DIDL-Lite>",item.replace("DO100001","DO100002")+item.replace("DO100001","DO100003")+item.replace("DO100001","DO100004")+"</DIDL-Lite>");
                    }
                    if(twoFiles)data=data.replace("</DIDL-Lite>",data.substring(data.indexOf("<item>")).replace("DO100001","DO100002"));
                    reply=invalid?"<fault/>":"<page><NumberReturned>1</NumberReturned><TotalMatches>1</TotalMatches><Result>"+data.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")+"</Result></page>";
                }else{
                    if(url.toString().contains("get_content_info")){
                        order+="C";contentReads++;
                        return stream(contentReads<=busy?"<camrply><result>err_busy</result></camrply>":"<camrply><result>ok</result><total_content_number>88</total_content_number></camrply>");
                    }
                    if(url.toString().contains("playmode")){
                        plays++;order+="P";
                        if(refusePlayback)return stream("err_reject");
                        if(originalInPlayback)smallLeft=0;
                        if(unknownPlayback)return stream("fixture_unknown_status");
                    }
                    if(url.toString().contains("req_acc")){
                        requests++;
                        if(reject)return stream("err_reject");
                        if(delay&&requests==1)return stream("ok_under_research_no_msg");
                        authorized=true;
                        return stream("ok,CAMERA,remote,open,TEST_TOKEN");
                    }
                    if(url.toString().contains("device_name"))named=authorized;
                    if(url.toString().contains("getstate")){
                        order+="S";states++;
                        tokenSeen="TEST_TOKEN".equals(getRequestProperty("X-SESSION_ID"));
                    }
                    reply="<camrply><result>"+(authorized?"ok":"err_reject")+"</result><cammode>play</cammode><sd_access>off</sd_access><model>DC-TZ300</model><firmware>1.0</firmware></camrply>";
                }
                if(fourFiles)reply=reply.replace(">1</NumberReturned>",">4</NumberReturned>").replace(">1</TotalMatches>",">4</TotalMatches>");
                if(twoFiles)reply=reply.replace(">1</NumberReturned>",">2</NumberReturned>").replace(">1</TotalMatches>",">2</TotalMatches>");
                if(shootingFixture||leaveOnState>0&&states>=leaveOnState)reply=reply.replace(">play<",">rec<");
                return new ByteArrayInputStream(reply.getBytes(StandardCharsets.UTF_8));
            }
        };
    }
    static InputStream stream(String s){return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));}
    static void require(boolean valid)throws IOException{if(!valid)throw new IOException("Test failed");}
    // Put a complete JPEG in APP1. Its EOI must not terminate the outer picture.
    static byte[] withThumbnail(byte[] main,byte[] thumb)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        DataOutputStream data=new DataOutputStream(out);
        data.writeShort(0xffd8);data.writeShort(0xffe1);data.writeShort(thumb.length+2);
        data.write(thumb);data.write(main,2,main.length-2);return out.toByteArray();
    }
    static void run(byte[] image)throws Exception{
        byte[] nested=withThumbnail(image,image);
        byte[] extended=Arrays.copyOf(nested,nested.length+8192);
        extended[extended.length-5]=-1;extended[extended.length-4]=-39;
        Trial padded=new Trial(extended);padded.chunked=true;
        Camera stream=new Camera("192.168.54.1",padded);
        Camera.Photo sample=new Camera.Photo();
        sample.kind="CAM_ORG";sample.url="http://192.168.54.1:50001/DO100001.JPG";sample.size=extended.length;
        ByteArrayOutputStream saved=new ByteArrayOutputStream();
        stream.download(sample,saved,(a,b)->{});
        require(stream.chunked&&stream.framing.eoi==nested.length-2&&Arrays.equals(extended,saved.toByteArray()));
        padded.image=Arrays.copyOf(nested,nested.length-2);sample.size=padded.image.length;
        try{stream.download(sample,new ByteArrayOutputStream(),(a,b)->{});throw new AssertionError();}catch(IOException expected){}
        require(stream.framing.eoi<0&&stream.issue.equals("missing primary JPEG end"));
        Trial t=new Trial(image);
        Camera c=new Camera("192.168.54.1",t);
        t.delay=true;
        Trial pairing=new Trial(image);
        Camera registration=new Camera(c.host,pairing);
        registration.connect("test",true);
        require("ok".equals(registration.access)&&!pairing.named&&pairing.states==0&&!registration.registered);
        c.connect("test");c.info();
        require(t.named&&t.requests==2&&t.states==1&&t.tokenSeen&&c.registered);
        Trial denial=new Trial(image);
        denial.reject=true;
        try{new Camera(c.host,denial).connect("test");throw new AssertionError();}catch(IOException expected){}
        require(denial.requests==1&&denial.states==0&&!denial.named);
        Trial existing=new Trial(image);
        existing.authorized=true;
        Camera reuse=new Camera(c.host,existing);
        reuse.existing=true;reuse.connect("test");
        require(reuse.registered&&existing.requests==0&&!existing.named);
        reuse.lastState=System.nanoTime()-3000000000L;
        reuse.heartbeat();require(existing.states==2);
        existing.faults=1;existing.busy=1;
        existing.faultBody=existing.faultBody.replace("501","701").replace("Action Failed","No such object");
        reuse.info();
        List<Camera.Photo> recovered=reuse.list(false,false);
        require(recovered.size()==1&&existing.pages==2&&existing.plays==0&&existing.requests==0);
        require(existing.contentReads==2&&existing.metadata==1&&reuse.contentCount==88&&reuse.dlnaCount==1);
        require(existing.lastBody.contains("<RequestedCount>1</RequestedCount>")&&reuse.rootSummary.contains("root exposed"));
        ByteArrayOutputStream afterFault=new ByteArrayOutputStream();
        reuse.download(recovered.get(0),afterFault,(a,b)->{});
        require(Arrays.equals(afterFault.toByteArray(),image));
        require(reuse.listingReport().contains("UPnP 701")&&!reuse.listingReport().contains("SECRET")&&reuse.mode.equals("play"));
        require(existing.action.contains("ContentDirectory:1#Browse")&&existing.contentType.equals("text/xml; charset=utf-8"));
        byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(existing.firstBody.getBytes(StandardCharsets.UTF_8));
        require(String.format("%064x",new java.math.BigInteger(1,hash)).equals("1f7eb58bef25f95b6b46eb05504f8ac6001aab2085c45c0efca6660e293cc794"));
        require(c.model.equals("DC-TZ300")&&c.firmware.equals("1.0"));
        List<Camera.Photo> photos=c.list(false,true);
        require(photos.size()==1&&t.plays==1&&t.order.contains("PSCB"));
        Camera.Photo p=photos.get(0);
        require(p.name.equals("DO100001.JPG")&&p.url.endsWith("%2EJPG?a=1&b=2")&&p.kind.equals("CAM_ORG"));
        t.partial=true;
        try{c.download(p,new ByteArrayOutputStream(),(a,b)->{});throw new AssertionError();}catch(IOException expected){}
        c.refresh(p);
        require(t.lastBody.contains("<StartingIndex>0</StartingIndex><RequestedCount>1</RequestedCount>")&&c.refreshResult.endsWith("matched"));
        t.partial=false;
        ByteArrayOutputStream repaired=new ByteArrayOutputStream();
        c.download(p,repaired,(a,b)->{});
        require(Arrays.equals(repaired.toByteArray(),image));
        t.invalid=true;
        try{new Camera(c.host,t).list(false,false);throw new AssertionError();}catch(NumberFormatException expected){}
        t.invalid=false;
        Camera again=new Camera(c.host,t);again.connect("test");
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        again.download(p,out,(a,b)->{});
        require(Arrays.equals(out.toByteArray(),image));
        require(again.list(false,false).get(0).identity().equals(p.identity()));
    }
}
