package com.cawfee83.logistics;

public class StrollCheck {
    public static void main(String[] args){
        assert !Stroll.canStep(64,65,true);
        assert Stroll.canStep(66,65,true);
        assert Stroll.canStep(65,65,true);
        assert Stroll.canStep(64,65,false);
        assert Stroll.speed(false)==.68&&Stroll.speed(true)==1.28;
        assert Stroll.space(256,81,36,49);
        assert !Stroll.space(255,81,36,49);
        assert !Stroll.space(256,80,36,49);
        assert !Stroll.space(256,81,35,49);
        assert !Stroll.space(256,81,36,48);
        assert !Stroll.space(257*257,81,36,49);
        // A single workplace 13 blocks away must offer multiple turns and visible signals.
        int visible=0, distant=0;
        for(int x=-30;x<=30;x++)for(int z=-30;z<=30;z++){
            int radius=x*x+z*z,home=(x+13)*(x+13)+z*z;
            if(radius<81||radius>900||!Stroll.space(home,home,radius,100))continue;
            if(Sightings.visible(radius))visible++;
            if(home>=32*32)distant++;
        }
        assert visible>0&&distant>0;
        System.out.println("Patrol speed, spacing, sight range and distant stops passed");
    }
}
