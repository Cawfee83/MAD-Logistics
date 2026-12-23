package com.cawfee83.logistics;

/** Run with Java 21 and -ea. No game launch or registry bootstrap needed. */
public final class BatchPolicyTest {
    public static void main(String[] args){
        for(int size:new int[]{1,16,64})for(int need=1;need<=1024;need++){
            assert BatchPolicy.minimum(size,need,false,0,2400)==Math.min(need,(size+1)/2);
            assert BatchPolicy.minimum(size,need,true,0,2400)==1;
            assert BatchPolicy.minimum(size,need,false,2400,2400)==1;
        }
        assert BatchPolicy.minimum(64,0,false,2400,2400)==0;
        assert BatchPolicy.minimum(16,1000,false,2399,2400)==8;
        assert BatchPolicy.better(256,64,400,32,64,4);
        assert BatchPolicy.better(16,16,4,64,64,400);
        assert !BatchPolicy.better(16,16,400,64,64,4);
    }
}
