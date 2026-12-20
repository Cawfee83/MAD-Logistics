package com.cawfee83.logistics;

public class DoorLaneCheck {
    public static void main(String[] args){
        for(boolean x:new boolean[]{false,true})for(int dir:new int[]{-1,1})for(boolean left:new boolean[]{false,true}){
            double lo=left?0:13./16,hi=lo+3./16;
            double approach=.5-dir*.9,edge=left?.3:.7;
            var setup=DoorLane.aim(x,-dir,dir,x?approach:edge,x?edge:approach,lo,hi);
            double lane=x?setup.z():setup.x();
            assert (x?setup.x():setup.z())==approach;
            assert lane-.3>0&&lane+.3<1;
            assert left?lane-.3>hi:lane+.3<lo;
            for(double depth:new double[]{-.9,-.3,0,.6}){
                double at=.5+dir*depth;
                var aim=DoorLane.aim(x,-dir,dir,x?at:lane,x?lane:at,lo,hi);
                assert (x?aim.z():aim.x())==lane;
                assert ((x?aim.x():aim.z())-.5)*dir>.8;
            }
            assert DoorLane.aim(x,0,dir,.5,.5,lo,hi)==null;
            assert DoorLane.aim(x,dir,dir,.5,.5,lo,hi)==null;
            assert DoorLane.aim(x,-dir,dir,.5,.5,0,1)==null;
            assert DoorLane.aim(x,-dir,dir,.5+dir,.5+dir,lo,hi)==null;
        }
        System.out.println("Door approaches, both hinges, exits and sideways paths passed");
    }
}
