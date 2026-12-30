package dev.stillport;

import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;

/** The TZ300 may expose only one pending original at a time. */
final class RollingTest {
    static void require(boolean ok){if(!ok)throw new AssertionError();}
    static class Scene implements ShotQueue.Store {
        final Trial camera;
        final Camera client;
        final ShotQueue queue=new ShotQueue();
        final Set<String> saved=new LinkedHashSet<>();
        int interrupt,hide,removed;
        Scene(int count)throws Exception{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(144,96,BufferedImage.TYPE_INT_RGB),"jpg",bytes);
            camera=new Trial(bytes.toByteArray());
            camera.shootingFixture=true;camera.rolling=count;camera.chunked=true;
            client=new Camera("192.168.54.1",camera);
            client.connect("test");client.info();
            queue.directory=ShotQueue.directory(client.capability);
        }
        public boolean published(Camera.Photo p){return saved.contains(p.identity())&&saved.size()!=hide;}
        public boolean removed(Camera.Photo p){return camera.gets+1==removed;}
        public void publish(Camera.Photo p)throws Exception{
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            client.download(p,out,(k,total)->{});
            require(Arrays.equals(camera.image,out.toByteArray()));
            require(saved.add(p.identity()));
            if(saved.size()==interrupt)queue.sequence++;
        }
        void run()throws Exception{queue.receive(client,this,queue.sequence);}
        void failed()throws Exception{
            try{run();throw new AssertionError("False completion");}
            catch(IOException expected){require(camera.receipts==0);}
        }
    }
    public static void main(String[] args)throws Exception{
        Scene s=new Scene(7);
        for(int i=0;i<3;i++){
            try{s.run();break;}catch(IOException failure){
                if(i==2)System.out.println("Reproduction after 3 attempts: "+s.saved.size()+" saved of 7, "+s.camera.receipts+" receipts");
            }
        }
        require(s.saved.size()==7&&s.camera.gets==7&&s.camera.receipts==0&&s.queue.localOnly&&s.camera.plays==0);
        require(s.camera.pages==8);
        System.out.println("PASS 7 rotating originals in one event, 8 listings, no false receipt and no mode change");
        s=new Scene(27);s.run();
        require(s.saved.size()==12&&s.queue.more&&s.camera.receipts==0);
        s.run();require(s.saved.size()==24&&s.queue.more&&s.camera.receipts==0);
        s.run();require(s.saved.size()==27&&!s.queue.more&&s.camera.receipts==0);
        System.out.println("PASS 27 originals across three bounded turns with no duplicate starts");
        s=new Scene(7);s.camera.holdLast=true;s.run();
        require(s.saved.size()==7&&s.camera.gets==7&&s.camera.receipts==1);
        s=new Scene(7);s.interrupt=3;s.run();
        require(s.saved.size()==3&&s.camera.receipts==0);
        s.run();require(s.saved.size()==7&&s.camera.gets==7&&s.camera.receipts==0);
        s=new Scene(7);s.hide=2;s.failed();require(s.camera.gets==2);
        s=new Scene(7);s.removed=3;s.run();require(s.camera.gets==2&&s.queue.leftOff==1&&s.camera.receipts==0);
        s=new Scene(7);s.camera.cycle=true;s.failed();require(s.camera.gets==2);
        s=new Scene(7);s.camera.queueCount="2";s.failed();require(s.camera.gets==1);
        s=new Scene(7);s.camera.partial=true;s.failed();require(s.saved.isEmpty());
        s=new Scene(7);s.camera.queueResult="err_reject";s.failed();require(s.camera.gets==0);
        System.out.println("PASS stable final receipt, superseded event, uncommitted copy, deletion hold, cycles, conflict, truncation, rejection");
    }
}
