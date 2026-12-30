package dev.stillport;

/** Per-link facts. A camera request is only evidence for this Bluetooth link.
 * Changing an app preference cannot change the camera's Auto Transfer setting. */
final class CardPass {
    private long until;
    boolean nativeRequest, checked, declined;
    boolean queued(long now){return now<until;}
    private boolean inspect;
    void request(long now){request(now,false);}
    void request(long now,boolean inspect){this.inspect=inspect;until=now+300_000;}
    boolean inspecting(long now){return inspect&&queued(now);}
    void clearRequest(){until=0;inspect=false;}
    void disconnect(){nativeRequest=checked=declined=false;}
    boolean canStartGallery(){return !nativeRequest&&!declined;}
    boolean canObserve(){return !checked&&!declined;}
    static boolean idle(Camera c)throws Exception{
        return c.registered&&!c.existing&&Recovery.ready(c)&&Recovery.idleTwice(c,1200);
    }
}
