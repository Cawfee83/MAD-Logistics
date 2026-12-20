package com.cawfee83.logistics;

final class MailSignal {
    static final int SLOTS=6, REQUESTS=4;
    static boolean lit(boolean outgoing,boolean requests){return outgoing||requests;}
    // A worker can replace an idle note, never one being collected, packed or delivered.
    static boolean revise(int phase,int remaining,int desired,boolean locked,boolean alternatives){
        if(phase!=0&&phase!=2&&phase!=3)return false;
        return desired>remaining||desired==0||(phase==3&&locked&&alternatives);
    }
    static boolean letter(boolean incoming){return incoming;}
}
