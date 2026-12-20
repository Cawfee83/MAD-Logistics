package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Paper orders refer to a specific posting, never merely to an item or an address. */
final class SupplyBook {
    static final String[] LABEL={"Awaiting pickup","Collected","At warehouse","Waiting for stock","Incoming full","Gathering supplies","On the way"};
    private static final class Order {
        final UUID id;
        final BlockPos box;
        final int slot;
        int messenger,runner=-1;
        long retry;
        Order(UUID id,BlockPos box,int slot,int messenger){
            this.id=id;this.box=box;this.slot=slot;this.messenger=messenger;
        }
        CompoundTag save(){
            var t=new CompoundTag();
            t.putUUID("Id",id);t.putLong("Box",box.asLong());t.putInt("Slot",slot);
            t.putInt("Messenger",messenger);t.putInt("Runner",runner);
            return t;
        }
    }
    private final List<Order> orders=new ArrayList<>();
    void save(CompoundTag t){
        var list=new ListTag();
        for(var o:orders)list.add(o.save());
        t.put("SupplyOrders",list);
    }
    void load(CompoundTag t){
        orders.clear();
        var list=t.getList("SupplyOrders",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size();i++){
            var row=list.getCompound(i);
            int slot=row.getInt("Slot");
            if(slot<0||slot>=MailSignal.REQUESTS||!row.hasUUID("Id"))continue;
            var o=new Order(row.getUUID("Id"),BlockPos.of(row.getLong("Box")),slot,row.getInt("Messenger"));
            o.runner=row.getInt("Runner");
            orders.add(o);
        }
    }
    boolean contains(UUID id){return orders.stream().anyMatch(o->o.id.equals(id));}
    boolean collect(Warehouse.Record home,Mailbox.Post post,int station){
        boolean any=false;
        for(int i=0;i<MailSignal.REQUESTS;i++){
            if(post.requests.getItem(i).isEmpty()||post.tickets[i]!=null)continue;
            UUID id=UUID.randomUUID();
            orders.add(new Order(id,post.getBlockPos(),i,station));
            post.tickets[i]=id;post.owner[i]=home.getBlockPos();post.phase(i,1);
            any=true;
        }
        if(any){home.setChanged();post.refresh();}
        return any;
    }
    private static int room(Mailbox.Post post,ItemStack item){
        return Cargo.reserve(new ArrayList<>(post.in.getItems()),item);
    }
    private static void waitFor(Warehouse.Record home,Order o,Mailbox.Post post,long now,int state){
        o.runner=-1;o.retry=now+100;
        if(post!=null&&o.id.equals(post.tickets[o.slot]))post.phase(o.slot,state);
        home.setChanged();
    }
    private static Mailbox.Post post(ServerLevel level,Order o){
        return level.hasChunkAt(o.box)&&level.getBlockEntity(o.box) instanceof Mailbox.Post p
            &&!p.isRemoved()&&o.id.equals(p.tickets[o.slot])?p:null;
    }
    void prune(Warehouse.Record home,ServerLevel level){
        if(orders.removeIf(o->level.hasChunkAt(o.box)&&post(level,o)==null))home.setChanged();
    }
    void retire(int i){
        for(var order:orders){
            if(order.messenger==i)order.messenger=-1;
            if(order.runner==i)order.runner=-1;
        }
    }
    private boolean assigned(BlockPos box){
        for(var o:orders)if(o.runner>=0&&o.box.equals(box))return true;
        return false;
    }
    // Zero lets the normal crew routine run, including returning any cancelled cargo.
    int tick(Warehouse.Record home,ServerLevel level,int i,Courier c,int action,List<Mailbox.Post> sites,Sightings board,int[] budget){
        if(orders.isEmpty())return 0;
        var bag=home.crew.cargo[i];
        long now=level.getGameTime();
        Order job=null;
        boolean letters=false;
        for(var o:orders){
            if(o.messenger==i)letters=true;
            if(o.runner==i)job=o;
        }
        if(letters){
            if(c.patrol.recall(c,home.hall(),i,board,budget))return 19;
            for(var o:orders)if(o.messenger==i){
                o.messenger=-1;
                var box=post(level,o);
                if(box!=null)box.phase(o.slot,2);
            }
            home.setChanged();
        }
        if(job==null){
            if(action!=3||!bag.pack.isEmpty()||!c.patrol.availableForOrder())return 0;
            for(var o:orders){
                if(o.messenger>=0||o.runner>=0||now<o.retry||assigned(o.box))continue;
                var p=post(level,o);
                if(p==null||!sites.contains(p)||!level.isPositionEntityTicking(o.box))continue;
                if(p.workerSlot==o.slot&&!p.alternatives.isEmpty()){
                    // The paper carries alternatives. Only the warehouse consults its shelves.
                    var choice=Cargo.choose(level,home.hall(),p.alternatives);
                    if(choice.isEmpty()){waitFor(home,o,p,now,3);continue;}
                    p.requests.setItem(o.slot,choice.copy());
                    p.alternatives=List.of();
                    p.setChanged();
                }
                var want=p.requests.getItem(o.slot);
                if(room(p,want)==0){waitFor(home,o,p,now,4);continue;}
                if(!Cargo.stocked(level,home.hall(),want)){waitFor(home,o,p,now,3);continue;}
                c.endIdle();o.runner=i;job=o;p.phase(o.slot,5);home.setChanged();break;
            }
            if(job==null)return 0;
        }
        var p=post(level,job);
        if(action!=3||p==null||!sites.contains(p)||!level.isPositionEntityTicking(job.box)){
            waitFor(home,job,p,now,2);
            c.patrol.abortSupply(c,home.hall(),i,now);
            return 0;
        }
        var want=p.requests.getItem(job.slot);
        if(bag.pack.isEmpty()){
            int amount=room(p,want);
            if(amount==0){waitFor(home,job,p,now,4);return 0;}
            int result=bag.fetch(home,level,c,want,amount);
            if(result<0){waitFor(home,job,p,now,3);return 0;}
            if(result==0)return 20;
            p.phase(job.slot,6);
        }
        var stack=bag.pack.getItem(0);
        int arrival=c.patrol.supply(c,job.box,now,budget);
        if(arrival==0)return 21;
        if(arrival>0&&ItemStack.isSameItemSameComponents(stack,want)){
            int count=Math.min(stack.getCount(),want.getCount());
            var leftover=p.in.addItem(stack.copyWithCount(count));
            int moved=count-leftover.getCount();
            if(moved>0){
                stack.shrink(moved);
                var remaining=want.copyWithCount(want.getCount()-moved);
                if(remaining.isEmpty()){
                    p.edit(job.slot,ItemStack.EMPTY);
                    orders.remove(job);
                }else p.requests.setItem(job.slot,remaining);
            }
        }
        waitFor(home,job,p,now,arrival>0&&!bag.pack.isEmpty()?4:2);
        c.patrol.abortSupply(c,home.hall(),i,now);
        return 14;
    }
}
