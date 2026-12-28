package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Cargo lives on the persistent warehouse, never on a disposable courier body. */
final class Cargo {
    // Keep every saved slot readable during a downgrade. Only new loads are capped.
    static final int MAX_SLOTS=18;
    final SimpleContainer pack=new SimpleContainer(MAX_SLOTS);
    static int capacity(int upgrades){
        return switch(upgrades){
            case 0 -> 4;
            case 1 -> 6;
            case 2 -> 9;
            case 3 -> 12;
            default -> MAX_SLOTS;
        };
    }
    int nextSlot(int upgrades){
        int limit=capacity(upgrades);
        for(int i=limit;i<MAX_SLOTS;i++)if(!pack.getItem(i).isEmpty())return -1;
        for(int i=0;i<limit;i++)if(pack.getItem(i).isEmpty())return i;
        return -1;
    }
    private BlockPos aisle;
    private long retry,recheck;
    private ChestVisits.Pair opening;
    private long depositAt;
    record Rack(BlockPos aisle,Container chest,ChestVisits.Pair pair){}
    static List<Rack> racks(ServerLevel level,Hall hall){
        var all=new ArrayList<Rack>();
        for(int rack=0;rack<8;rack++)for(int y=0;y<4;y++){
            var a=hall.chest(rack,y);
            var inward=hall.inward(rack);
            var b=a.relative(hall.rotation().rotate(Direction.SOUTH));
            var stance=hall.stance(rack);
            if(!level.hasChunkAt(a)||!level.hasChunkAt(b)||!level.hasChunkAt(stance)
                ||!level.hasChunkAt(a.relative(inward.getOpposite()))||!level.hasChunkAt(b.relative(inward.getOpposite()))
                ||!Hall.pair(level,a,b,inward)||!Hall.pair(level,b,a,inward))continue;
            if(level.getBlockEntity(a) instanceof ChestBlockEntity left
                &&level.getBlockEntity(b) instanceof ChestBlockEntity right
                &&left.getLootTable()==null&&right.getLootTable()==null){
                var pair=new ChestVisits.Pair(a,b);
                all.add(new Rack(stance,left,pair));
                all.add(new Rack(stance,right,pair));
            }
        }
        return all;
    }
    // Simulate on a private slot list before taking anything out of the world.
    static int reserve(List<ItemStack> slots,ItemStack item){
        int left=item.getCount();
        for(int pass=0;pass<2&&left>0;pass++)for(int i=0;i<slots.size()&&left>0;i++){
            var old=slots.get(i);
            if(old.isEmpty()!=(pass==1))continue;
            if(!old.isEmpty()&&!ItemStack.isSameItemSameComponents(old,item))continue;
            int count=Math.min(left,item.getMaxStackSize()-old.getCount());
            if(count<=0)continue;
            slots.set(i,item.copyWithCount(old.getCount()+count));
            left-=count;
        }
        return item.getCount()-left;
    }
    boolean pickup(Warehouse.Record home,Mailbox.Post post,ServerLevel level,Cargo[] crew){
        if(nextSlot(home.upgrades)<0||post.isRemoved()||level.getBlockEntity(post.getBlockPos())!=post)return false;
        var slots=new ArrayList<ItemStack>();
        for(var rack:racks(level,home.hall()))
            for(int i=0;i<rack.chest.getContainerSize();i++)slots.add(rack.chest.getItem(i));
        for(var other:crew)for(var item:other.pack.getItems())if(!item.isEmpty())reserve(slots,item);
        boolean collected=false;
        for(int i=0;i<post.out.getContainerSize();i++){
            int next=nextSlot(home.upgrades);
            if(next<0)break;
            var item=post.out.getItem(i);
            if(item.isEmpty()||post.seeds.claimed(level.getGameTime())&&post.seeds.matches(item))continue;
            // Leave a full export intact when only a few items would fit at home.
            // reserve replaces list entries and never mutates the original stacks.
            var trial=new ArrayList<>(slots);
            int count=reserve(trial,item);
            if(item.getCount()==item.getMaxStackSize()&&count<item.getCount())continue;
            slots=trial;
            if(count>0){pack.setItem(next,post.out.removeItem(i,count));collected=true;}
        }
        if(!collected)return false;
        aisle=null;opening=null;retry=0;
        home.setChanged();
        return true;
    }
    private record Move(Rack rack,int slot,int packSlot,int count){}
    private Move find(ServerLevel level,Hall hall){
        var options=racks(level,hall);
        for(int pass=0;pass<2;pass++)for(var rack:options){
            var box=rack.chest;
            for(int i=0;i<box.getContainerSize();i++){
                var old=box.getItem(i);
                if(old.isEmpty()!=(pass==1))continue;
                for(int j=0;j<pack.getContainerSize();j++){
                    var stack=pack.getItem(j);
                    if(stack.isEmpty()||!box.canPlaceItem(i,stack)
                        ||!old.isEmpty()&&!ItemStack.isSameItemSameComponents(old,stack))continue;
                    int count=Math.min(stack.getCount(),box.getMaxStackSize(stack)-old.getCount());
                    if(count>0)return new Move(rack,i,j,count);
                }
            }
        }
        return null;
    }
    private static Rack source(ServerLevel level,Hall hall,ItemStack want){
        for(var rack:racks(level,hall))for(int i=0;i<rack.chest.getContainerSize();i++){
            var stack=rack.chest.getItem(i);
            if(!stack.isEmpty()&&ItemStack.isSameItemSameComponents(stack,want))return rack;
        }
        return null;
    }
    // Read the racks once per plan. Ownership stays with the chests
    // until a courier is physically at the rack and fetch commits.
    static List<ItemStack> stock(ServerLevel level,Hall hall){
        var items=new ArrayList<ItemStack>();
        for(var rack:racks(level,hall))for(int i=0;i<rack.chest.getContainerSize();i++){
            var stack=rack.chest.getItem(i);
            if(!stack.isEmpty())items.add(stack);
        }
        return items;
    }
    static int count(List<ItemStack> items,ItemStack sample){
        int n=0;
        for(var stack:items)if(ItemStack.isSameItemSameComponents(stack,sample))n+=stack.getCount();
        return n;
    }
    static ItemStack choose(ServerLevel level,Hall hall,List<ItemStack> choices){
        var items=stock(level,hall);
        return choose(choices,s->1,new ArrayList<>(),s->count(items,s));
    }
    static ItemStack choose(List<ItemStack> choices,java.util.function.ToIntFunction<ItemStack> minimum,
            List<ItemStack> held,java.util.function.ToIntFunction<ItemStack> available){
        ItemStack best=ItemStack.EMPTY;
        int most=0;
        for(var option:choices){
            int load=Math.min(available.applyAsInt(option),option.getCount());
            if(load<minimum.applyAsInt(option)){if(load>0)held.add(option.copyWithCount(load));continue;}
            if(load==option.getCount())return option;
            if(load>most){best=option;most=load;}
        }
        return best;
    }
    static boolean stocked(ServerLevel level,Hall hall,ItemStack want){
        return source(level,hall,want)!=null;
    }
    // Recheck the source after walking and after the chest animation.
    int fetch(Warehouse.Record home,ServerLevel level,Courier c,ItemStack want,int limit){
        return fetchInto(home,level,c,want,limit,nextSlot(home.upgrades));
    }
    // Continue a split batch in the same owned slot after walking to another rack.
    int fetchInto(Warehouse.Record home,ServerLevel level,Courier c,ItemStack want,int limit,int slot){
        return pickup(home,home,level,c,want,limit,slot);
    }
    void resetPickup(){aisle=null;opening=null;retry=0;}
    int pickup(Warehouse.Record home,Warehouse.Record lender,ServerLevel level,Courier c,ItemStack want,int limit,int slot){
        if(slot<0||slot>=capacity(home.upgrades)||limit<=0)return -1;
        var existing=pack.getItem(slot);
        if(!existing.isEmpty()&&!ItemStack.isSameItemSameComponents(existing,want))return -1;
        limit=Math.min(limit,want.getMaxStackSize()-existing.getCount());
        if(limit<=0)return -1;
        long now=level.getGameTime();
        if(aisle!=null&&now<recheck&&!c.walk(aisle,c.workSpeed(1.2)))return 0;
        var rack=source(level,lender.hall(),want);
        if(rack==null){aisle=null;opening=null;return -1;}
        if(!ready(lender,level,c,rack,now))return 0;

        int count=0;
        for(var half:racks(level,lender.hall())){
            if(!half.pair.equals(rack.pair))continue;
            for(int i=0;i<half.chest.getContainerSize()&&count<limit;i++){
                var stack=half.chest.getItem(i);
                if(stack.isEmpty()||!ItemStack.isSameItemSameComponents(stack,want))continue;
                var removed=half.chest.removeItem(i,limit-count);
                if(removed.isEmpty())continue;
                if(pack.getItem(slot).isEmpty())pack.setItem(slot,removed);
                else pack.getItem(slot).grow(removed.getCount());
                count+=removed.getCount();
                half.chest.setChanged();
                home.setChanged();lender.setChanged();
            }
        }
        aisle=null;opening=null;retry=0;
        return count>0?1:-1;
    }
    private boolean ready(Warehouse.Record home,ServerLevel level,Courier c,Rack rack,long now){
        aisle=rack.aisle;
        recheck=now+60;
        if(!c.walk(aisle,c.workSpeed(1.2))){opening=null;return false;}
        var pair=rack.pair;
        var a=pair.a();var b=pair.b();
        c.getLookControl().setLookAt((a.getX()+b.getX()+1)*.5,a.getY()+.6,(a.getZ()+b.getZ()+1)*.5,60,40);
        home.crew.visits.touch(level,pair,c);
        if(!pair.equals(opening)){
            opening=pair;
            depositAt=now+c.workTicks(20);
        }
        if(now<depositAt)return false;
        return true;
    }
    int deliver(Warehouse.Record home,ServerLevel level,Courier c){
        long now=level.getGameTime();
        if(aisle!=null&&now<recheck&&!c.walk(aisle,c.workSpeed(1.2)))return 16;
        if(now<retry)return 17;
        // Resolve the actual chest again on arrival. A player may have filled or removed it.
        var move=find(level,home.hall());
        if(move==null){aisle=null;opening=null;retry=now+60;return 17;}
        if(!ready(home,level,c,move.rack,now))return 16;
        var box=move.rack.chest;
        var stack=pack.getItem(move.packSlot);
        box.setItem(move.slot,stack.copyWithCount(box.getItem(move.slot).getCount()+move.count));
        stack.shrink(move.count);
        box.setChanged();
        home.setChanged();
        if(pack.isEmpty())opening=null;
        aisle=null;
        return 16;
    }
    void save(CompoundTag tag,int i,HolderLookup.Provider provider){
        if(!pack.isEmpty())tag.put("CourierCargo"+i,ContainerHelper.saveAllItems(new CompoundTag(),pack.getItems(),provider));
    }
    void load(CompoundTag tag,int i,HolderLookup.Provider provider){
        pack.getItems().clear();
        ContainerHelper.loadAllItems(tag.getCompound("CourierCargo"+i),pack.getItems(),provider);
        aisle=null;opening=null;retry=0;
    }
}
