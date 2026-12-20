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
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address)||choices.isEmpty()||p.workerSlot>=0)return false;
        int free=-1;
        for(int i=0;i<p.requests.getContainerSize();i++){
            var request=p.requests.getItem(i);
            if(request.isEmpty()){if(free<0)free=i;continue;}
            for(var item:choices)if(ItemStack.isSameItemSameComponents(request,item))return false;
        }
        if(free<0)return false;
        if(post){
            p.edit(free,choices.getFirst().copy());
            p.workerSlot=free;
            p.alternatives=choices.stream().map(ItemStack::copy).toList();
            p.setChanged();
        }
        return true;
    }
    public static boolean waiting(BlockEntity worker){
        var p=find(worker);
        return p!=null&&p.workerSlot>=0;
    }
    public static int send(BlockEntity worker,BlockPos address,ItemStack offer,boolean put){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address)||offer.isEmpty())return 0;
        if(!put)return Cargo.reserve(new ArrayList<>(p.out.getItems()),offer);
        return offer.getCount()-p.out.addItem(offer.copy()).getCount();
    }
}
