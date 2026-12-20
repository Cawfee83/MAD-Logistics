package com.cawfee83.logistics;

import java.util.LinkedHashMap;

/** Local, transient queue. Missing couriers lose their place after half a second. */
final class MailboxLine {
    private final LinkedHashMap<Integer,Long> arrivals=new LinkedHashMap<>();
    int join(int id,long now){
        arrivals.values().removeIf(last->now-last>10);
        arrivals.put(id,now);
        int rank=0;
        for(int other:arrivals.keySet()){
            if(other==id)break;
            rank++;
        }
        return rank;
    }
}
