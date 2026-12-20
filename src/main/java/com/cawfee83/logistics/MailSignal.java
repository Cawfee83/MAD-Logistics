package com.cawfee83.logistics;

final class MailSignal {
    static final int SLOTS=6, REQUESTS=4;
    static boolean lit(boolean outgoing,boolean requests){return outgoing||requests;}
    static boolean letter(boolean incoming){return incoming;}
}
