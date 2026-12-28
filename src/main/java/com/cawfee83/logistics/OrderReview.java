package com.cawfee83.logistics;

import com.cawfee83.mad_core.logistics.WorkerDemand;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Reads a live inbox without removing goods. The budget is shared across all rows on a paper. */
final class OrderReview {
    private final List<ItemStack> goods;
    private final WorkerDemand.Inbox budget;
    // One live budget per supply across every slot and merged board line.
    private final java.util.Map<Object,Integer> remaining=new java.util.HashMap<>();
    OrderReview(List<ItemStack> goods){
        this.goods=goods;
        budget=new WorkerDemand.Inbox(goods.size());
    }

    int apply(int live,List<ItemStack> options,int[] values,int[] keep){
        int left=Math.max(0,live);
        for(int slot=0;slot<goods.size()&&left>0;slot++){
            var stack=goods.get(slot);
            if(stack.isEmpty())continue;
            for(int k=0;k<options.size();k++){
                if(!ItemStack.isSameItemSameComponents(options.get(k),stack))continue;
                int used=budget.take(slot,stack.getCount(),WorkerDemand.units(left,values[k],keep[k]));
                left-=WorkerDemand.credit(left,used,values[k],keep[k]);
                keep[k]=Math.max(0,keep[k]-used);
                break;
            }
        }
        return left;
    }

    /** Negative deficits deliberately leave a row alone for older, partial worker adapters. */
    OrderNote reduce(OrderNote old,String key,boolean drafting,ToIntFunction<Item> deficit,ToIntFunction<Item> reserve){
        remaining.clear();
        return reduceNext(old,key,drafting,deficit,reserve);
    }
    /** Only use for consecutive slots of one live worker snapshot. */
    OrderNote reduceNext(OrderNote old,String key,boolean drafting,ToIntFunction<Item> deficit,ToIntFunction<Item> reserve){
        if(old==null||!WorkerDemand.owns(old.key,key,drafting))return old;
        OrderNote next=null;
        for(var line:old.lines){
            if(line.remaining==0)continue;
            int live=deficit.applyAsInt(line.options.getFirst().getItem());
            int left=line.remaining;
            int[] keep=line.keep.clone();
            if(live>=0){
                if(reserve!=null)for(int k=0;k<keep.length;k++)
                    keep[k]=WorkerDemand.remaining(line.keep[k],reserve.applyAsInt(line.options.get(k).getItem()),false);
                Object group=switch(key){
                    case "compost","legacy","pig_feed","chicken_feed" -> key;
                    default -> line.options.getFirst().getItem();
                };
                var available=remaining.get(group);
                int need=available==null?apply(live,line.options,line.value,keep):available;
                remaining.put(group,Math.max(0,need-left));
                left=WorkerDemand.remaining(left,need,false);
                // Without a fresh reserve snapshot avoid repeatedly spending the same inbox on Keep.
                if(reserve==null)keep=line.keep;
            }
            if(left==0)continue;
            var row=new OrderNote(next==null?key:"",line.total-line.remaining+left,line.options,line.value,keep);
            row.remaining=left;
            if(next==null)next=row;else next.lines.add(row);
        }
        return next;
    }
}
