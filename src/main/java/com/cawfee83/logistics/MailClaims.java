package com.cawfee83.logistics;

import java.util.*;

/** Existing boxes get first choice. Resolve equal distances by stable position key. */
final class MailClaims {
    record Option(long site, double distance, String label) {}
    static Map<Long,Long> resolve(Map<Long,Long> old, Map<Long,List<Option>> choices) {
        var next=new HashMap<Long,Long>();
        var taken=new HashSet<Long>();
        // Absent entries are unloaded boxes or boxes waiting for their controller chunk.
        old.forEach((box,site)->{if(!choices.containsKey(box)){next.put(box,site);taken.add(site);}});
        var order=new ArrayList<>(choices.keySet());
        order.sort(Comparator.<Long,Boolean>comparing(box->!old.containsKey(box)).thenComparingLong(Long::longValue));
        // Keep valid owners ahead of other owners considering a move.
        var held=new HashSet<Long>();
        for(long box:order)for(var option:choices.get(box))
            if(Objects.equals(old.get(box),option.site()))held.add(option.site());
        for(long box:order){
            held.remove(old.get(box));
            choices.get(box).stream().filter(o->!taken.contains(o.site())&&!held.contains(o.site()))
                .min(Comparator.comparingDouble(Option::distance).thenComparingLong(Option::site))
                .ifPresent(o->{taken.add(o.site()); next.put(box,o.site());});
        }
        return next;
    }
}
