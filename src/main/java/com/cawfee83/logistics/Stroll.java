package com.cawfee83.logistics;

/** Outdoor patrol choices are independent of mailbox contents. */
final class Stroll {
    static boolean canStep(int fromY,int toY,boolean supplies){
        return !supplies||toY<=fromY;
    }
    static double speed(boolean active){return active?1.28:.68;}
    static boolean space(double fromHome,double fromHere,double fromPost,double fromCrew){
        return Sightings.inRange(fromHome)&&fromHome>=16*16&&fromHere>=9*9
            &&fromPost>=6*6&&fromCrew>=7*7;
    }
}
