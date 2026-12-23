package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Paper orders refer to a specific posting, never merely to an item or an address. */
final class SupplyBook {
    static final String[] LABEL={"Awaiting pickup","Collected","At warehouse","Waiting for stock","Incoming full","Gathering supplies","On the way","Taking letter","Waiting for supplier","Collecting supplies"};
    private static final class Order {
        final UUID id;
        final BlockPos box;
        final int slot;
        int messenger,runner=-1,slots;
        boolean packed;
        boolean has(int i){return runner==i;}
        boolean owns(int slot){return (slots&(1<<slot))!=0;}
        void release(int i){
            if(!has(i))return;
            runner=-1;packed=false;slots=0;
        }
        long retry,partialAt;
        BlockPos source;
        int visiting=-1;
        boolean posted;
        long nextSupplier;
        Order(UUID id,BlockPos box,int slot,int messenger){
            this.id=id;this.box=box;this.slot=slot;this.messenger=messenger;
        }
        CompoundTag save(){
            var t=new CompoundTag();
            t.putUUID("Id",id);t.putLong("Box",box.asLong());t.putInt("Slot",slot);
            t.putLong("PartialAt",partialAt);
            t.putInt("Messenger",messenger);t.putInt("Runner",runner);
            if(runner>=0){
                t.putInt("CargoSlots",slots);
                if(packed)t.putInt("Away",1<<runner);
            }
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
            o.partialAt=row.getLong("PartialAt");
            int old=row.getInt("Runner");
            int runners=row.contains("Runners")?row.getInt("Runners")&15:old>=0&&old<4?1<<old:0;
            int away=row.getInt("Away")&runners;
            if(runners!=0){
                // Old trips used a whole pack per ticket. Keep one runner and let
                // any former helper put their physical goods back on the racks.
                o.runner=Integer.numberOfTrailingZeros(away!=0?away:runners);
                o.packed=away!=0;
                o.slots=row.contains("CargoSlots")?row.getInt("CargoSlots")&((1<<Cargo.MAX_SLOTS)-1):-1;
            }
            orders.add(o);
        }
    }
    void restoreSlots(Cargo[] crew){
        int[] used=new int[crew.length];
        for(var o:orders)if(o.runner>=0){
            int i=o.runner;
            int loaded=0;
            for(int k=0;k<Cargo.MAX_SLOTS;k++)if(!crew[i].pack.getItem(k).isEmpty())loaded|=1<<k;
            o.slots&=loaded&~used[i];
            used[i]|=o.slots;
            // Unposted supplier claims are transient and have no cargo.
            if(o.slots==0)o.release(i);
        }
    }
    boolean contains(UUID id){return orders.stream().anyMatch(o->o.id.equals(id));}
    boolean collect(Warehouse.Record home,Mailbox.Post post,int station){
        boolean any=false;
        for(int i=0;i<MailSignal.REQUESTS;i++){
            if(!post.ready(i))continue;
            UUID id=UUID.randomUUID();
            var order=new Order(id,post.getBlockPos(),i,station);
            order.partialAt=home.getLevel().getGameTime()+BatchPolicy.WAIT;
            orders.add(order);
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
            if(other.runner<0)continue;
            var pack=home.crew.cargo[other.runner].pack;
            for(int k=0;k<Cargo.MAX_SLOTS;k++)if(other.owns(k)){
                var stack=pack.getItem(k);
                if(stack.isEmpty())continue;
                if(space!=null)Cargo.reserve(space,stack);
                if(other==o)left.apply(stack,stack.getCount());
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
            var left=balance(home,p,o,null);
            Mailbox.Post source=null;
            if(o.source!=null&&level.hasChunkAt(o.source)&&level.getBlockEntity(o.source) instanceof Mailbox.Post src
                &&src.seeds.owns(o.id,level.getGameTime()))source=src;
            list.add(p,o.slot,left,people.toString(),source);
        }
    }
    void transit(Warehouse.Record home,Mailbox.Post p,int slot,int[] result){
        for(var o:orders)if(o.id.equals(p.tickets[slot])){
            var left=balance(home,p,o,null);
            for(int i=0;i<result.length;i++)result[i]=p.notes[slot].lines.get(i).remaining-left.lines.get(i).remaining;
            return;
        }
    }
    private static void status(Order o,Mailbox.Post p,int fallback){
        if(p==null||!o.id.equals(p.tickets[o.slot]))return;
        int state=o.runner<0?fallback:o.slots==0?5:6;
        p.phase(o.slot,state);
    }
    private record Plan(ItemStack sample,int failure,ItemStack fallback){
        Plan(ItemStack sample,int failure){this(sample,failure,ItemStack.EMPTY);}
    }
    private static int target(OrderNote left,ItemStack item){
        return BatchPolicy.target(item.getMaxStackSize(),left.wanted(item),
            !left.key.isBlank()&&left.exact(item));
    }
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
        // Defer small rack loads until every eligible supplier has been
        // considered. Already-loaded couriers can still top up their packs.
        var held=new ArrayList<ItemStack>();
        var choice=Cargo.choose(level,home.hall(),options,item->o.slots!=0?1:target(left,item),held);
        ItemStack fallback=ItemStack.EMPTY;
        if(choice.isEmpty()&&BatchPolicy.allowSmall(left.key.isBlank(),level.getGameTime(),o.partialAt))
            for(var item:held)if(fallback.isEmpty()||BatchPolicy.better(item.getCount(),item.getMaxStackSize(),0,
                fallback.getCount(),fallback.getMaxStackSize(),0))fallback=item;
        return new Plan(choice,3,fallback);
    }
    private static Mailbox.Post post(ServerLevel level,Order o){
        return level.hasChunkAt(o.box)&&level.getBlockEntity(o.box) instanceof Mailbox.Post p
            &&!p.isRemoved()&&o.id.equals(p.tickets[o.slot])?p:null;
    }
    void prune(Warehouse.Record home,ServerLevel level){
        for(var it=orders.iterator();it.hasNext();){
            var o=it.next();
            if(!level.hasChunkAt(o.box)||post(level,o)!=null)continue;
            if(o.source!=null&&level.hasChunkAt(o.source)&&level.getBlockEntity(o.source) instanceof Mailbox.Post src)
                clearSource(o,src);
            for(int i=0;i<home.crew.workers.length;i++)if(o.has(i)&&home.crew.workers[i]!=null){
                if(!o.packed)gatheringItem[i]=null;
                var courier=home.crew.workers[i];
                courier.patrol.abortSupply(courier,home.hall(),i,level.getGameTime());
            }
            it.remove();home.setChanged();
        }
    }
    void retire(int i){
        gatheringItem[i]=null;
        for(var order:orders){
            if(order.messenger==i)order.messenger=-1;
            if(order.visiting==i)order.visiting=-1;
            order.release(i);
        }
    }
    private static void clearSource(Order o,Mailbox.Post source){
        if(source!=null&&source.seeds.owns(o.id,source.getLevel().getGameTime())){source.seeds.release();source.refresh();}
        o.source=null;o.posted=false;o.visiting=-1;
    }
    private static Mailbox.Post supplier(Order o,List<Mailbox.Post> sites,long now){
        for(var site:sites)if(site.getBlockPos().equals(o.source)&&site.seeds.owns(o.id,now))return site;
        return null;
    }
    private boolean dispatch(Warehouse.Record home,ServerLevel level,Order o,Mailbox.Post p,List<Mailbox.Post> sites,long now,int i,Plan rack){
        var note=p.notes[o.slot];
        // A posted player paper can be fulfilled like a worker request.
        // Never rewrite it or change its owner during supplier selection.
        if(o.runner>=0)return false;
        var src=supplier(o,sites,now);
        if(src==null){
            clearSource(o,null);
            if(now<o.nextSupplier)return false;
            var space=new ArrayList<>(p.in.getItems());
            var left=balance(home,p,o,space);
            ItemStack selected=ItemStack.EMPTY;
            int need=0;
            boolean fromOutbox=false;
            int best=rack.fallback.isEmpty()?0:BatchPolicy.priority(true,rack.fallback.getCount(),target(left,rack.fallback),true);
            int minimumPickup=1;
            double bestDistance=Double.POSITIVE_INFINITY;
            for(var candidate:sites){
                if(candidate==p||candidate.seeds.claimed(now)||candidate.isRemoved()
                    ||!level.isPositionEntityTicking(candidate.getBlockPos()))continue;
                boolean producer=candidate.seeds.available(now);
                if(!producer&&candidate.out.isEmpty())continue;
                double distance=candidate.getBlockPos().distSqr(o.box);
                for(var line:left.lines)if(line.remaining>0)for(var sample:line.options){
                    int wanted=left.wanted(sample);
                    if(wanted<=0)continue;
                    int size=sample.getMaxStackSize();
                    int minimum=target(left,sample);
                    int waiting=0;
                    for(var stack:candidate.out.getItems())
                        if(ItemStack.isSameItemSameComponents(stack,sample))waiting+=stack.getCount();
                    // A few matching items in the producer's outbox can
                    // accompany a letter for the balance from local storage.
                    int capacity=Cargo.capacity(home.upgrades)*size;
                    int limit=Math.min(wanted,capacity);
                    int offer=Math.min(waiting,limit);
                    if(offer<minimum&&producer&&candidate.seeds.offers(left,sample))
                        offer+=Math.min(limit-offer,candidate.seeds.quantity(sample.getItem()));
                    if(offer<=0)continue;
                    int room=Cargo.reserve(new ArrayList<>(space),sample.copyWithCount(offer));
                    int rank=BatchPolicy.priority(false,room,minimum,BatchPolicy.allowSmall(left.key.isBlank(),now,o.partialAt));
                    if(rank==0||rank<best)continue;
                    if(rank>best||BatchPolicy.better(room,size,distance,need,selected.getMaxStackSize(),bestDistance)){
                        best=rank;
                        minimumPickup=Math.min(minimum,room);
                        src=candidate;selected=sample;need=room;bestDistance=distance;
                        fromOutbox=waiting>=minimumPickup;
                    }
                }
            }
            if(src==null)return false;
            o.source=src.getBlockPos();
            src.seeds.claim(o.id,need,now,o.box,o.slot,selected.getItem(),minimumPickup);
            if(fromOutbox){src.seeds.reserveStack(selected);src.refresh();}
        }
        if(o.posted&&!src.seeds.ready(src,note.wanted(src.seeds.sample()))){
            if(!src.seeds.offers(note,src.seeds.sample())||note.wanted(src.seeds.sample())<=0)
                clearSource(o,src);
            return false;
        }
        o.visiting=i;
        return true;
    }
    // Only the open ticket can still load. Once en route, keep the destination
    // stable around obstacles, then pick the nearest remaining stop.
    private Order current(int i,Courier c){
        Order best=null;
        for(var o:orders)if(o.has(i)){
            if(!o.packed)return o;
            if(best==null||(!c.patrol.serving(best.box)
                &&(c.patrol.serving(o.box)||o.box.distSqr(c.blockPosition())<best.box.distSqr(c.blockPosition()))))
                best=o;
        }
        return best;
    }
    private boolean more(int i){
        for(var o:orders)if(o.has(i))return true;
        return false;
    }
    // Select on the server thread, immediately before assigning the ticket.
    // Supplier visits are separate trips and cannot interrupt a rack load.
    private int nextClaim;
    private Order claim(Warehouse.Record home,ServerLevel level,int i,List<Mailbox.Post> sites,long now,boolean extra){
        // Rotate after each assignment. One large consumer must not always
        // win the next free supplier letter when several sites need wheat.
        for(int offset=0;offset<orders.size();offset++){
            int index=(nextClaim+offset)%orders.size();
            var o=orders.get(index);
            if(o.messenger>=0||o.runner>=0||now<o.retry)continue;
            if(o.partialAt==0){o.partialAt=now+BatchPolicy.WAIT;home.setChanged();}
            var p=post(level,o);
            if(p==null||!sites.contains(p)||!level.isPositionEntityTicking(o.box))continue;
            var choice=plan(home,level,p,o,null);
            if(choice.sample.isEmpty()){
                if(extra)continue;
                if(o.source!=null&&choice.failure!=3)
                    clearSource(o,supplier(o,sites,now));
                if(choice.failure!=3||!dispatch(home,level,o,p,sites,now,i,choice)){
                    if(o.source!=null||now<o.nextSupplier||choice.fallback.isEmpty()){
                        status(o,p,o.posted?8:choice.failure);o.retry=now+80;continue;
                    }
                    choice=new Plan(choice.fallback,3);
                }
            }else if(o.source!=null)clearSource(o,supplier(o,sites,now));
            gatheringItem[i]=choice.sample.isEmpty()?null:choice.sample;
            nextClaim=(index+1)%orders.size();
            o.runner=i;
            if(o.visiting==i)p.phase(o.slot,o.posted?9:7);else status(o,p,5);
            home.setChanged();
            return o;
        }
        return null;
    }
    // Zero lets the normal crew routine run, including returning any cancelled cargo.
    int tick(Warehouse.Record home,ServerLevel level,int i,Courier c,int action,List<Mailbox.Post> sites,Sightings board,int[] budget){
        if(c.patrol.collecting()){
            if(c.patrol.pickupLeg(home,c,i,sites,board,budget,action==3))return 21;
            if(!more(i))c.patrol.abortSupply(c,home.hall(),i,level.getGameTime());
        }
        if(orders.isEmpty()){c.patrol.stopWriting(c,home.hall(),i,level.getGameTime());return 0;}
        var bag=home.crew.cargo[i];
        long now=level.getGameTime();
        Order job=current(i,c);
        boolean letters=false;
        for(var o:orders)if(o.messenger==i)letters=true;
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
        if(action!=3&&job!=null){
            for(var o:orders)if(o.has(i)){
                if(o.visiting==i)clearSource(o,supplier(o,sites,now));
                o.release(i);status(o,post(level,o),2);
            }
            gatheringItem[i]=null;home.setChanged();
            c.patrol.abortSupply(c,home.hall(),i,now);
            return 0;
        }
        if(job==null){
            if(action!=3||!bag.pack.isEmpty()||!c.patrol.availableForOrder()&&!c.patrol.canAssist())return 0;
            job=claim(home,level,i,sites,now,false);
            if(job==null)return 0;
            c.endIdle();
        }
        var p=post(level,job);
        if(action!=3||p==null||!sites.contains(p)||!level.isPositionEntityTicking(job.box)){
            if(job.visiting==i)clearSource(job,supplier(job,sites,now));
            gatheringItem[i]=null;job.release(i);status(job,p,2);home.setChanged();
            c.patrol.abortSupply(c,home.hall(),i,now);
            return more(i)?21:0;
        }
        if(job.visiting==i){
            var src=supplier(job,sites,now);
            int arrival=src==null||!level.isPositionEntityTicking(job.source)?-1:c.patrol.supply(c,job.source,now,budget);
            p.phase(job.slot,job.posted?9:7);
            if(arrival==0)return 21;
            var sample=src==null?ItemStack.EMPTY:src.seeds.sample();
            var wanted=arrival<0?ItemStack.EMPTY:plan(home,level,p,job,sample).sample;
            var warehouse=arrival>0&&!wanted.isEmpty()?plan(home,level,p,job,null):null;
            if(warehouse!=null&&warehouse.sample.isEmpty()){
                int slot=src.seeds.ready(src,wanted.getCount())?SeedRoute.slot(src):-1;
                if(slot>=0){
                    // Each new slot is debited by balance before planning the next.
                    // Respect stack size, outstanding points, pack and inbox capacity.
                    while(slot>=0&&!wanted.isEmpty()){
                        int free=bag.nextSlot(home.upgrades);
                        if(free<0)break;
                        var stack=src.out.removeItem(slot,wanted.getCount());
                        if(stack.isEmpty())break;
                        bag.pack.setItem(free,stack);
                        job.slots|=1<<free;
                        slot=SeedRoute.slot(src);
                        wanted=plan(home,level,p,job,sample).sample;
                    }
                    clearSource(job,src);
                    job.packed=job.slots!=0;
                    home.setChanged();status(job,p,6);
                    return 21;
                }
                if(src.seeds.reservedOutbox())clearSource(job,src);
                else{src.seeds.post(now);job.posted=true;}
                job.visiting=-1;
            }else{
                clearSource(job,src);job.nextSupplier=now+400;
            }
            job.release(i);job.retry=now+40;status(job,p,job.posted?8:3);home.setChanged();
            c.patrol.abortSupply(c,home.hall(),i,now);
            return 14;
        }
        if(bag.pack.isEmpty()&&!c.patrol.availableForOrder()){
            if(c.patrol.recall(c,home.hall(),i,board,budget))return 22;
            gatheringItem[i]=null;
        }
        if(!job.packed){
            int slot=bag.nextSlot(home.upgrades);
            if(slot>=0){
                var choice=plan(home,level,p,job,gatheringItem[i]);
                var want=choice.sample;
                int result=want.isEmpty()?-1:bag.fetch(home,level,c,want,want.getCount());
                gatheringItem[i]=result==0?want:null;
                if(result==0)return 20;
                if(result>0){
                    job.slots|=1<<slot;
                    home.setChanged();status(job,p,6);
                    return 20;
                }
            }
            gatheringItem[i]=null;
            if(job.slots==0){
                job.release(i);job.retry=now+80;status(job,p,2);
            }else job.packed=true;
            home.setChanged();
            if(bag.pack.isEmpty())return 0;
            if(slot>=0&&claim(home,level,i,sites,now,true)!=null)return 20;
            if(!more(i))return 0;
            return 21;
        }
        int arrival=c.patrol.supply(c,job.box,now,budget);
        if(arrival==0)return 21;
        // All tickets at this address share the stop, never their cargo.
        for(var it=orders.iterator();it.hasNext();){
            var o=it.next();
            if(!o.has(i)||!o.box.equals(job.box))continue;
            boolean blocked=false;
            if(arrival>0&&post(level,o)==p){
                var note=p.notes[o.slot];
                for(int k=0;k<Cargo.MAX_SLOTS;k++)if(o.owns(k)){
                    var stack=bag.pack.getItem(k);
                    if(stack.isEmpty())continue;
                    int count=Math.min(stack.getCount(),note.wanted(stack));
                    if(count<=0)continue;
                    int moved=count-p.in.addItem(stack.copyWithCount(count)).getCount();
                    if(moved<count)blocked=true;
                    if(moved>0){
                        note.apply(stack,moved);
                        p.delivered(note,now);
                        o.partialAt=now+BatchPolicy.WAIT;
                        stack.shrink(moved);
                        p.setChanged();
                    }
                }
                if(note.done()){p.edit(o.slot,ItemStack.EMPTY);it.remove();}
            }
            o.release(i);o.retry=now+(arrival>0?20:80);
            status(o,p,blocked?4:2);
        }
        home.setChanged();
        if(arrival>0)c.patrol.pickupHere(home,c,i,p,board,now);
        var next=current(i,c);
        if(arrival>0)c.patrol.planPickup(home,c,i,sites,board,now,job.box,
            next==null?home.getBlockPos():next.box);
        if(next!=null||c.patrol.collecting())return 21;
        c.patrol.abortSupply(c,home.hall(),i,now);
        return 14;
    }
}
