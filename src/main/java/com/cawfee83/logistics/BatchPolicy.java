package com.cawfee83.logistics;

/** Thresholds apply to physical units after converting alternative credits.
 * Never inflate a shortage to meet a threshold. */
final class BatchPolicy {
    static final long WAIT=2400; // two minutes of server ticks
    static int minimum(int stack,int need,boolean exact,long now,long deadline){
        if(need<=0)return 0;
        return exact||now>=deadline?1:Math.min(need,(stack+1)/2);
    }
    static boolean better(int units,int stack,double distance,int best,int bestStack,double bestDistance){
        // Compare useful loads in stacks, then prefer the shorter trip.
        long difference=(long)units*bestStack-(long)best*stack;
        return difference>0||difference==0&&distance<bestDistance;
    }
}
