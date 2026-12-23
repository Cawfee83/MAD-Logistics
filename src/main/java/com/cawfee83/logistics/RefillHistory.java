package com.cawfee83.logistics;

import java.util.ArrayList;
import net.minecraft.world.item.ItemStack;

/** Per binding, transient. Learn completed small lines, never scans or partial drops. */
final class RefillHistory {
    private static final long WINDOW=12000;
    private record Run(String key,ItemStack primary,ItemStack supplied,long first,long last,int hits){
        boolean matches(String need,ItemStack target){
            return key.equals(need)&&ItemStack.isSameItemSameComponents(primary,target);
        }
    }
    private final ArrayList<Run> runs=new ArrayList<>();
    void clear(){runs.clear();}
    static int extra(int stack,int units,int hits){
        if(units<=0||units>4||hits<2||stack<=1)return 0;
        int cap=Math.min(4,stack/8);
        return Math.max(0,Math.min(cap-units,hits-1));
    }
    private static OrderNote eligible(OrderNote note,ItemStack item){
        if(note.key.isBlank()||note.key.equals("legacy")||item.isEmpty()||item.getMaxStackSize()<=1)return null;
        for(var line:note.lines){
            int index=line.index(item);
            if(index<0)continue;
            if(line.value[index]!=1||line.keep[index]!=0||line.remaining!=line.total||line.total>4)return null;
            for(var option:line.options)if(option.getMaxStackSize()==1)return null;
            return line;
        }
        return null;
    }
    private Run find(String key,ItemStack target,long now){
        runs.removeIf(r->now<r.last||now-r.first>WINDOW);
        for(var r:runs)if(r.matches(key,target))return r;
        return null;
    }
    int bonus(OrderNote note,ItemStack item,long now){
        var line=eligible(note,item);
        if(line==null)return 0;
        var r=find(note.key,line.options.getFirst(),now);
        if(r==null||!ItemStack.isSameItemSameComponents(r.supplied,item))return 0;
        return extra(item.getMaxStackSize(),line.remaining,r.hits);
    }
    void delivered(OrderNote note,ItemStack item,int moved,long now){
        var line=eligible(note,item);
        if(line==null||moved<line.remaining)return;
        var target=line.options.getFirst();
        var prior=find(note.key,target,now);
        boolean repeat=prior!=null&&ItemStack.isSameItemSameComponents(prior.supplied,item);
        if(prior!=null)runs.remove(prior);
        if(runs.size()>=32)runs.removeFirst();
        runs.add(new Run(note.key,target.copyWithCount(1),item.copyWithCount(1),
            repeat?prior.first:now,now,repeat?Math.min(4,prior.hits+1):1));
    }
}
