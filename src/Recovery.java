package dev.stillport;

import java.net.*;
import java.io.*;
import java.util.*;

final class Recovery {
    static boolean network(Exception e,Camera c){
        if(!(e instanceof IOException))return false;
        if(c.stage.equals("Session lost"))return !c.denied(c.state);
        if(c.stage.equals("Download request"))return c.downloadStatus==0||c.downloadStatus>=500;
        return c.stage.equals("Read response")||c.stage.equals("Validate original")&&"incomplete body".equals(c.issue);
    }
    static String reason(Exception e){
        StringBuilder out=new StringBuilder(e.getClass().getSimpleName());
        Throwable cause=e;
        for(int i=0;i<5&&cause!=null;i++,cause=cause.getCause()){
            String msg=String.valueOf(cause.getMessage()).toUpperCase(Locale.ROOT);
            for(String code:new String[]{"ECONNRESET","ECONNABORTED","ECONNREFUSED","ETIMEDOUT","EPIPE","ENETUNREACH","ENETDOWN","EHOSTDOWN","EHOSTUNREACH","EACCES","EPERM","ENOSPC","ENONET","EBADF","EADDRNOTAVAIL","SOCKET CLOSED","BROKEN PIPE","CONNECTION RESET","TIMEOUT"})
                if(msg.contains(code))return out+" • "+code;
        }
        return out.toString();
    }
    static void delay(Camera c,long ms)throws Exception{
        for(long n=0;n<ms;n+=200){c.check();Thread.sleep(Math.min(200,ms-n));}
        c.check();
    }
    static boolean ready(Camera c)throws Exception{
        c.stage="Session check";
        c.state=Camera.safe(c.cmd("getstate"));c.lastState=System.nanoTime();
        if(c.denied(c.state)){c.stage="Session lost";return false;}
        return !c.shooting&&"ok".equals(c.state)&&"play".equalsIgnoreCase(c.mode)&&"off".equals(c.sd);
    }
    static boolean idleTwice(Camera c,long interval)throws Exception{
        if(!c.registered||!"ok".equals(c.state)||c.shooting||!Signals.idle(c.model,c.mode,c.sd))return false;
        delay(c,interval);
        boolean idle=ready(c);
        if(c.denied(c.state))throw new IOException();
        return idle&&Signals.idle(c.model,c.mode,c.sd);
    }
    static int refresh(Camera c,List<Camera.Photo> queue,int start)throws Exception{
        c.items=c.raw=c.jpeg=0;c.recoveryStep=0;c.pageSize=25;c.busyPolls=0;
        c.metadataTried=false;c.browseTrace="";
        Map<String,Camera.Photo> fresh=new HashMap<>();
        for(Camera.Photo p:c.list(true,false))fresh.put(p.identity(),p);
        int moved=0;
        for(int i=start;i<queue.size();i++){
            Camera.Photo old=queue.get(i),now=fresh.get(old.identity());
            if(now==null||!now.kind.equals(old.kind))return -1;
            if(now.index!=old.index)moved++;
            old.index=now.index;old.url=now.url;
        }
        c.refreshResult="identity match • "+moved+" moved";
        return moved;
    }
}
