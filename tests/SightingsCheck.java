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
        var route=board.coverage;
        assert route.reserve(7,1,0);
        assert !route.reserve(7,2,10);
        assert route.priority(7,10,400)<0;
        assert route.reserve(8,2,10);
        assert !board.claim(7,1,20);
        route.finish(7,1,30,true,400);
        assert route.priority(7,429,400)<0;
        assert route.priority(9,430,0)>route.priority(7,430,400);
        assert route.reserve(8,3,111);
        route.finish(8,2,120,true,400);
        assert !route.reserve(8,1,121);
        route.finish(8,3,122,false,0);
        assert route.reserve(8,1,123);
        route.finish(8,1,124,false,240);
        assert route.priority(8,363,0)<0;
        assert route.priority(7,430,0)>route.priority(8,430,0);
        route.forget(7);
        assert route.priority(7,430,0)>route.priority(8,430,400);
        route.retain(java.util.Set.of());
        assert route.priority(7,430,0)==route.priority(8,430,0);
        System.out.println("Shared patrol coverage, interruption, retry and fairness passed");
        System.out.println("Reports, leases, handoff, cancellation and distances passed");
    }
}
