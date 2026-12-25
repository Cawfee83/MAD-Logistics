package com.cawfee83.logistics;

/** Run with Java 21 and -ea. No game launch or registry bootstrap needed. */
public final class BatchPolicyTest {
    public static void main(String[] args){
        assert BatchPolicy.quantity(64,1,false)==32;
        assert BatchPolicy.quantity(16,1,false)==8;
        assert BatchPolicy.fit(64,1,31,false)==0;
        assert BatchPolicy.fit(64,1,32,false)==32;
        assert BatchPolicy.fit(64,65,64,false)==33;
        assert BatchPolicy.fit(64,100,90,false)==68;
        assert BatchPolicy.fit(64,1,1,true)==1;
        assert BatchPolicy.fit(64,0,64,false)==0;
        assert BatchPolicy.worthStop(32,64,48);
        assert !BatchPolicy.worthStop(32,64,49);
        assert BatchPolicy.worthStop(64,64,100);
        assert BatchPolicy.worthStop(1,1,100);
        for(int size:new int[]{1,16,64})for(int need=1;need<=1024;need++){
            int target=BatchPolicy.target(size,need,false);
            assert target==(size+1)/2;
            int quantity=BatchPolicy.quantity(size,need,false);
            assert quantity==Math.max(need,target);
            assert BatchPolicy.quantity(size,need,true)==need;
            int left=quantity;
            while(left>0){
                int load=BatchPolicy.portion(size,left,false);
                assert load>=target&&load<=size&&load<=left;
                left-=load;
            }
            assert BatchPolicy.target(size,need,true)==1;
            assert BatchPolicy.priority(true,target,target,false)>BatchPolicy.priority(false,need,target,false);
            if(target>1){
                assert BatchPolicy.priority(true,target-1,target,false)==0;
                assert BatchPolicy.priority(true,target-1,target,true)<BatchPolicy.priority(false,target,target,true);
            }
        }
        assert !BatchPolicy.allowSmall(false,2399,2400);
        assert !BatchPolicy.allowSmall(false,2400,2400);
        assert !BatchPolicy.allowSmall(false,Long.MAX_VALUE,2400);
        assert BatchPolicy.allowSmall(true,0,2400);
        assert BatchPolicy.target(64,0,false)==0;
        assert BatchPolicy.target(16,1000,false)==8;
        assert BatchPolicy.priority(true,2,32,true)>BatchPolicy.priority(false,10,32,true);
        assert BatchPolicy.priority(false,128,32,true)>BatchPolicy.priority(true,2,32,true);
        assert BatchPolicy.better(256,64,400,32,64,4);
        assert BatchPolicy.better(16,16,4,64,64,400);
        assert !BatchPolicy.better(16,16,400,64,64,4);
    }
}
