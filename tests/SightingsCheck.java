package com.cawfee83.logistics;

public class SightingsCheck {
    public static void main(String[] args){
        var board=new Sightings();
        assert !board.claim(5,1,0);
        board.spot(5);
        assert board.claim(5,1,0);
        board.spot(5);
        assert !board.claim(5,2,10);
        board.spot(6);
        assert board.claim(6,2,10);
        assert board.claim(5,1,70);
        assert !board.claim(5,3,90);
        board.defer(5,2,90);
        assert !board.claim(5,3,100);
        board.defer(5,1,200);
        assert !board.claim(5,3,199);
        assert board.claim(5,3,200);
        assert board.claim(6,4,200);
        board.clear(5);
        assert !board.reported(5)&&!board.claim(5,3,210);
        board.spot(5);
        assert board.claim(5,2,220);
        assert Sightings.inRange(256*256)&&!Sightings.inRange(256*256+1);
        assert Sightings.visible(400)&&!Sightings.visible(401);
        System.out.println("Reports, leases, handoff, cancellation and distances passed");
    }
}
