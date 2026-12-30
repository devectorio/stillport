package dev.stillport;
class Test {
 public static void main(String[] args)throws Exception{
    java.awt.image.BufferedImage bitmap=new java.awt.image.BufferedImage(256,192,java.awt.image.BufferedImage.TYPE_INT_RGB);
    java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
    javax.imageio.ImageIO.write(bitmap,"jpeg",bytes);
    byte[] image=bytes.toByteArray();
    javax.imageio.ImageWriter writer=javax.imageio.ImageIO.getImageWritersByFormatName("jpeg").next();
    javax.imageio.ImageWriteParam options=writer.getDefaultWriteParam();
    options.setProgressiveMode(javax.imageio.ImageWriteParam.MODE_DEFAULT);
    java.io.ByteArrayOutputStream progressive=new java.io.ByteArrayOutputStream();
    try(javax.imageio.stream.ImageOutputStream data=javax.imageio.ImageIO.createImageOutputStream(progressive)){
        writer.setOutput(data);writer.write(null,new javax.imageio.IIOImage(bitmap,null,null),options);
    }
    writer.dispose();
    for(byte[] jpeg:new byte[][]{image,progressive.toByteArray()}){
        Jpeg frame=new Jpeg();
        byte[] one=new byte[1];
        for(byte x:jpeg){one[0]=x;frame.accept(one,1);}
        frame.finish(jpeg.length,jpeg.length);Trial.require(frame.width==256&&frame.height==192&&frame.eoi==jpeg.length-2);
        for(int len:new int[]{1,5,50,jpeg.length-80,jpeg.length-2,jpeg.length-1}){
            try{Jpeg bad=new Jpeg();bad.accept(jpeg,len);bad.finish(len,len);throw new AssertionError();}catch(java.io.IOException expected){}
        }
    }
    byte[] corrupt=image.clone();corrupt[4]=0;corrupt[5]=1;
    try{new Jpeg().accept(corrupt,corrupt.length);throw new AssertionError();}catch(java.io.IOException expected){}
    System.out.println("PASS baseline and progressive, one-byte blocks, truncated segments and scans, corrupt length");
    Trial.run(image);
    Trial guard=new Trial(image);
    Camera idle=new Camera("192.168.54.1",guard);idle.connect("test");idle.info();
    for(String m:new String[]{"rec","unknown"}){
        idle.mode=m;Trial.require(!Recovery.idleTwice(idle,0));
    }
    idle.mode="play";idle.shooting=true;Trial.require(!Recovery.idleTwice(idle,0));
    idle.shooting=false;idle.sd="on";Trial.require(!Recovery.idleTwice(idle,0)&&guard.pages==0);
    idle.sd="off";Trial.require(Recovery.idleTwice(idle,0));
    idle.passiveImport=true;
    for(String m:new String[]{"rec","unknown","play"}){
        idle.mode=m;idle.sd=m.equals("play")?"on":"off";
        try{idle.list(false,true);throw new AssertionError();}catch(Camera.LeftPlayback ok){}
    }
    idle.sd="off";idle.shooting=true;
    try{idle.list(false,true);throw new AssertionError();}catch(Camera.LeftPlayback ok){}
    idle.shooting=false;guard.authorized=false;
    try{idle.list(false,true);throw new AssertionError();}catch(Camera.LeftPlayback ok){}
    Trial.require(guard.pages==0&&guard.plays==0&&guard.contentReads==0);
    guard.authorized=true;Trial.require(Recovery.ready(idle)&&Recovery.idleTwice(idle,0));
    guard.faults=1;guard.faultBody=guard.faultBody.replace("501","701").replace("Action Failed","No such object");
    Trial.require(idle.list(false,true).size()==1&&guard.plays==1&&guard.pages==2&&guard.order.contains("SSSPSCB"));
    try{idle.list(false,true);throw new AssertionError();}catch(Camera.LeftPlayback ok){}
    idle.mode="rec";
    try{idle.list(false,true);throw new AssertionError();}catch(Camera.LeftPlayback ok){}
    Trial.require(guard.plays==1);
    System.out.println("PASS unknown, recording, active shoot, SD busy, denied final probe, idle-only initialization once, postcheck, 701 retry and return to shooting");
    System.out.println("PASS chunked JPEG with nested thumbnail and extra EOI in trailer, missing outer EOI rejected, direct playback order");
    for(boolean denied:new boolean[]{true,false}){
        Trial mock=new Trial(image);mock.authorized=true;mock.faults=5;
        if(denied)mock.faultBody=mock.faultBody.replace("501","606").replace("Action Failed","SECRET FIRST.JPG");
        Camera c=new Camera("192.168.54.1",mock);c.existing=true;c.connect("test");
        try{c.list(false,false);throw new AssertionError();}catch(Camera.BrowseFailure expected){}
        Trial.require(mock.pages==(denied?1:2)&&!c.listingReport().contains("SECRET")&&mock.requests==0&&mock.plays==0);
    }
    Trial stuck=new Trial(image);
    stuck.faults=99;stuck.metadataFault=true;
    stuck.faultBody=stuck.faultBody.replace("501","701").replace("Action Failed","No such object");
    Camera session=new Camera("192.168.54.1",stuck);
    session.connect("test");
    try{session.list(false,false);throw new AssertionError();}catch(Camera.BrowseFailure expected){}
    Trial.require(stuck.pages==4&&stuck.metadata==1&&stuck.contentReads==4&&stuck.requests==1&&stuck.plays==0);
    Trial.require(session.listingReport().contains("UPnP 701")&&session.rootSummary.contains("UPnP 701"));
    System.out.println("PASS transient 701 to full JPEG, persistent 701 bounded, metadata availability, camera busy then ready, CGI 88 vs DLNA 1");
    System.out.println("PASS identical 0.1 Browse payload, transient and persistent SOAP 500, 606 stop, redaction, failed-index refresh, download retry");
    System.out.println("PASS delayed registration, session header, rejection stop, existing session, heartbeat, original filtering, truncated file rejection, malformed page rejection, reconnect, identical bytes and stable identity");
 }
}
