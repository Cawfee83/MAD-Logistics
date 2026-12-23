package com.cawfee83.logistics;

/** Thresholds apply to physical units after converting alternative credits.
 * Never inflate a shortage to meet a threshold. */
final class BatchPolicy {
    static final long WAIT=2400; // two minutes of server ticks
    // A deadline unlocks the last two choices. It never lowers the
    // threshold used for comparing a rack with a better supplier.
    static int target(int stack,int need,boolean tool){
        if(need<=0)return 0;
        return tool?1:Math.min(need,(stack+1)/2);
    }
    static boolean allowSmall(boolean manual,long now,long deadline){
        return manual||now>=deadline;
    }
    static int priority(boolean rack,int units,int target,boolean allowSmall){
        if(units<=0||target<=0)return 0;
        if(units>=target)return rack?4:3;
        return allowSmall?(rack?2:1):0;
    }
    static boolean worthStop(int units,int stack,double extraBlocks){
        return units>=stack||extraBlocks<=48;
    }
    static boolean better(int units,int stack,double distance,int best,int bestStack,double bestDistance){
        // Compare useful loads in stacks, then prefer the shorter trip.
        long difference=(long)units*bestStack-(long)best*stack;
        return difference>0||difference==0&&distance<bestDistance;
    }
}
