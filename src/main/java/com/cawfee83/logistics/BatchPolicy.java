package com.cawfee83.logistics;

/** Apply after converting alternatives to physical items. The paper keeps
 * its actual deficit so a fulfilled or cancelled need stays closed. */
final class BatchPolicy {
    static final long WAIT=2400; // two minutes of server ticks
    static int target(int stack,int need,boolean exact){
        return need<=0?0:exact?1:Math.max(1,(stack+1)/2);
    }
    static int quantity(int stack,int need,boolean exact){
        return Math.max(need,target(stack,need,exact));
    }
    // Split 65 items as 33 + 32 instead of 64 followed by another 32.
    static int portion(int stack,int need,boolean exact){
        int n=quantity(stack,need,exact);
        int floor=target(stack,need,exact);
        if(n>stack&&n-stack<floor&&n>=2*floor)return n-floor;
        return Math.min(stack,n);
    }
    static int fit(int stack,int need,int room,boolean exact){
        int floor=target(stack,need,exact);
        int count=Math.min(room,quantity(stack,need,exact));
        if(count<floor)return 0;
        if(count<need&&need-count<floor&&need>=2*floor)return need-floor;
        return count;
    }
    // One physical stack. Sources are ordered warehouse first, then largest surplus.
    static int[] combine(int stack,int need,int room,int... available){
        int limit=Math.min(stack,room);
        int total=0;
        for(int n:available)total+=Math.min(limit-total,Math.max(0,n));
        int remaining=fit(stack,need,total,false);
        if(remaining<=0)return new int[0];
        int[] shares=new int[available.length];
        for(int i=0;i<shares.length;i++){
            shares[i]=Math.min(remaining,Math.max(0,available[i]));
            remaining-=shares[i];
        }
        return shares;
    }
    static boolean allowSmall(boolean manual,long now,long deadline){
        return manual;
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
