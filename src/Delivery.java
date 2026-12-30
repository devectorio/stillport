package dev.stillport;

/** Keep the preference keys used by older versions. All modes require originals. */
enum Delivery {
    PLAYBACK(true,false),
    LIVE(false,true),
    MANUAL(false,false);

    final boolean automatic,live;
    Delivery(boolean timed,boolean nativeTransfers){
        automatic=timed; live=nativeTransfers;
    }
    static Delivery of(boolean automatic,boolean live){
        return live?LIVE:automatic?PLAYBACK:MANUAL;
    }
}
