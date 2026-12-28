package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Server thread only. Reservations are intentions, never inventory or delivery credit. */
final class Sharing {
    static boolean online(ServerLevel level,Warehouse.Record site){
        var pos=site.getBlockPos();
        return site.networked&&site.owner!=null&&site.built&&!site.isRemoved()
            &&level.isPositionEntityTicking(pos)&&level.getBlockEntity(pos)==site
            &&level.getBlockState(pos.below()).is(Blocks.REDSTONE_BLOCK);
    }
    static boolean link(ServerLevel level,Warehouse.Record home,Warehouse.Record peer){
        return online(level,home)&&online(level,peer)&&home.owner.equals(peer.owner)
            &&home.getBlockPos().distSqr(peer.getBlockPos())<=256*256;
    }
    record Pick(BlockPos home,BlockPos source,ItemStack stack,long until){}
    private final Map<SupplyBook.Order,Pick> pending=new WeakHashMap<>();
    private static boolean valid(ServerLevel level,Warehouse.Record site,SupplyBook.Order o,Pick pick){
        if(o.pick!=pick||o.runner<0||level.getGameTime()>=pick.until||!level.hasChunkAt(pick.home))return false;
        if(!(level.getBlockEntity(pick.home) instanceof Warehouse.Record home)||!home.crew.orders.contains(o))return false;
        return site==home||link(level,home,site);
    }
    int locked(ServerLevel level,Warehouse.Record site,SupplyBook.Order job,ItemStack item){
        pending.entrySet().removeIf(e->!valid(level,site,e.getKey(),e.getValue()));
        int n=site.crew.orders.reserved(job,item);
        for(var e:pending.entrySet()){
            var o=e.getKey();
            var pick=e.getValue();
            if(o==job||o.joined()&&site.getBlockPos().equals(pick.home))continue;
            if(ItemStack.isSameItemSameComponents(item,pick.stack))n+=pick.stack.getCount();
        }
        return n;
    }
    record Stock(Warehouse.Record site,List<ItemStack> stacks){
        int free(ServerLevel level,SupplyBook.Order job,ItemStack item){
            return Math.max(0,Cargo.count(stacks,item)-site.sharing.locked(level,site,job,item));
        }
    }
    static List<Stock> stock(ServerLevel level,Warehouse.Record home,SupplyBook.Order job){
        var result=new ArrayList<Stock>();
        for(var site:HallProtection.get(level).sources(level,home)){
            if(site!=home&&site.getBlockPos().equals(job.blocked)&&level.getGameTime()<job.retryPeer)continue;
            result.add(new Stock(site,Cargo.stock(level,site.hall())));
        }
        return result;
    }
    static int collect(ServerLevel level,Warehouse.Record home,SupplyBook.Order job,Cargo bag,Courier courier,
                       ItemStack want,int limit,int minimum,int slot){
        long now=level.getGameTime();
        if(job.pick!=null&&!ItemStack.isSameItemSameComponents(job.pick.stack,want))job.pick=null;
        if(job.pick==null){
            bag.resetPickup();
            int available=0;
            Pick first=null;
            for(var row:stock(level,home,job)){
                int n=row.free(level,job,want);
                if(n==0)continue;
                if(first==null)first=new Pick(home.getBlockPos(),row.site.getBlockPos(),
                    want.copyWithCount(Math.min(limit,n)),now+2400);
                available+=n;
                if(available>=minimum)break;
            }
            if(first==null||available<minimum||limit<minimum)return -1;
            job.pick=first;
            var source=(Warehouse.Record)level.getBlockEntity(first.source);
            source.sharing.pending.put(job,first);
        }
        var pick=job.pick;
        int result=-1;
        if(level.hasChunkAt(pick.source)&&level.getBlockEntity(pick.source) instanceof Warehouse.Record site
            &&site.sharing.pending.get(job)==pick&&valid(level,site,job,pick)){
            // A path to a deep shelf can terminate against the outside wall.
            // Enter through the clear landing used by board visits first.
            if(site!=home&&!site.hall().containsFloor(courier.blockPosition())
                &&!courier.walk(site.hall().at(6,0,2),courier.workSpeed(1.2)))return 0;
            int count=Math.min(limit,pick.stack.getCount());
            int locked=site.sharing.locked(level,site,job,want);
            if(locked>0)count=Math.min(count,Cargo.count(Cargo.stock(level,site.hall()),want)-locked);
            result=bag.pickup(home,site,level,courier,want,count,slot);
        }
        if(result!=0){
            if(result<0&&!pick.home.equals(pick.source)){
                job.blocked=pick.source;job.retryPeer=now+1200;
            }
            job.pick=null;
            bag.resetPickup();
        }
        return result;
    }
}
