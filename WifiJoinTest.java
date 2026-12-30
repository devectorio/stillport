package dev.stillport;

import java.util.Arrays;

final class WifiJoinTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static final String NAME="Fixture",A="10:00:00:00:00:0a",B="10:00:00:00:00:0b";
    static void channels(String state,int once,int cap,int...expected){
        check(Arrays.equals(QuickJoin.channels(NAME,state,once,cap),expected));
    }
    public static void main(String[] args){
        String one=NAME+"\n"+A+"\n1";
        String old=NAME+"\n"+A+"\n2";
        check(QuickJoin.approved(NAME,one).isEmpty());
        check(QuickJoin.approved(NAME,old).equals(A));
        String updated=QuickJoin.learned(NAME,A,one,2437);
        check(QuickJoin.approved(NAME,updated).equals(A));
        channels(updated,0,5,2437);
        updated=QuickJoin.learned(NAME,A.toUpperCase(),updated,2412);
        updated=QuickJoin.learned(NAME,A,updated,2437);
        updated=QuickJoin.learned(NAME,A,updated,2462);
        updated=QuickJoin.learned(NAME,A,updated,-1);
        channels(updated,0,5,2462,2437,2412);
        channels(updated,0,1,2462);
        channels(updated,0,0);
        channels(updated,0,-1);
        channels(old,0,5);
        channels(old,2412,5,2412);
        channels(old,0,11,2412,2417,2422,2427,2432,2437,2442,2447,2452,2457,2462);
        channels(old,5180,3);
        channels(QuickJoin.learned(NAME,A,updated,2442),0,5,2442,2462,2437);
        String changed=QuickJoin.learned(NAME,B,updated,2427);
        channels(changed,0,5,2427);
        check(QuickJoin.approved(NAME,changed).isEmpty());
        check(QuickJoin.approved(NAME,QuickJoin.learned(NAME,B,changed,2427)).equals(B));
        check(QuickJoin.approved("Other",updated).isEmpty());
        for(String invalid:new String[]{old+"\n5180",old+"\n0000",old+"\n2463",old+"\n1,2",old+"\n2412,2412,2412,2437",old+"\n2412\n",NAME+"\n01:11:22:33:44:55\n2",""}){
            check(QuickJoin.approved(NAME,invalid).isEmpty());
            channels(invalid,0,5);
        }
        System.out.println("PASS legacy, encrypted-record channel history, frequency caps, changed access point and malformed values");
        check(QuickJoin.guard(false)==1500);
        check(QuickJoin.guard(true)==0);
        check(!QuickJoin.recent(25001,1)&&QuickJoin.recent(25000,1));
        check(!QuickJoin.recent(9000,9001)&&!QuickJoin.recent(2000,0));
        check(QuickJoin.window(true,true)==6000&&QuickJoin.window(false,true)==12000);
        for(int n=0;n<32;n++)check(QuickJoin.allowFallback((n&1)!=0,(n&2)!=0,(n&4)!=0,(n&8)!=0,(n&16)!=0)==(n==3));
        System.out.println("PASS only an ACK or camera queue signal skips AP startup, refusal blocks retries");
        int oldWait=1500+12000,newWait=QuickJoin.guard(false)+QuickJoin.window(true,true);
        check(newWait==7500&&oldWait-newWait==6000);
        System.out.println("PASS unanswered warm reconnect fallback budget "+oldWait+" -> "+newWait+" ms before radio time");
    }
}
