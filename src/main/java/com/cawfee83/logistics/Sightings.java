package com.cawfee83.logistics;

import java.util.*;

/** Per-dimension reports. A lease lets another courier recover abandoned work. */
final class Sightings {
    // Shared by all warehouses in this dimension. Independent of mail reports.
    final Coverage coverage=new Coverage();
    static final class Coverage {
        private static final class Stop {
            long seen=-1,failed=-1,until;
            int owner;
        }
        private final Map<Long,Stop> stops=new HashMap<>();
        void forget(long box){stops.remove(box);}
        void retain(Set<Long> assigned){stops.keySet().retainAll(assigned);}
        long priority(long box,long now,int jitter){
            var s=stops.get(box);
            if(s!=null&&now<s.until)return -1;
            if(s==null||Math.max(s.seen,s.failed)<0)return now+401+jitter;
            return now-Math.max(s.seen,s.failed)+jitter;
        }
        boolean reserve(long box,int courier,long now){
            var s=stops.computeIfAbsent(box,k->new Stop());
            if(now<s.until&&s.owner!=courier)return false;
            s.owner=courier;
            s.until=now+100;
            return true;
        }
        void finish(long box,int courier,long now,boolean visible,int delay){
            var s=stops.get(box);
            if(s==null||s.owner!=courier)return;
            if(visible)s.seen=now;
            else if(delay>0)s.failed=now;
            s.owner=-1;
            s.until=now+delay;
        }
    }

    private static final class Report {
        int owner;
        long expires;
    }
    private final Map<Long,Report> reports=new LinkedHashMap<>();
    void spot(long box){reports.computeIfAbsent(box,k->new Report());}
    boolean reported(long box){return reports.containsKey(box);}
    void clear(long box){reports.remove(box);}
    boolean claim(long box,int courier,long now){
        var report=reports.get(box);
        if(report==null||now<report.expires&&report.owner!=courier)return false;
        report.owner=courier;
        report.expires=now+80;
        return true;
    }
    void defer(long box,int courier,long until){
        var report=reports.get(box);
        if(report!=null&&report.owner==courier){report.owner=-1;report.expires=until;}
    }
    static boolean inRange(double squared){return squared<=256*256;}
    static boolean visible(double squared){return squared<=20*20;}
}
