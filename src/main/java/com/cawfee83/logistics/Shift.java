package com.cawfee83.logistics;

/** Station state shared by recruitment, scheduling and the controller screen. */
final class Shift {
    static final String[] NAMES={"Pip","Hazel","Jasper","Clover"};
    static final String[] STATUS={"Empty hook","Off duty","Collecting pack","Awaiting work","Returning pack","Relaxing","Sleeping","Recalled","Station area unloaded","Heading to bed","Village patrol","Visiting","Running to mail","Inspecting mail","Returning home","Walking home","Storing goods","Make room in rack chests","Carrying goods","Returning requests","Getting supplies","Delivering supplies","Returning to help","Writing request board",
        "Restore the pack hook","Pack already on hook","Courier could not spawn","Clear courier spawn space","Clear space beside bed","Bed occupied or missing","Power the warehouse"};
    static final int NO_HOOK=24,PACK_CONFLICT=25,CREATE_FAILED=26,SPAWN_BLOCKED=27,BED_EXIT=28,BED_UNAVAILABLE=29,NO_POWER=30;
    static final int SPOTS=2*4*2*3; // sides, bays, rack columns, walking lanes
    static int laneX(int spot){return spot<SPOTS/2?2+spot%3:11-spot%3;}
    static int pauseTicks(int roll){return 20*(6+roll);}
    static boolean onMattress(double dx,double height,double dz){
        return height>=0.5&&height<=0.625&&dx*dx+dz*dz<=2.25*2.25;
    }
    static boolean arrived(double dx,double dy,double dz){
        return Math.abs(dy)<0.5 && dx*dx+dz*dz<=0.8*0.8;
    }
    static boolean finalStep(double dx,double dy,double dz){
        return Math.abs(dy)<0.5 && dx*dx+dz*dz<=1.6*1.6 && !arrived(dx,dy,dz);
    }
    static boolean snack(int ticks,int id){return Math.floorMod(ticks+id*37,360)<80;}
    static int stage(long time){
        long t=Math.floorMod(time,24000L);
        return t<12200?0:t<15000?1:2;
    }
    static int next(long time,boolean powered,boolean recalled,boolean hanging,boolean wearing){
        if(!hanging&&!wearing)return 0;
        int stage=stage(time);
        if(stage==0&&powered&&!recalled)return wearing?3:2;
        if(wearing)return 4;
        if(stage==2)return 9;
        if(recalled)return 7;
        return stage==1?5:1;
    }
    static int bit(int i){return 1<<i;}
}
