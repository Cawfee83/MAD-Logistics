package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Optional worker bridge. Resolve the live assignment again at every handoff. */
public final class WorkerMail {
    private WorkerMail(){}
    private static Mailbox.Post find(BlockEntity worker){
        if(worker.isRemoved()||!(worker.getLevel() instanceof ServerLevel level)
            ||level.getBlockEntity(worker.getBlockPos())!=worker)return null;
        return MailDirectory.get(level).assigned(worker.getBlockPos());
    }
    public static BlockPos locate(BlockEntity worker){
        var post=find(worker);
        return post==null?null:post.getBlockPos();
    }
    /** Visit the assigned inbox only. Preview and commit run on the server thread. */
    public static List<ItemStack> incoming(BlockEntity worker,BlockPos address,boolean take){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address))return List.of();
        return contents(p.in,take);
    }
    static List<ItemStack> contents(net.minecraft.world.SimpleContainer box,boolean take){
        if(box.isEmpty())return List.of();
        var goods=new ArrayList<ItemStack>();
        for(int i=0;i<box.getContainerSize();i++){
            var stack=box.getItem(i);
            if(!stack.isEmpty())goods.add(take?box.removeItem(i,stack.getCount()):stack.copy());
        }
        return goods;
    }
    public static ItemStack receive(BlockEntity worker,BlockPos address,List<ItemStack> accepted,boolean take){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address))return ItemStack.EMPTY;
        for(int i=0;i<p.in.getContainerSize();i++){
            var stack=p.in.getItem(i);
            if(stack.isEmpty())continue;
            for(var item:accepted)if(ItemStack.isSameItemSameComponents(stack,item))
                return take?p.in.removeItem(i,stack.getCount()):stack.copy();
        }
        return ItemStack.EMPTY;
    }
    public static boolean request(BlockEntity worker,BlockPos address,List<ItemStack> choices,boolean post){
        if(choices.isEmpty())return false;
        int[] values=new int[choices.size()];
        Arrays.fill(values,1);
        return requestOrder(worker,address,"legacy",choices.getFirst().getCount(),choices,values,new int[values.length],post);
    }
    /** Exact shopping list: all lines required, quantities independent of stack sizes. */
    public static boolean requestList(BlockEntity worker,BlockPos address,String key,
            List<ItemStack> items,int[] quantities,boolean post){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address)||key.isBlank()||items.isEmpty()
            ||items.size()!=quantities.length||items.getFirst().isEmpty()||quantities[0]<=0)return false;
        int slot=-1;
        for(int i=0;i<p.notes.length;i++){
            if(p.notes[i]==null){if(slot<0)slot=i;}
            else if(p.notes[i].key.equals(key))return false;
        }
        if(slot<0)return false;
        var note=new OrderNote(key,quantities[0],List.of(items.getFirst()),new int[]{1},new int[]{0});
        for(int j=1;j<items.size();j++)if(!note.add(items.get(j),quantities[j]))return false;
        if(post)p.write(slot,note);
        return true;
    }
    /** A stable need key identifies one of four independent notes, not an item variant. */
    public static boolean requestOrder(BlockEntity worker,BlockPos address,String key,int total,
            List<ItemStack> choices,int[] values,int[] keep,boolean post){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address)||key.isBlank()||total<=0||choices.isEmpty()
            ||choices.size()!=values.length||values.length!=keep.length)return false;
        for(int i=0;i<values.length;i++)if(values[i]<=0||keep[i]<0||choices.get(i).isEmpty())return false;
        int slot=-1;
        for(int i=0;i<p.notes.length;i++){
            var old=p.notes[i];
            if(old==null){if(slot<0)slot=i;continue;}
            if(old.key.equals(key)||old.key.equals("legacy")&&key.equals("compost")){
                boolean changed=!key.equals(old.key)||old.options.size()!=choices.size();
                for(var x:choices)if(old.index(x)<0)changed=true;
                if(!MailSignal.revise(p.phases[i],old.remaining,changed?0:total,false,false))return false;
                slot=i;break;
            }
        }
        if(slot<0)return false;
        if(post)p.write(slot,new OrderNote(key,total,choices,values,keep));
        return true;
    }
    /** Invalidate the ticket just like manual cancellation. The warehouse releases
     * both runners and returns packed goods. No inbox or player paper is touched. */
    public static void restrictCompost(BlockEntity worker,Set<?> allowed){
        var p=find(worker);
        if(p==null)return;
        for(int i=0;i<p.notes.length;i++){
            var old=p.notes[i];
            if(old==null||!(old.key.equals("compost")||old.key.equals("legacy")))continue;
            boolean changed=false;
            for(var option:old.options)if(!allowed.contains(option.getItem())){changed=true;break;}
            if(!changed)continue;
            var kept=new ArrayList<ItemStack>();
            int[] values=new int[old.options.size()],keep=new int[values.length];
            for(int j=0;j<values.length;j++){
                var sample=old.options.get(j);
                if(!allowed.contains(sample.getItem()))continue;
                values[kept.size()]=old.value[j];
                keep[kept.size()]=old.keep[j];
                kept.add(sample);
            }
            int size=kept.size();
            if(size==0||old.done()){p.write(i,null);continue;}
            var revised=new OrderNote(old.key,old.total,kept,
                Arrays.copyOf(values,size),Arrays.copyOf(keep,size));
            revised.remaining=old.remaining;
            revised.revision=old.revision+1;
            p.write(i,revised);
        }
    }
    public static boolean waiting(BlockEntity worker){
        var p=find(worker);
        if(p!=null)for(var n:p.notes)if(n!=null&&!n.key.isEmpty())return true;
        return false;
    }
    public static int send(BlockEntity worker,BlockPos address,ItemStack offer,boolean put){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address)||offer.isEmpty())return 0;
        if(!put)return Cargo.reserve(new ArrayList<>(p.out.getItems()),offer);
        return offer.getCount()-p.out.addItem(offer.copy()).getCount();
    }
}
