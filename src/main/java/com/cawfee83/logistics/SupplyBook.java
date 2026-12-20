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
        int messenger,runners,away;
        boolean departed(int i){return (away&(1<<i))!=0;}
        boolean has(int i){return (runners&(1<<i))!=0;}
        void release(int i){runners&=~(1<<i);away&=~(1<<i);}
        long retry,checkHelp;
        boolean roomForRunner(){
            // Do not split a single load. A second runner can join once the first
            // has finished packing and there is still deliverable work.
            return runners==0||Integer.bitCount(runners)==1&&away==runners;
        }
        Order(UUID id,BlockPos box,int slot,int messenger){
            this.id=id;this.box=box;this.slot=slot;this.messenger=messenger;
        }
        CompoundTag save(){
            var t=new CompoundTag();
            t.putUUID("Id",id);t.putLong("Box",box.asLong());t.putInt("Slot",slot);
            t.putInt("Messenger",messenger);t.putInt("Runner",runners==0?-1:Integer.numberOfTrailingZeros(runners));
            if(Integer.bitCount(runners)>1)t.putInt("Runners",runners);
            if(away!=0)t.putInt("Away",away);
            return t;
        }
    }
    private final ItemStack[] gatheringItem=new ItemStack[4];
    private final List<Order> orders=new ArrayList<>();
    void save(CompoundTag t){
        var list=new ListTag();
        for(var o:orders)list.add(o.save());
        t.put("SupplyOrders",list);
    }
    void load(CompoundTag t){
        orders.clear();Arrays.fill(gatheringItem,null);
        var list=t.getList("SupplyOrders",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size();i++){
            var row=list.getCompound(i);
            int slot=row.getInt("Slot");
            if(slot<0||slot>=MailSignal.REQUESTS||!row.hasUUID("Id"))continue;
            var o=new Order(row.getUUID("Id"),BlockPos.of(row.getLong("Box")),slot,row.getInt("Messenger"));
            int old=row.getInt("Runner");
            o.runners=row.contains("Runners")?row.getInt("Runners")&15:old>=0&&old<4?1<<old:0;
            o.away=row.getInt("Away")&o.runners;
            // Older saves allowed all four. Keep loaded departures first.
            // Released stations retain their physical cargo for normal storage.
            while(Integer.bitCount(o.runners)>2){
                int spare=o.runners&~o.away;
                o.release(Integer.numberOfTrailingZeros(spare==0?o.runners:spare));
            }
            orders.add(o);
        }
    }
    boolean contains(UUID id){return orders.stream().anyMatch(o->o.id.equals(id));}
    boolean collect(Warehouse.Record home,Mailbox.Post post,int station){
        boolean any=false;
        for(int i=0;i<MailSignal.REQUESTS;i++){
            if(!post.ready(i))continue;
            UUID id=UUID.randomUUID();
            orders.add(new Order(id,post.getBlockPos(),i,station));
            post.tickets[i]=id;post.owner[i]=home.getBlockPos();post.phase(i,1);
            any=true;
        }
        if(any){home.setChanged();post.refresh();}
        return any;
    }
    // The saved packs are the reservations. Recompute from actual stacks on the
    // server thread before each withdrawal, including after a walk or reload.
    private OrderNote balance(Warehouse.Record home,Mailbox.Post p,Order o,List<ItemStack> space){
        var left=p.notes[o.slot].snapshot();
        for(var other:orders)if(other.box.equals(o.box)&&other.id.equals(p.tickets[other.slot])){
            for(int i=0;i<home.crew.cargo.length;i++)if(other.has(i)){
                for(var stack:home.crew.cargo[i].pack.getItems())if(!stack.isEmpty()){
                    if(space!=null)Cargo.reserve(space,stack);
                    if(other==o)left.apply(stack,stack.getCount());
                }
            }
        }
        return left;
    }
    boolean recorded(){return orders.stream().anyMatch(o->o.messenger<0);}
    void describe(RequestList list,Warehouse.Record home,ServerLevel level){
        for(var o:orders){
            if(!level.hasChunkAt(o.box)){list.unavailable(o.box,o.slot);continue;}
            var p=post(level,o);
            if(p==null||p.notes[o.slot]==null)continue;
            var people=new StringJoiner(", ");
            for(int i=0;i<Shift.NAMES.length;i++)if(o.messenger==i||o.has(i))people.add(Shift.NAMES[i]);
            var left=p.notes[o.slot].snapshot();
            for(int i=0;i<home.crew.cargo.length;i++)if(o.has(i)){
                for(var stack:home.crew.cargo[i].pack.getItems())
                    if(!stack.isEmpty())left.apply(stack,stack.getCount());
            }
            list.add(p,o.slot,left,people.toString());
        }
    }
    void transit(Warehouse.Record home,Mailbox.Post p,int slot,int[] result){
        for(var o:orders)if(o.id.equals(p.tickets[slot])){
            var left=balance(home,p,o,null);
            for(int i=0;i<result.length;i++)result[i]=p.notes[slot].lines.get(i).remaining-left.lines.get(i).remaining;
            return;
        }
    }
    private static void status(Warehouse.Record home,Order o,Mailbox.Post p,int fallback){
        if(p==null||!o.id.equals(p.tickets[o.slot]))return;
        int state=o.runners==0?fallback:5;
        for(int j=0;j<home.crew.cargo.length;j++)if(o.has(j)&&!home.crew.cargo[j].pack.isEmpty())state=6;
        p.phase(o.slot,state);
    }
    private record Plan(ItemStack sample,int failure){}
    private Plan plan(Warehouse.Record home,ServerLevel level,Mailbox.Post p,Order o,ItemStack selected){
        var space=new ArrayList<>(p.in.getItems());
        var left=balance(home,p,o,space);
        if(selected!=null){
            int limit=Math.min(left.wanted(selected),selected.getMaxStackSize());
            if(limit>0){
                int room=Cargo.reserve(space,selected.copyWithCount(limit));
                if(room>0)return new Plan(selected.copyWithCount(room),3);
            }
            return new Plan(ItemStack.EMPTY,2);
        }
        var options=new ArrayList<ItemStack>();
        for(var line:left.lines)if(line.remaining>0)for(int k=0;k<line.options.size();k++){
            var item=line.options.get(k);
            var want=item.copyWithCount(Math.min(line.need(k),item.getMaxStackSize()));
            int room=Cargo.reserve(new ArrayList<>(space),want);
            if(room>0)options.add(item.copyWithCount(room));
        }
        if(options.isEmpty())return new Plan(ItemStack.EMPTY,left.done()?2:4);
        return new Plan(Cargo.choose(level,home.hall(),options),3);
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
            order.release(i);
        }
    }
    // Zero lets the normal crew routine run, including returning any cancelled cargo.
    int tick(Warehouse.Record home,ServerLevel level,int i,Courier c,int action,List<Mailbox.Post> sites,Sightings board,int[] budget){
        if(orders.isEmpty()){c.patrol.stopWriting(c,home.hall(),i,level.getGameTime());return 0;}
        var bag=home.crew.cargo[i];
        long now=level.getGameTime();
        Order job=null;
        boolean letters=false;
        for(var o:orders){
            if(o.messenger==i)letters=true;
            if(o.has(i))job=o;
        }
        if(letters){
            boolean occupied=false;
            for(var other:home.crew.workers)if(other!=null&&other!=c&&other.isAlive()&&other.writing())occupied=true;
            int visit=c.patrol.record(c,home.hall(),i,board,budget,occupied);
            if(visit!=0)return visit;
            for(var o:orders)if(o.messenger==i){
                o.messenger=-1;
                var box=post(level,o);
                if(box!=null)box.phase(o.slot,2);
            }
            home.setChanged();
            RequestBoard.refresh(level,home);
        }else c.patrol.stopWriting(c,home.hall(),i,now);
        Plan plan=null;
        if(job==null){
            if(action!=3||!bag.pack.isEmpty())return 0;
            boolean away=!c.patrol.availableForOrder();
            if(away&&!c.patrol.canAssist())return 0;
            for(var o:orders){
                if(o.messenger>=0||now<o.retry||!o.roomForRunner())continue;
                if(away&&(o.runners==0||now<o.checkHelp))continue;
                var p=post(level,o);
                if(p==null||!sites.contains(p)||!level.isPositionEntityTicking(o.box))continue;
                // A patroller only hears a call for an active order. Check actual
                // rack stock and unreserved inbox room before interrupting patrol.
                if(away)o.checkHelp=now+40;
                plan=plan(home,level,p,o,null);
                if(plan.sample.isEmpty()){status(home,o,p,plan.failure);o.retry=now+80;continue;}
                gatheringItem[i]=null;c.endIdle();o.runners|=1<<i;job=o;status(home,o,p,5);home.setChanged();break;
            }
            if(job==null)return 0;
        }
        var p=post(level,job);
        if(action!=3||p==null||!sites.contains(p)||!level.isPositionEntityTicking(job.box)){
            job.release(i);status(home,job,p,2);home.setChanged();
            c.patrol.abortSupply(c,home.hall(),i,now);
            return 0;
        }
        if(bag.pack.isEmpty()&&!c.patrol.availableForOrder()){
            if(c.patrol.recall(c,home.hall(),i,board,budget))return 22;
            plan=null; // stock, reservations and room can change on the run home
        }
        if(!job.departed(i)&&bag.pack.getItem(1).isEmpty()){
            if(plan==null)plan=plan(home,level,p,job,gatheringItem[i]);
            var want=plan.sample;
            int result=want.isEmpty()?-1:bag.fetch(home,level,c,want,want.getCount());
            gatheringItem[i]=result==0?want:null;
            if(result==0)return 20;
            if(bag.pack.isEmpty()){
                job.release(i);job.retry=now+80;status(home,job,p,plan.failure);home.setChanged();return 0;
            }
            status(home,job,p,6);
            if(result>0)return 20;
        }
        if(!job.departed(i)){job.away|=1<<i;home.setChanged();}
        int arrival=c.patrol.supply(c,job.box,now,budget);
        if(arrival==0)return 21;
        if(arrival>0){
            var note=p.notes[job.slot];
            for(var stack:bag.pack.getItems())if(!stack.isEmpty()){
                int count=Math.min(stack.getCount(),note.wanted(stack));
                if(count<=0)continue;
                int moved=count-p.in.addItem(stack.copyWithCount(count)).getCount();
                if(moved>0){
                    note.apply(stack,moved);
                    stack.shrink(moved);
                    p.setChanged();home.setChanged();
                }
            }
            if(note.done()){p.edit(job.slot,ItemStack.EMPTY);orders.remove(job);}
        }
        job.release(i);job.retry=now+20;
        status(home,job,p,arrival>0&&!bag.pack.isEmpty()?4:2);
        home.setChanged();
        c.patrol.abortSupply(c,home.hall(),i,now);
        return 14;
    }
}
