package com.cawfee83.logistics;

/** Local coordinates within a door block, following Farming's WorkerDoors.guide. */
record DoorLane(double x,double z) {
    static DoorLane aim(boolean alongX,int from,int to,double x,double z,double lo,double hi){
        if(from==0||to==0||Integer.signum(from)==Integer.signum(to))return null;
        if(hi<=lo||hi-lo>.30)return null;
        int travel=Integer.signum(to);
        double along=((alongX?x:z)-.5)*travel;
        if(along>=.85||along< -1.25)return null;
        double lane=lo<.5?(hi+1)*.5:lo*.5;
        double lateral=alongX?z:x;
        boolean aligning=along<-.38&&Math.abs(lateral-lane)>.09;
        double forward=.5+travel*(aligning?Math.min(along,-.65):.85);
        return alongX?new DoorLane(forward,lane):new DoorLane(lane,forward);
    }
}
