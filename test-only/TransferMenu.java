package dev.stillport;

import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import org.w3c.dom.*;

/** One foreground inspection of the approved camera. Only fixed paths are requested.
 * No returned menu string is executable. No user labels, URLs or XML leave this class. */
final class TransferMenu {
    final Camera c;
    final ShotQueue q;
    final long event;
    final BooleanSupplier current;
    volatile boolean rawSupport, playbackPreference, finished, eligible, used, unverified;
    volatile String setup="not requested";
    int dirs, items, options, available, controls;
    String catalog="not read", active="not read", keep="not checked", selection="unknown";
    final Set<String> names=new TreeSet<>();
    private static final Pattern SIZE=Pattern.compile("(?:^|_)(?:resize|size|picsize|imagesize|imgsize|resolution)(?:$|_)");
    private static final Pattern SEND=Pattern.compile("(?:^|_)(?:auto_?send|auto_?upload|auto_?transfer|send|transfer|upload|delivery|transmit|tx|sendimage)(?:$|_)");
    private static final Pattern OTHER=Pattern.compile("(?:^|_)(?:rec|record|video|movie|cloud|backup|print|web|stream|thumbnail|liveview|focus|raw|email)(?:$|_)");
    // Limit diagnostic output to camera vocabulary. Do not retain arbitrary IDs.
    private static final Pattern SAFE=Pattern.compile("(?:(?:auto|autosend|autoupload|autotransfer|send|transfer|upload|delivery|transmit|tx|sendimage|photo|pic|img|image|images|jpeg|jpg|file|sp|phone|wifi|bt|to|copy|resize|size|picsize|imagesize|imgsize|resolution|setting|set|mode|select|original|org|orig|large|small|medium|vga|full|m|l|s)_?){1,9}");
    TransferMenu(Camera c,ShotQueue q,BooleanSupplier current){
        this.c=c;this.q=q;event=q.sequence;this.current=current;
    }
    boolean same(){
        return current.getAsBoolean()&&!c.stopped&&c.registered&&!c.existing&&
            !q.closed&&q.sequence==event&&q.handled==event&&q.directory!=null&&
            c.model.matches("(?i)(DC-)?(TZ300|ZS300)");
    }
    void check()throws IOException{
        c.check();
        if(!same())throw new InterruptedIOException();
    }
    void idle()throws Exception{
        check();
        if(!Recovery.ready(c)||!Signals.idle(c.model,c.mode,c.sd))throw new Camera.LeftPlayback();
        check();
    }
    void stable()throws Exception{
        idle();
        if(!Recovery.idleTwice(c,350))throw new Camera.LeftPlayback();
        check();
    }
    static String lower(String s){return s.trim().toLowerCase(Locale.ROOT).replace('-','_');}
    static boolean related(String s){
        String value=lower(s);
        return value.length()<=190&&SIZE.matcher(value).find()&&SEND.matcher(value).find()&&!OTHER.matcher(value).find();
    }
    static String option(String s){
        switch(lower(s)){
            case "original":case "org":case "orig":case "full":return "original";
            case "m":case "medium":case "middle":return "medium";
            case "s":case "small":return "small";
            case "vga":return "VGA";
            case "l":case "large":return "large";
            default:return "unknown";
        }
    }
    void capability(Element root)throws Exception{
        if(root==null||!"ok".equals(Camera.field(root,"result"))||
            !ShotQueue.directory(root).equals(q.directory))throw new IOException();
        rawSupport=false;dirs=0;
        NodeList specs=root.getElementsByTagNameNS("*","camspec");
        for(int i=0;i<specs.getLength();i++){
            Node n=specs.item(i);
            if("camspeclist".equals(n.getParentNode().getLocalName())&&
                "raw_send_enable".equalsIgnoreCase(n.getTextContent().trim()))rawSupport=true;
        }
        NodeList list=root.getElementsByTagNameNS("*","autouploaddirlist");
        if(list.getLength()==1){
            NodeList all=((Element)list.item(0)).getElementsByTagNameNS("*","dir");
            for(int i=0;i<all.getLength();i++)if(((Element)all.item(i)).hasAttribute("object_id"))dirs++;
        }
        NodeList settings=root.getElementsByTagNameNS("*","settinglist");
        if(settings.getLength()==1){
            NodeList entries=((Element)settings.item(0)).getElementsByTagNameNS("*","*");
            for(int i=0;i<entries.getLength()&&i<2000;i++){
                Element e=(Element)entries.item(i);
                String value=e.hasChildNodes()&&e.getChildNodes().getLength()==1?e.getTextContent():"";
                for(String part:new String[]{value,e.getAttribute("type"),e.getAttribute("name"),e.getAttribute("cmd_type")})
                    if(related(part))label(part);
            }
        }
    }
    void label(String type){
        String t=lower(type);
        if(names.size()<5&&t.length()<=54&&SAFE.matcher(t).matches())names.add(t);
    }
    void examine(Element all,Element present)throws IOException{
        Set<String> ids=new HashSet<>();
        if(all!=null){
            NodeList entries=all.getElementsByTagNameNS("*","item");
            if(entries.getLength()>12000)throw new IOException();
            items=entries.getLength();
            for(int i=0;i<items;i++){
                Element e=(Element)entries.item(i);
                String cmd=e.getAttribute("cmd_type");
                String id=e.getAttribute("id");
                String func=e.getAttribute("func_type");
                if("sp_embeded_playview_settings_camera_resize_only_original".equalsIgnoreCase(func))playbackPreference=true;
                String descriptor=id+"_"+cmd+"_"+e.getAttribute("title_id");
                if(!related(descriptor))continue;
                controls++;
                if(!id.isEmpty()&&id.length()<=128)ids.add(id);
                if(!"setsetting".equalsIgnoreCase(e.getAttribute("cmd_mode"))||!related(cmd))continue;
                label(cmd);
                if("original".equals(option(e.getAttribute("cmd_value"))))options++;
            }
        }
        if(present==null)return;
        NodeList entries=present.getElementsByTagNameNS("*","item");
        if(entries.getLength()>12000)throw new IOException();
        Set<String> choices=new HashSet<>();
        for(int i=0;i<entries.getLength();i++){
            Element e=(Element)entries.item(i);
            String id=e.getAttribute("id");
            if(!ids.contains(id)&&!related(id))continue;
            if(!lower(e.getAttribute("enable")).matches("yes|true|enable|enabled|1|on"))continue;
            available++;
            String v=option(e.getAttribute("value"));
            if(!"unknown".equals(v))choices.add(v);
        }
        if(choices.size()==1)selection=choices.iterator().next();
    }
    Element readMenu(boolean all)throws Exception{
        idle();
        String outcome="unavailable";
        try{
            String raw=c.text(all?"/cam.cgi?mode=getinfo&type=allmenu":"/cam.cgi?mode=getinfo&type=curmenu",null);
            check();
            Element doc=raw.startsWith("<")?Camera.parse(raw).getDocumentElement():null;
            outcome=Camera.safe((doc==null?raw:Camera.field(doc,"result")).replace('-','_'));
            if(c.denied(outcome)){c.stage="Session lost";throw new IOException();}
            if(c.pending(outcome))throw new Camera.LeftPlayback();
            return "ok".equals(outcome)?doc:null;
        }catch(Camera.LeftPlayback|InterruptedIOException stop){throw stop;}
        catch(Exception e){
            check();
            if(c.status==401||c.status==403||"Session lost".equals(c.stage)){
                c.stage="Session lost";throw new IOException();
            }
            if(c.status<400)throw e;
            outcome="HTTP "+c.status;
            return null;
        }finally{
            if(all)catalog=outcome;else active=outcome;
        }
    }
    boolean keepAlive()throws Exception{
        check();
        boolean answer=false;
        try{
            keep=Camera.safe(c.cmd("getstate&type=keep_alive"));
            if(c.denied(keep)){c.stage="Session lost";throw new IOException();}
            check();
            answer="ok".equals(keep)&&!c.shooting&&Signals.idle(c.model,c.mode,c.sd);
            return answer;
        }finally{eligible=answer;}
    }
    void inspect()throws Exception{
        stable();
        capability(c.capability);
        Element all=readMenu(true);
        Element present=readMenu(false);
        examine(all,present);
        idle();
        finished=true;
        keepAlive();
    }
    boolean canTry(){return finished&&rawSupport&&eligible&&!used&&same();}
    // No address, value or mode is taken from a camera menu. A tap on the
    // separate foreground confirmation is required for this single request.
    synchronized boolean tryOnce(boolean confirmed)throws Exception{
        if(!confirmed||!canTry())return false;
        used=true;
        stable();
        check();
        setup="no response";
        c.stage="Transfer setup";
        setup=Camera.safe(c.cmd("setsetting&type=raw_img_send&value=enable"));
        if(c.denied(setup))c.stage="Session lost";
        if(!"ok".equals(setup))return false;
        unverified=true;
        check();
        // Re-read capabilities as in the reference flow. Never reuse the prior
        // document or silently change the active transfer directory.
        String prior=c.model;
        c.capability=null;c.model="unknown";c.info();
        if(c.status==401||c.status==403)c.stage="Session lost";
        check();
        if(!prior.equalsIgnoreCase(c.model))throw new IOException();
        capability(c.capability);
        unverified=false;
        idle();
        return true;
    }
    String describe(){
        if(!finished)return "Check paused. Leave the camera in Playback and keep Stillport open.";
        if(!selection.equals("unknown"))return "Possible transfer size reported by the camera · "+selection+". Verify with a full JPEG.";
        if(options>0)return "The camera lists an Original option. Its current selection is unconfirmed.";
        if(controls>0||available>0||!names.isEmpty())return "A possible send setting is listed. The camera did not confirm the selected size.";
        return catalog.equals("ok")&&items>0?"No send-size control was identified in this camera menu.":"The camera did not expose its transfer menu on this connection.";
    }
    String summary(){
        return "Transfer settings • allmenu "+catalog+" ("+items+") • curmenu "+active+" • size candidates "+controls+
            " • original options "+options+" • enabled "+available+" • selection "+selection+" • transfer keys "+names+
            " • Playback preference "+playbackPreference+" • RAW delivery advertised "+rawSupport+
            " • transfer folders "+dirs+" • keep alive "+keep+" • RAW transfer setup "+setup;
    }
}
