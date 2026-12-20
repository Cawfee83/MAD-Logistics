package com.cawfee83.logistics;

final class MailSignal {
    static final int SLOTS=6, REQUESTS=4;
    static boolean lit(boolean outgoing,boolean requests){return outgoing||requests;}
    // A worker can replace an idle note, never one being collected, packed or delivered.
    static boolean revise(int phase,int remaining,int desired,boolean locked,boolean alternatives){
        if(phase!=0&&phase!=2&&phase!=3)return false;
        return desired>remaining||desired==0||(phase==3&&locked&&alternatives);
    }
    static int units(int left,int value,int keep){
        return left<=0?0:(int)Math.min(Integer.MAX_VALUE,(long)keep+Math.ceilDiv(left,value));
    }
    static int credit(int left,int count,int value,int keep){
        return (int)Math.min(left,(long)Math.max(0,count-keep)*value);
    }
    static boolean letter(boolean incoming){return incoming;}
}
