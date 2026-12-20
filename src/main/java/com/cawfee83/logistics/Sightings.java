package com.cawfee83.logistics;

import java.util.*;

/** Per-dimension reports. A lease lets another courier recover abandoned work. */
final class Sightings {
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
