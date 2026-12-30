package dev.stillport;

import java.io.*;
import java.net.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import javax.xml.parsers.*;
import org.w3c.dom.*;

final class Camera {
    interface Link { HttpURLConnection open(URL url) throws IOException; }
    interface Meter { void show(long bytes, long total) throws IOException; }
    final Link link;
    final String host;
    volatile boolean stopped,answered;
    interface Step { void progress(String message); }
    Step step=message->{};
    String access="not started", state="not checked", nameResult="not sent", session="", tcp="not checked";
    boolean registered,existing;
    int handshakeHttp;
    long lastState;
    static String safe(String token){
        switch(token){
            case "ok": case "err_db": case "busy": case "err_busy": case "err_reject": case "err_rejected":
            case "err_param": case "err_unsuitable_app": case "err_unsupported":
            case "err_unsuitable_mode": case "err_not_ready": case "err_non_support":
            case "ok_under_research_no_msg": case "ok_under_research":
            case "err_user_refused": case "err_others_requesting": case "err_wifi_connecting":
            case "err_already_connected": case "err_sdcard_access": case "err_rec":
            case "err_access": case "err_auth": case "err_denied": return token;
            default:return "unrecognized reply";
        }
    }
    boolean shooting,passiveImport;
    static class LeftPlayback extends IOException {}
    void guardPlayback()throws LeftPlayback{
        if(passiveImport&&(shooting||!"ok".equals(state)||!Signals.idle(model,mode,sd))){
            stage="Left playback";throw new LeftPlayback();
        }
    }
    int status;
    String mode="unknown",card="unknown",sd="unknown",browseTrace="",playResult="off",refreshResult="unused";
    int recoveryStep=0,contentCount=-1,dlnaCount=-1,busyPolls=0,pageSize=25;
    boolean metadataTried;
    String contentStatus="not queried",rootSummary="not queried";
    String counts(){
        return "\nCamera count: "+(contentCount<0?"unknown":contentCount)+" • "+contentStatus+" • busy polls "+busyPolls+
               "\nDLNA TotalMatches: "+(dlnaCount<0?"unknown":dlnaCount)+" • root metadata: "+rootSummary;
    }
    static String allowed(String input,String pattern){
        return input.matches(pattern)?input:"unknown";
    }
    static String faultSummary(InputStream input){
        if(input==null)return "no body";
        try(InputStream in=input){
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            byte[] b=new byte[1024];int n;
            while((n=in.read(b))!=-1){
                if(bytes.size()+n>16384)return "oversized fault";
                bytes.write(b,0,n);
            }
            if(bytes.size()==0)return "empty body";
            String xml=bytes.toString("UTF-8").trim();
            if(!xml.startsWith("<"))return "non-XML body";
            Element root=parse(xml).getDocumentElement();
            String code=allowed(field(root,"errorCode"),"[0-9]{3,4}");
            String reason=field(root,"errorDescription");
            if(reason.isEmpty())reason=field(root,"faultstring");
            String category=allowed(field(root,"faultcode").replaceFirst("^.*:",""),"Client|Server|Sender|Receiver|MustUnderstand|VersionMismatch");
            String label=allowed(reason,"(?i)UPnPError|Action Failed|Invalid Action|Invalid Args|No Such Object|No Such Container|Not Authorized|Access Denied|Unauthorized|Invalid CurrentTagValue|Cannot Process the Request|Invalid Sort Criteria|Unsupported or invalid sort criteria|Internal Server Error|Device Busy|Forbidden|Not Implemented|Restricted Object|Bad Metadata");
            return "SOAP "+category+" • UPnP "+code+" • "+label;
        }catch(Exception e){return "unreadable fault";}
    }
    static final class BrowseFailure extends IOException {
        final int http;final String summary;
        BrowseFailure(int status,String detail){http=status;summary=detail;}
    }
    String stateText(){return "mode "+mode+" • card "+card+" • SD access "+sd;}
    String listingReport(){
        return "\nPlayback command: "+playResult+"\n"+stateText()+counts()+browseTrace+"\nFile refresh: "+refreshResult;
    }

    long received,expected,listed,written,offered=-1;
    String sizeHint(){
        return offered>0?" • X-FILE_SIZE "+offered+" ("+(offered==listed?"listed":offered==received?"body":"other")+")":"";
    }
    String type="none",encoding="none",resource="none",issue="none";
    int downloadStatus;
    boolean chunked;
    String transport="",alternate="";
    boolean rangeWorked,rangeRefused;
    Jpeg framing;
    String stats(){
        return stage+" • "+issue+"\n"+resource+" • HTTP "+(downloadStatus>0?downloadStatus:"—")+" • "+type+
            " • "+encoding+(chunked?" • chunked":"")+transport+sizeHint()+alternate+"\nListed "+listed+" • Length "+expected+" • Read "+received+" • Written "+written+(framing==null?"":framing.report(received));
    }
    IOException fault(String reason){issue=reason;return new IOException(reason);}
    static String mime(String header){
        if(header==null)return "absent";
        String v=header.split(";",2)[0].trim().toLowerCase(Locale.US);
        return v.matches("(image/(jpeg|jpg|x-panasonic-rw2)|application/(octet-stream|xml)|text/(plain|html|xml))")?v:"other";
    }
    volatile HttpURLConnection current;
    String model="unknown", firmware="unknown", stage="Camera authorization";
    int jpeg,raw,items;
    Camera(String host, Link link){this.host=host;this.link=link;}
    void check() throws IOException {if(stopped)throw new InterruptedIOException();}
    HttpURLConnection request(String url,String body)throws IOException{
        return request(url,body,null);
    }
    HttpURLConnection request(String url,String body,Photo original)throws IOException{
        check();
        HttpURLConnection c=current=link.open(new URL(url));
        c.setConnectTimeout(6500);
        if(!session.isEmpty()&&url.contains("/cam.cgi?"))c.setRequestProperty("X-SESSION_ID",session);
        c.setReadTimeout(url.contains("req_acc")||c.getURL().getPort()==50001?35000:14000);
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setRequestProperty("Accept-Encoding","identity");
        c.setRequestProperty("Connection","close");
        if(c.getURL().getPort()==50001){
            // The native transfer uses the unmodified camera URL and a plain
            // media GET. The generic HTTP client token is not a device ID.
            // Never alter registration, send X-CONVERT or request another host.
            if(original!=null&&original.full.nativeCopy&&!original.full.retry){
                c.setRequestProperty("User-Agent","Apache-HttpClient");
            }else c.setRequestProperty("Cache-Control","no-cache, no-transform");
            if(original!=null&&original.full.retry){
                // RFC 9110 §14. A single complete representation on this same camera URL.
                c.setRequestProperty("Range","bytes=0-"+(original.size-1));
                c.setRequestProperty("Accept","image/jpeg");
                c.setRequestProperty("getcontentFeatures.dlna.org","1");
            }
        }
        if(body!=null){
            c.setDoOutput(true);
            c.setRequestMethod("POST");
            if(!existing&&"ok".equals(playResult)){
                c.setRequestProperty("Accept","text/xml");
                c.setRequestProperty("Content-Type","text/xml; charset=\"utf-8\"");
            }else c.setRequestProperty("Content-Type","text/xml; charset=utf-8");
            c.setRequestProperty("SOAPACTION","\"urn:schemas-upnp-org:service:ContentDirectory:1#Browse\"");
            byte[] b=body.getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(b.length);
            try(OutputStream out=c.getOutputStream()){out.write(b);}
        }
        status=c.getResponseCode();answered|=status>0;
        if(url.contains("/cam.cgi?")&&!registered)handshakeHttp=status;
        if(c.getURL().getPort()==50001){
            downloadStatus=status;type=mime(c.getHeaderField("Content-Type"));
            expected=c.getContentLengthLong();
            chunked="chunked".equalsIgnoreCase(c.getHeaderField("Transfer-Encoding"));
            String enc=c.getHeaderField("Content-Encoding");
            encoding=enc==null||enc.equalsIgnoreCase("identity")?"identity":"encoded";
            if(original!=null){
                original.full.ranges(c.getHeaderField("Accept-Ranges"));
                if(original.full.retry&&status==416){
                    rangeWorked=false;rangeRefused=true;
                }
                offered=Original.fileSize(c.getHeaderField("X-FILE_SIZE"));
                transport=original.full.description()+(original.full.nativeCopy&&!original.full.retry?" • plain GET":"");
                String contentRange=c.getHeaderField("Content-Range");
                boolean partial=original.full.retry&&status==206;
                boolean exact=Original.complete(contentRange,original.size);
                if(partial)transport+=exact?" • exact range":contentRange==null?" • missing range":
                    contentRange.matches("(?i)bytes [0-9]{1,12}-[0-9]{1,12}/[0-9]{1,12}")?" • wrong range "+contentRange:" • wrong range";
                if(status==200||status==206){
                    String problem=Original.converted(c.getHeaderField("contentFeatures.dlna.org"))?"converted representation":
                        !"identity".equals(encoding)?"unexpected encoding":
                        status==206&&(!partial||!exact)||status==200&&contentRange!=null?"invalid byte range":null;
                    if(problem!=null){c.disconnect();stage="Validate original";throw fault(problem);}
                    if(partial)return c;
                }
            }
        }
        if(status!=200){
            try{
                if(body!=null)throw new BrowseFailure(status,faultSummary(c.getErrorStream()));
                throw new IOException("HTTP "+status);
            }finally{c.disconnect();}
        }
        return c;
    }
    static Document parse(String s)throws Exception{
        if(s.length()>4000000 || s.contains("<!DOCTYPE") || s.contains("<!ENTITY"))throw new IOException();
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        f.setExpandEntityReferences(false);
        return f.newDocumentBuilder().parse(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)));
    }
    static String field(Element root,String name){
        Node n=root.getElementsByTagNameNS("*",name).item(0);
        return n==null?"":n.getTextContent().trim();
    }
    String text(String path,String body)throws Exception{
        HttpURLConnection c=request("http://"+host+path,body);
        try(InputStream in=c.getInputStream()){
            ByteArrayOutputStream o=new ByteArrayOutputStream();
            byte[] b=new byte[8192];int n;
            while((n=in.read(b))!=-1){check();o.write(b,0,n);if(o.size()>4000000)throw new IOException();}
            return o.toString("UTF-8").trim();
        }finally{c.disconnect();}
    }
    String cmd(String mode)throws Exception{
        String s=text("/cam.cgi?mode="+mode,null);
        if(s.startsWith("<")){
            Element root=parse(s).getDocumentElement();
            if(mode.equals("getstate")||mode.equals("getstate&type=keep_alive")&&!field(root,"cammode").isEmpty()){
                this.mode=allowed(field(root,"cammode"),"(?i)play|rec|playmode|recmode|record|playback|other");
                shooting=field(root,"interval_status").matches("(?i)rec|pause|recording")||
                    field(root,"video_rec").matches("(?i)on|rec|recording")||
                    field(root,"rec_status").matches("(?i)rec|recording");
                sd=allowed(field(root,"sd_access"),"on|off");
                card=allowed(field(root,"sdcardstatus"),"(?i)insert|inserted|normal|ready|none|no_card|error|write_protect|on|off");
            }
            return field(root,"result").replace('-','_');
        }
        if(mode.equals("getstate")){this.mode="unknown";sd="unknown";}
        String[] parts=s.split(",",-1);
        if(mode.startsWith("accctrl")&&parts.length==5&&parts[0].equals("ok")
                &&parts[2].equals("remote")&&parts[4].matches("[a-zA-Z0-9_.-]{1,128}"))session=parts[4];
        return parts[0].trim().replace('-','_');
    }
    boolean pending(String s){
        return s.equals("busy")||s.equals("err_busy")||s.equals("ok_under_research_no_msg")||s.equals("ok_under_research");
    }
    void connect(String id)throws Exception{connect(id,false);}
    void connect(String id,boolean registrationOnly)throws Exception{
        if(registrationOnly&&existing)throw new IOException();
        stage="Camera authorization";
        if(existing){
            access="existing session requested";
        }else{
            // A working getstate alone does not prove that this client registered.
            step.progress("Approve Stillport on the camera if asked.");
            long until=System.nanoTime()+35000000000L;
            for(int i=0;i<20;i++){
                check();
                access="awaiting reply";
                access=safe(cmd("accctrl&type=req_acc&value="+id+"&value2=Stillport"));
                if(access.equals("ok"))break;
                if(!pending(access)||System.nanoTime()>=until)throw new IOException();
                step.progress("Camera is waiting. Check its screen for an approval prompt.");
                Thread.sleep(1200);
            }
            if(!access.equals("ok"))throw new IOException();
            if(registrationOnly)return;
            check();
            step.progress("Identifying this phone as Stillport…");
            try{nameResult=safe(cmd("setsetting&type=device_name&value=Stillport"));}
            catch(IOException e){nameResult="unavailable";}
        }
        step.progress("Verifying the camera session…");
        for(int i=0;i<6;i++){
            check();
            state=safe(cmd("getstate"));
            if(state.equals("ok")){
                lastState=System.nanoTime();
                registered=true;return;
            }
            if(!pending(state))throw new IOException();
            Thread.sleep(1000);
        }
        throw new IOException();
    }
    void heartbeat()throws Exception{
        if(registered&&System.nanoTime()-lastState>2000000000L){
            String previous=stage;
            stage="Session lost";
            state=safe(cmd("getstate"));
            if(!state.equals("ok"))throw new IOException();
            guardPlayback();lastState=System.nanoTime();stage=previous;
        }
    }
    Element capability;
    void info(){
        try{
            Element e=parse(text("/cam.cgi?mode=getinfo&type=capability",null)).getDocumentElement();
            capability=e;
            for(String key:new String[]{"model","modelname","model_name"}){
                String v=field(e,key);
                if(v.matches("(?i)(DC-|DMC-)?[A-Z]{1,4}[0-9]{1,4}[A-Z]{0,3}"))model=v;
            }
            for(String key:new String[]{"firmware","version","firmware_version","firmver"}){
                String v=field(e,key);
                if(v.matches("[vV]?[0-9]{1,3}(\\.[0-9]{1,3}){1,3}"))firmware=v;
            }
        }catch(Exception ignored){}
    }
    static final class Photo {
        String url,name,date,kind,itemId="";
        long size;int index;
        boolean raw,attached;
        final Original full=new Original();
        String identity(){return name+"|"+date+"|"+size;}
    }
    Element browse(int start,int count)throws Exception{return browse(start,count,false);}
    Element browse(int start,int count,boolean metadata)throws Exception{return browse(start,count,metadata,"0");}
    Element browse(int start,int count,boolean metadata,String directory)throws Exception{
        if(!directory.matches("[A-Za-z0-9_-]{1,80}"))throw new IOException();
            String soap="<s:Envelope xmlns:s='http://schemas.xmlsoap.org/soap/envelope/' s:encodingStyle='http://schemas.xmlsoap.org/soap/encoding/'><s:Body>"
                +"<u:Browse xmlns:u='urn:schemas-upnp-org:service:ContentDirectory:1' xmlns:pana='urn:schemas-panasonic-com:pana'>"
                +"<ObjectID>"+directory+"</ObjectID><BrowseFlag>"+(metadata?"BrowseMetadata":"BrowseDirectChildren")+"</BrowseFlag><Filter>*</Filter><StartingIndex>"+start
                +"</StartingIndex><RequestedCount>"+count+"</RequestedCount><SortCriteria/><pana:X_FromCP>LumixLink2.0</pana:X_FromCP></u:Browse></s:Body></s:Envelope>";
            return parse(text(":60606/Server0/CDS_control",soap)).getDocumentElement();
    }
    boolean denied(String result){
        return result.matches("(?i).*(denied|authoriz|forbidden|restricted|UPnP 606|err_reject|err_auth|err_access|err_user_refused).*");
    }
    // Camera totals are advisory. Foreign files can inflate them, and zero does not prove no card.
    void contentInfo()throws Exception{
        for(int i=0;i<5;i++){
            check();
            String body;
            try{body=text("/cam.cgi?mode=get_content_info",null);}
            catch(IOException e){
                check();contentStatus="unavailable";
                if(status==401||status==403){stage="Session lost";throw e;}
                return;
            }
            try{
                Element response=body.startsWith("<")?parse(body).getDocumentElement():null;
                contentStatus=safe((response==null?body.split(",",-1)[0]:field(response,"result")).replace('-','_'));
                String number=response==null?"":field(response,"total_content_number");
                if(contentStatus.equals("ok")&&number.matches("[0-9]{1,8}"))contentCount=Integer.parseInt(number);
            }catch(Exception e){contentStatus="unexpected reply";return;}
            if(denied(contentStatus)){stage="Session lost";throw new IOException();}
            if(!pending(contentStatus)&&!"err_db".equals(contentStatus))return;
            busyPolls++;
            if(i==4||busyPolls>=8){stage="Card busy";throw new IOException();}
            step.progress("The camera is preparing the card…");
            Thread.sleep(250L*(i+1));
        }
    }
    void rootMetadata()throws Exception{
        metadataTried=true;
        try{
            Element page=browse(0,0,true);
            Element data=parse(field(page,"Result")).getDocumentElement();
            Element root=(Element)data.getElementsByTagNameNS("*","container").item(0);
            if(root!=null&&"0".equals(root.getAttribute("id"))){
                String children=root.getAttribute("childCount");
                rootSummary="root exposed"+(children.matches("[0-9]{1,8}")?" • children "+children:"");
            }else rootSummary="no root container";
        }catch(BrowseFailure f){
            rootSummary="HTTP "+f.http+" • "+f.summary;
            if(f.http==401||f.http==403||denied(f.summary)){stage="Session lost";throw f;}
        }catch(Exception ignored){check();rootSummary="unavailable";}
    }
    Element listPage(int start)throws Exception{
        // Do not resend the same failed page. Only the root and its reported children are queried.
        int[] sizes={25,1,15,5};
        while(true){
            check();
            int requested=pageSize;
            Element page=null;
            BrowseFailure failure=null;
            String marker="\nChildren "+start+" × "+requested+": ";
            try{
                page=browse(start,requested);
                dlnaCount=Integer.parseInt(field(page,"TotalMatches"));
                int returned=Integer.parseInt(field(page,"NumberReturned"));
                if(start==0||recoveryStep>0&&browseTrace.length()<850)
                    browseTrace+=marker+"HTTP 200 • "+returned+" of "+dlnaCount;
                if(returned!=0||start>0||contentCount<=0){
                    if(pageSize==1)pageSize=25;
                    return page;
                }
            }catch(BrowseFailure f){
                failure=f;
                browseTrace+=marker+"HTTP "+f.http+" • "+f.summary;
                if(f.http!=500||denied(f.summary)||!registered)throw f;
                if(!f.summary.contains("UPnP 701")&&recoveryStep>0)throw f;
            }
            if(recoveryStep>=3){
                if(failure!=null)throw failure;
                stage="Card index empty";throw new IOException();
            }
            recoveryStep++;
            pageSize=sizes[recoveryStep];
            step.progress("Checking card readiness • "+recoveryStep+" of 3");
            Thread.sleep(500L<<(recoveryStep-1));check();
            state=safe(cmd("getstate"));
            browseTrace+="\nState: "+state+" • "+stateText();
            if(!state.equals("ok")){stage="Session lost";throw new IOException();}
            guardPlayback();lastState=System.nanoTime();
            contentInfo();
            if(!metadataTried&&failure!=null&&failure.summary.contains("UPnP 701"))rootMetadata();
        }
    }
    // Re-read a single card entry before retry. Never substitute another resource.
    void refresh(Photo p){
        try{
            refreshResult="index "+p.index+" • not matched";
            Element page=browse(p.index,1);
            Element item=parse(field(page,"Result")).getDocumentElement();
            NodeList resources=item.getElementsByTagNameNS("*","res");
            if(!p.date.equals(field(item,"date")))return;
            for(int i=0;i<resources.getLength();i++){
                Element r=(Element)resources.item(i);
                URI u=new URI(r.getTextContent().trim().replace(" ","%20"));
                URI original=new URI(p.url);
                if(r.getAttribute("protocolInfo").matches(".*PANASONIC.COM_PN="+p.kind+"(;.*)?")&&
                   "http".equals(u.getScheme())&&host.equals(u.getHost())&&u.getUserInfo()==null&&u.getPort()==50001&&
                   u.getFragment()==null&&original.getRawPath().equals(u.getRawPath())){p.url=u.toASCIIString();refreshResult="index "+p.index+" • matched";return;}
            }
        }catch(Exception ignored){}
    }
    List<Photo> list(boolean includeRaw,boolean playback)throws Exception{
        return list(includeRaw,playback,()->true);
    }
    List<Photo> list(boolean includeRaw,boolean playback,java.util.function.BooleanSupplier currentEvent)throws Exception{
        guardPlayback();
        if(playback){
            if(passiveImport){
                // Linked gallery initialization only. Check again at the command boundary.
                if(!registered||existing||!"off".equals(playResult))throw new LeftPlayback();
                state=safe(cmd("getstate"));
                guardPlayback();
                check();
            }
            if(!currentEvent.getAsBoolean())throw new InterruptedIOException();
            stage="Playback";
            playResult="requested";playResult=safe(cmd("camcmd&value=playmode"));
            if(!"ok".equals(playResult)){
                if(denied(playResult))stage="Session lost";
                // The TZ300 can answer this optional command with an unknown
                // status in an already-authorized Auto Transfer session. Use
                // only the passive listing that worked on that same link.
                if(!passiveImport||!registered||existing||!Signals.model(model)||
                    !"unrecognized reply".equals(playResult)||!currentEvent.getAsBoolean())throw new IOException();
                if(!Recovery.ready(this)||!Recovery.idleTwice(this,1200))throw new LeftPlayback();
                check();guardPlayback();
                if(!currentEvent.getAsBoolean())throw new InterruptedIOException();
                browseTrace+="\nIdle Playback rechecked • read only";
                return list(includeRaw,false,currentEvent);
            }
            rangeWorked=false;
            // Confirm playback transition before probing the content database.
            for(int i=0;i<5;i++){
                Thread.sleep(i==0?750:400);check();
                state=safe(cmd("getstate"));
                guardPlayback();
                if("ok".equals(state)&&!mode.matches("(?i)rec|record|recmode")){
                    lastState=System.nanoTime();break;
                }
                if(denied(state))stage="Session lost";
                if(i==4||(!"ok".equals(state)&&!pending(state)))throw new IOException();
            }
        }
        stage="Card listing";
        if(!existing||playback)contentInfo();
        Map<String,Photo> found=new LinkedHashMap<>();
        int total=-1;
        do{
            if(!existing&&items>0)heartbeat();
            if(!currentEvent.getAsBoolean())throw new InterruptedIOException();
            Element page=listPage(items);
            total=Integer.parseInt(field(page,"TotalMatches"));
            int count=Integer.parseInt(field(page,"NumberReturned"));
            if(total<0||total>200000||count<0||count>1000||count==0&&total>items)throw new IOException();
            if(count==0)break;
            originals(page,count,items,includeRaw,found,false);
            items+=count;
        }while(items<total);
        return new ArrayList<>(found.values());
    }
    void originals(Element page,int count,int offset,boolean includeRaw,Map<String,Photo> found,boolean strict)throws Exception{
            Element data=parse(field(page,"Result")).getDocumentElement();
            NodeList entries=data.getElementsByTagNameNS("*","item");
            if(entries.getLength()!=count){
                int folders=data.getElementsByTagNameNS("*","container").getLength();
                browseTrace+="\nItems "+entries.getLength()+" • containers "+folders;
                throw new IOException();
            }
            for(int i=0;i<count;i++){
                int before=found.size();
                Element item=(Element)entries.item(i);
                NodeList resources=item.getElementsByTagNameNS("*","res");
                boolean attached=false;
                for(int j=0;j<resources.getLength();j++){
                    String type=((Element)resources.item(j)).getAttribute("protocolInfo").toUpperCase(Locale.ROOT);
                    if(type.contains("CAM_RAW")||type.contains("VIDEO/")||type.contains("CAM_MPO")||
                            type.contains("CAM_MOTION")||type.contains("CAM_GROUP"))attached=true;
                }
                for(int j=0;j<resources.getLength();j++){
                    Element r=(Element)resources.item(j);
                    String protocol=r.getAttribute("protocolInfo");
                    // DLNA conversion indicator 1 means a transcoded representation.
                    if(Original.converted(protocol))continue;
                    Photo p=new Photo();p.index=offset+i;p.attached=attached;
                    p.raw=protocol.matches(".*PANASONIC.COM_PN=CAM_RAW(;.*)?");
                    if(!p.raw&&!protocol.matches(".*PANASONIC.COM_PN=CAM_(ORG|RAW_JPG)(;.*)?"))continue;
                    p.kind=p.raw?"CAM_RAW":protocol.contains("CAM_RAW_JPG")?"CAM_RAW_JPG":"CAM_ORG";
                    URI u;
                    try{u=new URI(r.getTextContent().trim().replace(" ","%20"));}catch(URISyntaxException ignored){continue;}
                    if(!"http".equals(u.getScheme())||!host.equals(u.getHost())||u.getUserInfo()!=null||
                       u.getPort()!=50001||!u.getPath().matches("(?i)/[a-z0-9_ /-]{1,96}\\."+(p.raw?"(rw2|raw)":"jpe?g")))continue;
                    if(u.getFragment()!=null||u.getRawPath().toLowerCase(Locale.US).contains("%2f"))continue;
                    p.url=u.toASCIIString();p.name=u.getPath().substring(u.getPath().lastIndexOf('/')+1);
                    p.date=field(item,"date");
                    p.itemId=item.getAttribute("id");
                    if(r.getAttribute("size").matches("[0-9]+"))p.size=Long.parseLong(r.getAttribute("size"));
                    p.full.listed(protocol,r.getAttribute("resolution"));
                    if(strict){
                        if(!"CAM_ORG".equals(p.kind)||p.size<=0)continue;
                        if(found.containsKey(p.identity()))throw new IOException();
                    }else if(p.raw)raw++;else jpeg++;
                    if(!p.raw||includeRaw)found.put(p.identity(),p);
                }
                if(strict&&found.size()!=before+1)throw new IOException();
            }
    }
    // A second read-only source of original resource URLs on the same authorized
    // camera. Only the camera's item ID is eligible. A thumbnail, another file,
    // an already tried URL, or a changed expected length is never a substitute.
    int lookups;
    String resourceCheck="not needed";
    boolean alternateOriginal(Photo p)throws Exception{
        if(!registered||!passiveImport||existing||!p.kind.equals("CAM_ORG")||
            p.date.isEmpty()||p.itemId.equals("0")||!p.itemId.matches("[A-Za-z0-9_-]{1,80}")||lookups>=4){
            resourceCheck="no eligible item";return false;
        }
        if(!Recovery.ready(this))throw new LeftPlayback();
        guardPlayback();check();lookups++;
        String previous=stage;
        try{
            stage="Original metadata";resourceCheck="unavailable";
            Element meta=browse(0,0,true,p.itemId);
            if(!field(meta,"NumberReturned").equals("1"))return false;
            Map<String,Photo> same=new HashMap<>();
            originals(meta,1,p.index,false,same,true);
            Photo match=same.get(p.identity());
            if(match==null||!p.itemId.equals(match.itemId)||match.full.width>0&&!p.full.matches(match.full.width,match.full.height)){
                resourceCheck="identity mismatch";return false;
            }
            if(match.url.equals(p.url)){resourceCheck="same resource";return false;}
            if(p.full.width==0){p.full.width=match.full.width;p.full.height=match.full.height;}
            p.url=match.url;resourceCheck="new resource";return true;
        }catch(BrowseFailure e){
            if(e.http==401||e.http==403||denied(e.summary)){stage="Session lost";throw e;}
            resourceCheck="HTTP "+e.http;
            if(e.http==500)lookups=4;
            return false;
        }catch(Exception e){check();return false;}
        finally{if(!"Session lost".equals(stage))stage=previous;}
    }
    void download(Photo p,OutputStream out,Meter meter)throws Exception{
        framing=p.raw?null:new Jpeg();
        stage="Download request";
        received=written=0;expected=-1;listed=p.size;downloadStatus=0;chunked=false;
        type="none";encoding="none";issue="none";resource=p.kind+" :50001";
        if(p.size<=0||p.size>268435456){stage="Validate original";throw fault("unverified original length");}
        transport=alternate="";offered=-1;
        heartbeat();guardPlayback();
        HttpURLConnection c=request(p.url,null,p);
        stage="Read response";
        try(InputStream in=c.getInputStream()){
            long total=expected>0?expected:p.size;
            if(p.raw&&total<=0)throw fault("missing RAW length");
            byte[] b=new byte[65536],head=new byte[4];
            int n;
            while((n=in.read(b))!=-1){
                check();
                if(received<4)System.arraycopy(b,0,head,(int)received,Math.min(n,4-(int)received));
                received+=n;
                if(framing!=null){
                    stage="Validate original";
                    try{framing.accept(b,n);}catch(IOException e){throw fault(framing.error);}
                }
                if(received>268435456||expected>0&&received>expected)throw fault("excess length");
                stage="Stage original";
                out.write(b,0,n);meter.show(received,total);
                stage="Read response";
            }
            check();
            stage="Validate original";
            if(!p.raw&&p.size>0&&received!=p.size&&framing.soi&&framing.eoi>=0&&received<p.size)
                throw fault("smaller JPEG than listed");
            if(received!=p.size)throw fault("original size mismatch");
            if(received<128||total>0&&received!=total)throw fault("incomplete body");
            if(p.raw){
                if(head[0]!=73||head[1]!=73||head[2]!=85||head[3]!=0)throw fault("invalid RAW signature");
            }else{
                if(head[0]!=-1||head[1]!=-40||head[2]!=-1)throw fault("not JPEG");
                try{framing.finish(received,total);}catch(IOException e){throw fault(framing.error);}
                if(!p.full.matches(framing.width,framing.height))throw fault("different dimensions than listed");

            }
        }finally{c.disconnect();}
    }
}
