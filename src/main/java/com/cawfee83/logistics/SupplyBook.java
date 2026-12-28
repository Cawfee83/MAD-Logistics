package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Paper orders refer to a specific posting, never merely to an item or an address. */
final class SupplyBook {
    static final String[] LABEL={"Awaiting pickup","Collected","At warehouse","Waiting for stock","Incoming full","Gathering supplies","On the way","Taking letter","Waiting for supplier","Collecting supplies","Awaiting report"};
    private static final int MAX_SUPPLIERS=4;
    private static final class Stop {
        final Mailbox.Post site;
        int units;
        final int minimum;
        boolean sent;
        Stop(Mailbox.Post site,int units,boolean sent,int minimum){
            this.minimum=minimum;
            this.site=site;this.units=units;this.sent=sent;
        }
    }
    private static final class Order {
        final UUID id;
        UUID paper;
        int phase=2;
        boolean split(){return !id.equals(paper);}
        OrderNote view(Mailbox.Post p){
            var note=p.notes[slot];
            return split()?note.isolated(id):note;
        }
        int revisionAt(Mailbox.Post p){
            var note=p.notes[slot];
            return split()?note.row(id).lineRevision:note.revision;
        }
        boolean valid(Mailbox.Post p){
            return paper.equals(p.tickets[slot])&&p.notes[slot]!=null
                &&(!split()||p.notes[slot].row(id)!=null);
        }
        final BlockPos box;
        final int slot;
        int messenger,runner=-1,slots;
        boolean packed,rackLoad;
        // Wall credits only. The live paper stays open until physical receipt.
        int[] credits=new int[0];
        OrderNote wall(OrderNote live){
            var view=live.snapshot();
            for(int n=0;n<Math.min(credits.length,view.lines.size());n++){
                var line=view.lines.get(n);
                line.remaining=Math.max(0,line.remaining-credits[n]);
            }
            return view;
        }
        void checkout(OrderNote live,OrderNote left){
            credits=new int[live.lines.size()];
            for(int n=0;n<credits.length;n++)
                credits[n]=live.lines.get(n).remaining-left.lines.get(n).remaining;
            rackLoad=false;
        }
        static boolean needsReport(OrderNote view,OrderNote live){
            boolean due=false;
            for(int n=0;n<view.lines.size();n++){
                var line=view.lines.get(n);
                int remaining=live.lines.get(n).remaining;
                // Release any unaccepted rack quantity immediately.
                if(line.remaining>remaining)due=true;
                else line.remaining=remaining;
            }
            return due;
        }
        boolean has(int i){return runner==i;}
        boolean owns(int slot){return (slots&(1<<slot))!=0;}
        void release(int i){
            if(!has(i))return;
            runner=-1;packed=false;slots=0;rackLoad=false;credits=new int[0];
        }
        long retry,partialAt;
        BlockPos source;
        int visiting=-1;
        boolean posted;
        // Logical allocation only. Never serialize copies of real goods.
        List<ItemStack> held=List.of();
        ItemStack combined=ItemStack.EMPTY;
        int revision,expected;
        final List<Stop> stops=new ArrayList<>();
        long deadline;
        boolean joined(){return !stops.isEmpty();}
        void aim(BlockPos origin){
            posted=stops.stream().allMatch(s->s.sent);
            var next=stops.stream().filter(s->posted||!s.sent)
                .min(Comparator.comparingDouble(s->s.site.getBlockPos().distSqr(origin))).orElseThrow();
            source=next.site.getBlockPos();expected=next.units;
        }
        long nextSupplier;
        Order(UUID id,BlockPos box,int slot,int messenger){
            this.id=id;paper=id;this.box=box;this.slot=slot;this.messenger=messenger;
        }
        CompoundTag save(){
            var t=new CompoundTag();
            if(split())t.putUUID("Paper",paper);
            t.putUUID("Id",id);t.putLong("Box",box.asLong());t.putInt("Slot",slot);
            t.putLong("PartialAt",partialAt);
            t.putInt("Messenger",messenger);t.putInt("Runner",runner);
            if(joined())t.putBoolean("Replan",true);
            if(runner>=0){
                t.putInt("CargoSlots",slots);
                t.putBoolean("RackLoad",rackLoad);
                t.putIntArray("RackCredits",credits);
                if(packed)t.putInt("Away",1<<runner);
            }
            return t;
        }
    }
    private final ItemStack[] gatheringItem=new ItemStack[4];
    private final List<Order> orders=new ArrayList<>();
    // The live ticket tracks what can still ship. The board keeps its
    // previous balance until the courier signs off at the warehouse.
    private final Map<UUID,CompoundTag> reports=new LinkedHashMap<>();
    private void delivered(Order o,int runner,Mailbox.Post box,CompoundTag before){
        before.putUUID("Ticket",o.id);
        before.putInt("Courier",runner);
        before.putLong("Destination",o.box.asLong());
        before.putInt("Slot",o.slot);
        before.putString("Assignment",box.assignment);
        reports.putIfAbsent(o.id,before);
    }
    private boolean reporting(int runner){
        return reports.values().stream().anyMatch(r->r.getInt("Courier")==runner||r.getInt("Courier")<0);
    }
    void save(CompoundTag t){
        var pending=new ListTag();
        for(var report:reports.values())pending.add(report.copy());
        t.put("DeliveryReports",pending);
        var list=new ListTag();
        for(var o:orders)list.add(o.save());
        t.put("SupplyOrders",list);
    }
    void load(CompoundTag t){
        reports.clear();
        var pending=t.getList("DeliveryReports",Tag.TAG_COMPOUND);
        for(int i=0;i<pending.size();i++){
            var row=pending.getCompound(i);
            if(row.hasUUID("Ticket"))reports.put(row.getUUID("Ticket"),row.copy());
        }
        orders.clear();Arrays.fill(gatheringItem,null);
        var list=t.getList("SupplyOrders",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size();i++){
            var row=list.getCompound(i);
            int slot=row.getInt("Slot");
            if(slot<0||slot>=MailSignal.REQUESTS||!row.hasUUID("Id"))continue;
            var o=new Order(row.getUUID("Id"),BlockPos.of(row.getLong("Box")),slot,row.getInt("Messenger"));
            if(row.hasUUID("Paper"))o.paper=row.getUUID("Paper");
            o.partialAt=row.getLong("PartialAt");
            int old=row.getInt("Runner");
            int runners=row.contains("Runners")?row.getInt("Runners")&15:old>=0&&old<4?1<<old:0;
            int away=row.getInt("Away")&runners;
            // Supplier letters expire on reload. Replan from actual inventory.
            // Any staged stacks stay in the saved pack for normal return.
            if(runners!=0&&!row.getBoolean("Replan")){
                // Old trips used a whole pack per ticket. Keep one runner and let
                // any former helper put their physical goods back on the racks.
                o.runner=Integer.numberOfTrailingZeros(away!=0?away:runners);
                o.packed=away!=0;
                o.rackLoad=row.getBoolean("RackLoad");
                o.credits=row.getIntArray("RackCredits");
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
    boolean contains(UUID id){return orders.stream().anyMatch(o->o.paper.equals(id));}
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
        var left=o.view(p).snapshot();
        for(var other:orders)if(other.box.equals(o.box)&&other.valid(p)){
            if(other.runner<0)continue;
            var pack=home.crew.cargo[other.runner].pack;
            for(int k=0;k<Cargo.MAX_SLOTS;k++)if(other.owns(k)){
                var stack=pack.getItem(k);
                if(stack.isEmpty())continue;
                if(space!=null)Cargo.reserve(space,stack);
                if(other==o&&o.combined.isEmpty())left.apply(stack,stack.getCount());
            }
        }
        return left;
    }
    boolean recorded(ServerLevel level){
        if(!reports.isEmpty())return true;
        for(var o:orders)if(o.messenger<0){
            if(o.credits.length==0)return true;
            var dest=post(level,o);
            if(dest==null)return true;
            var note=dest.notes[o.slot];
            if(note!=null&&!o.wall(o.view(dest)).done())return true;
        }
        return false;
    }
    void describe(RequestList list,Warehouse.Record home,ServerLevel level){
        for(var report:reports.values()){
            var original=OrderNote.load(report,level.registryAccess());
            if(original!=null)list.awaiting(report,original);
        }
        for(var o:orders){
            if(o.messenger>=0||reports.containsKey(o.id))continue;
            if(!level.hasChunkAt(o.box)){list.unavailable(o.box,o.slot);continue;}
            var p=post(level,o);
            if(p==null||p.notes[o.slot]==null)continue;
            var people=new StringJoiner(", ");
            for(int i=0;i<Shift.NAMES.length;i++)if(o.messenger==i||o.has(i))people.add(Shift.NAMES[i]);
            if(o.credits.length>0){
                list.add(p,o.slot,null,people.toString(),List.of(),List.of(),o.wall(o.view(p)),o.phase);
                continue;
            }
            var left=balance(home,p,o,null);
            var source=o.stops.stream().map(s->s.site)
                .filter(s->s.seeds.owns(o.id,level.getGameTime())).toList();
            list.add(p,o.slot,left,people.toString(),source,o.held,o.view(p),o.phase);
        }
    }
    void transit(Warehouse.Record home,Mailbox.Post p,int slot,int[] result){
        for(var o:orders)if(o.slot==slot&&o.valid(p)){
            var left=balance(home,p,o,null);
            for(int i=0;i<result.length;i++){
                var row=p.notes[slot].lines.get(i);
                if(!o.split()||o.id.equals(row.claim))
                    result[i]=row.remaining-left.lines.get(o.split()?0:i).remaining;
            }
        }
    }
    private static void status(Order o,Mailbox.Post p,int fallback){
        if(p==null||!o.valid(p))return;
        int state=o.runner<0?fallback:o.slots==0?5:6;
        o.phase=state;
        p.phase(o.slot,state);
    }
    private int reserved(Order owner,ItemStack item){
        int n=0;
        for(var other:orders)if(other!=owner&&other.joined())n+=Cargo.count(other.held,item);
        return n;
    }
    private record Plan(ItemStack sample,int failure,ItemStack fallback,List<ItemStack> hold,List<ItemStack> fragments){
        Plan(ItemStack sample,int failure,ItemStack fallback){this(sample,failure,fallback,List.of(),List.of());}
        Plan(ItemStack sample,int failure){this(sample,failure,ItemStack.EMPTY);}
    }
    private static int target(OrderNote left,ItemStack item){
        return left.minimum(item);
    }
    private Plan plan(Warehouse.Record home,ServerLevel level,Mailbox.Post p,Order o,ItemStack selected){
        return plan(home,level,p,o,selected,false);
    }
    private Plan plan(Warehouse.Record home,ServerLevel level,Mailbox.Post p,Order o,ItemStack selected,boolean project){
        var space=new ArrayList<>(p.in.getItems());
        var left=balance(home,p,o,space);
        if(selected!=null){
            int limit=left.portion(selected);
            if(limit>0){
                int room=Cargo.reserve(space,selected.copyWithCount(limit));
                if(room>0)return new Plan(selected.copyWithCount(room),3);
            }
            return new Plan(ItemStack.EMPTY,2);
        }
        var options=new ArrayList<ItemStack>();
        for(var line:left.lines)if(line.remaining>0)for(int k=0;k<line.options.size();k++){
            var item=line.options.get(k);
            var want=item.copyWithCount(left.portion(item));
            int room=Cargo.reserve(new ArrayList<>(space),want);
            if(room>=left.minimum(item)&&room>0)options.add(item.copyWithCount(room));
        }
        if(options.isEmpty())return new Plan(ItemStack.EMPTY,left.done()?2:4);
        // Defer small rack loads until every eligible supplier has been
        // considered. Already-loaded couriers can still top up their packs.
        var held=new ArrayList<ItemStack>();
        var stock=Cargo.stock(level,home.hall());
        java.util.function.ToIntFunction<ItemStack> free=s->Math.max(0,Cargo.count(stock,s)-reserved(o,s));
        var choice=Cargo.choose(options,item->target(left,item),held,free);
        if(project&&!choice.isEmpty()){
            var initial=left.snapshot();
            // Simulate warehouse-first packing against the same alternative
            // credits, inbox and backpack limits as the eventual delivery.
            var pack=new ArrayList<ItemStack>(Collections.nCopies(Cargo.capacity(home.upgrades),ItemStack.EMPTY));
            var wanted=choice;
            while(!wanted.isEmpty()){
                int n=Math.min(left.portion(wanted),free.applyAsInt(wanted)-Cargo.count(pack,wanted));
                if(n<=0)break;
                n=Cargo.reserve(new ArrayList<>(space),wanted.copyWithCount(n));
                int minimum=left.minimum(wanted);
                if(n<minimum)break;
                n=Cargo.reserve(new ArrayList<>(pack),wanted.copyWithCount(n));
                if(n<minimum)break;
                Cargo.reserve(pack,wanted.copyWithCount(n));
                Cargo.reserve(space,wanted.copyWithCount(n));
                left.apply(wanted,n);
                if(left.done())break;
                wanted=ItemStack.EMPTY;
                for(var s:options)if(left.wanted(s)>0&&free.applyAsInt(s)>Cargo.count(pack,s)
                        &&Cargo.reserve(new ArrayList<>(space),s.copyWithCount(1))>0){
                    wanted=s;break;
                }
            }
            if(!initial.dispatchable(pack))
                return new Plan(ItemStack.EMPTY,3,ItemStack.EMPTY,pack.stream().filter(s->!s.isEmpty()).toList(),List.of());
            if(!left.done()&&pack.stream().anyMatch(s->s.isEmpty()||s.getCount()<s.getMaxStackSize()))
                return new Plan(choice,3,ItemStack.EMPTY,pack.stream().filter(s->!s.isEmpty()).toList(),List.of());
        }
        ItemStack fallback=ItemStack.EMPTY;
        if(choice.isEmpty()&&BatchPolicy.allowSmall(left.key.isBlank(),level.getGameTime(),o.partialAt))
            for(var item:held)if(fallback.isEmpty()||BatchPolicy.better(item.getCount(),item.getMaxStackSize(),0,
                fallback.getCount(),fallback.getMaxStackSize(),0))fallback=item;
        return new Plan(choice,3,fallback,List.of(),held);
    }
    private static Mailbox.Post post(ServerLevel level,Order o){
        return level.hasChunkAt(o.box)&&level.getBlockEntity(o.box) instanceof Mailbox.Post p
            &&!p.isRemoved()&&o.valid(p)?p:null;
    }
    void prune(Warehouse.Record home,ServerLevel level){
        for(var it=orders.iterator();it.hasNext();){
            var o=it.next();
            if(o.joined()){
                long now=level.getGameTime();
                for(var stop:o.stops)if(stop.site.seeds.owns(o.id,now))stop.site.seeds.renew(now);
                if(o.runner<0){
                    var dest=post(level,o);
                    if(now>=o.deadline+BatchPolicy.WAIT||dest==null||dest.notes[o.slot]==null||o.revisionAt(dest)!=o.revision)
                        clearSource(o);
                    else checkStops(o,level,now);
                }
            }
            if(!level.hasChunkAt(o.box)||post(level,o)!=null)continue;
            clearSource(o);
            for(int i=0;i<home.crew.workers.length;i++)if(o.has(i)&&home.crew.workers[i]!=null){
                if(!o.packed)gatheringItem[i]=null;
                var courier=home.crew.workers[i];
                courier.patrol.abortSupply(courier,home.hall(),i,level.getGameTime());
            }
            it.remove();home.setChanged();
        }
    }
    void retire(int i){
        for(var report:reports.values())if(report.getInt("Courier")==i)report.putInt("Courier",-1);
        gatheringItem[i]=null;
        // A lost messenger cannot sign a paper. Mailbox validation reopens it.
        orders.removeIf(order->order.messenger==i);
        for(var order:orders){
            if(order.has(i)&&order.joined())clearSource(order);
            if(order.visiting==i)order.visiting=-1;
            order.release(i);
        }
    }
    private static void release(Order o,Mailbox.Post site){
        if(site.getLevel()!=null&&site.seeds.owns(o.id,site.getLevel().getGameTime())){
            site.seeds.release();
            if(!site.isRemoved())site.refresh();
        }
    }
    private static void clearSource(Order o){
        for(var stop:o.stops)release(o,stop.site);
        o.stops.clear();o.deadline=0;
        o.source=null;o.posted=false;o.visiting=-1;
        o.combined=ItemStack.EMPTY;o.held=List.of();o.expected=0;
    }
    // Until dispatch no courier owns this load. Keep usable portions
    // when a producer disappears or cannot finish by the deadline.
    private static boolean checkStops(Order o,ServerLevel level,long now){
        boolean ready=true;
        for(var it=o.stops.iterator();it.hasNext();){
            var stop=it.next();
            var site=stop.site;
            var pos=site.getBlockPos();
            if(!site.isRemoved()&&level.hasChunkAt(pos)&&level.getBlockEntity(pos)==site
                &&level.isPositionEntityTicking(pos)&&site.seeds.owns(o.id,now)){
                if(site.seeds.ready(site,stop.units))continue;
                if(now<o.deadline){ready=false;continue;}
                stop.units=site.seeds.waiting(site);
                if(stop.units>=stop.minimum){site.seeds.reserveStack(site.seeds.sample());continue;}
            }
            if(!o.combined.isEmpty()){clearSource(o);o.nextSupplier=now+400;return false;}
            release(o,site);it.remove();
        }
        if(!o.joined()){clearSource(o);o.nextSupplier=now+400;return false;}
        return ready;
    }
    private static Mailbox.Post supplier(Order o,List<Mailbox.Post> sites,long now){
        for(var site:sites)if(site.getBlockPos().equals(o.source)&&site.seeds.owns(o.id,now))return site;
        return null;
    }
    private record Offer(Mailbox.Post site,int waiting,int units){}
    private static Offer offer(Mailbox.Post candidate,OrderNote left,ItemStack sample,boolean producer,int limit){
        // A manual export still travels to the warehouse, but never turns
        // an ingredient consumer into a direct supplier for that ingredient.
        if(!producer)return new Offer(candidate,0,0);
        int size=sample.getMaxStackSize();
        int waiting=0;
        for(var stack:candidate.out.getItems())
            if(candidate.seeds.allowsExport(sample.getItem())&&ItemStack.isSameItemSameComponents(stack,sample))waiting+=stack.getCount();
        // A few matching items in the producer's outbox can
        // accompany a letter for the balance from local storage.
        int offer=Math.min(waiting,limit);
        if(offer<limit
            &&producer&&candidate.seeds.offers(left,sample)){
            int freeSlots=0;
            for(var stack:candidate.out.getItems())if(stack.isEmpty())freeSlots++;
            offer+=Math.min(freeSlots*size,Math.min(limit-offer,candidate.seeds.quantity(sample.getItem())));
        }
        return new Offer(candidate,waiting,offer);
    }
    // Plan the whole load before claiming any source. Applying a share to the
    // raw deficit here could close a one-item shortage before the next stop.
    private static boolean combine(Order o,Mailbox.Post p,ServerLevel level,List<Mailbox.Post> sites,
            long now,OrderNote left,List<ItemStack> space,List<ItemStack> fragments){
        for(var line:left.lines)if(line.remaining>0)for(var sample:line.options){
            int floor=left.minimum(sample);
            if(floor<=1)continue;
            int room=Cargo.reserve(new ArrayList<>(space),sample.copyWithCount(left.portion(sample)));
            if(room<floor)continue;
            int rack=0;
            for(var part:fragments)if(ItemStack.isSameItemSameComponents(part,sample)){
                rack=part.getCount();break;
            }
            var offers=new ArrayList<Offer>();
            for(var site:sites){
                if(site==p||site.isRemoved()||site.seeds.claimed(now)
                    ||!level.isPositionEntityTicking(site.getBlockPos()))continue;
                var supply=offer(site,left,sample,site.seeds.available(now),room);
                if(supply.units>0)offers.add(supply);
            }
            offers.sort(Comparator.comparingInt(Offer::units).reversed()
                .thenComparingDouble(a->a.site.getBlockPos().distSqr(o.box)));
            if(offers.isEmpty()||rack==0&&offers.getFirst().units>=floor)continue;
            int[] available=new int[1+Math.min(MAX_SUPPLIERS,offers.size())];
            available[0]=rack;
            for(int k=1;k<available.length;k++)available[k]=offers.get(k-1).units;
            int[] shares=BatchPolicy.combine(sample.getMaxStackSize(),left.batch(sample),room,available);
            if(shares.length==0)continue;
            o.combined=sample.copyWithCount(Arrays.stream(shares).sum());
            if(shares[0]>0)o.held=List.of(sample.copyWithCount(shares[0]));
            for(int k=1;k<shares.length&&shares[k]>0;k++){
                var supply=offers.get(k-1);
                var site=supply.site;
                int units=shares[k];
                boolean ready=supply.waiting>=units;
                site.seeds.claim(o.id,units,now,o.box,o.slot,sample.getItem(),units);
                if(ready){site.seeds.reserveStack(sample);site.refresh();}
                o.stops.add(new Stop(site,units,ready,units));
            }
            return true;
        }
        return false;
    }
    private boolean dispatch(Warehouse.Record home,ServerLevel level,Order o,Mailbox.Post p,List<Mailbox.Post> sites,long now,int i,Plan rack){
        var note=o.view(p);
        // A posted player paper can be fulfilled like a worker request.
        // Never rewrite it or change its owner during supplier selection.
        if(o.runner>=0)return false;
        clearSource(o);
        if(now<o.nextSupplier)return false;
        var space=new ArrayList<>(p.in.getItems());
        var left=balance(home,p,o,space);
        var pack=new ArrayList<ItemStack>(Collections.nCopies(Cargo.capacity(home.upgrades),ItemStack.EMPTY));
        var initial=left.snapshot();
        for(var stack:rack.hold){
            left.apply(stack,stack.getCount());
            Cargo.reserve(space,stack);Cargo.reserve(pack,stack);
        }
        boolean split=rack.hold.isEmpty()&&combine(o,p,level,sites,now,left,space,rack.fragments);
        while(!split&&o.stops.size()<MAX_SUPPLIERS&&!left.done()){
            Mailbox.Post src=null;
            ItemStack selected=ItemStack.EMPTY;
            int need=0;
            boolean fromOutbox=false;
            int best=o.joined()||rack.fallback.isEmpty()?0:BatchPolicy.priority(true,rack.fallback.getCount(),target(left,rack.fallback),true);
            double bestDistance=Double.POSITIVE_INFINITY;
            for(var candidate:sites){
                if(candidate==p||candidate.seeds.claimed(now)||candidate.isRemoved()
                    ||!level.isPositionEntityTicking(candidate.getBlockPos()))continue;
                boolean producer=candidate.seeds.available(now);
                if(!producer&&candidate.out.isEmpty())continue;
                double distance=candidate.getBlockPos().distSqr(o.box);
                for(var line:left.lines)if(line.remaining>0)for(var sample:line.options){
                    int wanted=left.batch(sample);
                    if(wanted<=0)continue;
                    int size=sample.getMaxStackSize();
                    int minimum=target(left,sample);
                    var supply=offer(candidate,left,sample,producer,Math.min(wanted,Cargo.capacity(home.upgrades)*size));
                    int waiting=supply.waiting,offer=supply.units;
                    if(offer<=0)continue;
                    int room=Cargo.reserve(new ArrayList<>(space),sample.copyWithCount(offer));
                    if(room>0)room=Cargo.reserve(new ArrayList<>(pack),sample.copyWithCount(room));
                    room=BatchPolicy.fit(size,wanted,room,left.exact(sample));
                    int rank=BatchPolicy.priority(false,room,minimum,BatchPolicy.allowSmall(left.key.isBlank(),now,o.partialAt));
                    if(rank==0||rank<best)continue;
                    if(o.joined()){
                        // Bound the extra walk for a small stop relative to
                        // continuing straight to the recipient.
                        var last=o.stops.getLast().site.getBlockPos();
                        double extra=Math.sqrt(last.distSqr(candidate.getBlockPos()))
                            +Math.sqrt(distance)-Math.sqrt(last.distSqr(o.box));
                        if(!BatchPolicy.worthStop(room,size,extra))continue;
                    }
                    if(rank>best||BatchPolicy.better(room,size,distance,need,selected.getMaxStackSize(),bestDistance)){
                        best=rank;
                        src=candidate;selected=sample;need=room;bestDistance=distance;
                        fromOutbox=waiting>=room;
                    }
                }
            }
            if(src==null)break;
            src.seeds.claim(o.id,need,now,o.box,o.slot,selected.getItem(),need);
            if(fromOutbox){src.seeds.reserveStack(selected);src.refresh();}
            o.stops.add(new Stop(src,need,fromOutbox,left.alternative(selected)?need:left.minimum(selected)));
            left.apply(selected,need);
            Cargo.reserve(space,selected.copyWithCount(need));
            Cargo.reserve(pack,selected.copyWithCount(need));
        }
        if(!o.joined())return false;
        if(!split&&!initial.dispatchable(pack)){
            clearSource(o);
            return false;
        }
        if(!split)o.held=rack.hold;
        o.revision=note.revision;
        o.aim(home.getBlockPos());
        o.deadline=now+BatchPolicy.WAIT;
        o.visiting=o.posted?-1:i;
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
    // The persisted ticket UUID owns the route, including every supplier stop.
    private boolean assignable(Order o,long now){
        return o.messenger<0&&o.runner<0&&now>=o.retry&&!reports.containsKey(o.id);
    }
    boolean finishingLoad(int i){
        return orders.stream().anyMatch(o->o.has(i)&&o.packed&&o.slots!=0)
            &&orders.stream().noneMatch(o->o.has(i)&&!o.packed);
    }
    // Keep one mailbox slot and one physical paper. Only signed worker
    // lists split. Old whole-paper trips finish before their next assignment.
    static List<UUID> issueLines(OrderNote note){
        if(note.key.isBlank()||note.lines.size()<2)return List.of();
        var ids=new ArrayList<UUID>();
        for(var row:note.lines)if(row.remaining>0){
            row.claim=UUID.randomUUID();
            ids.add(row.claim);
        }
        return ids;
    }
    private static Order child(Order parent,UUID id){
        var line=new Order(id,parent.box,parent.slot,-1);
        line.paper=parent.paper;
        line.partialAt=parent.partialAt;
        return line;
    }
    private boolean busyPaper(UUID paper){
        for(var o:orders)if(o.paper.equals(paper)
            &&(o.runner>=0||o.messenger>=0||o.joined()||reports.containsKey(o.id)
                ||!o.held.isEmpty()||!o.combined.isEmpty()))return true;
        return false;
    }
    private int nextClaim;
    private Order claim(Warehouse.Record home,ServerLevel level,int i,List<Mailbox.Post> sites,long now,boolean extra){
        // Rotate after each assignment. One large consumer must not always
        // win the next free supplier letter when several sites need wheat.
        for(int offset=0;offset<orders.size();offset++){
            int index=(nextClaim+offset)%orders.size();
            var o=orders.get(index);
            if(!assignable(o,now))continue;
            if(o.partialAt==0){o.partialAt=now+BatchPolicy.WAIT;home.setChanged();}
            var p=post(level,o);
            if(p==null||!sites.contains(p)||!level.isPositionEntityTicking(o.box))continue;
            if(!o.split()&&!o.joined()){
                var ids=issueLines(p.notes[o.slot]);
                if(!ids.isEmpty()){
                    var parent=o;
                    o=child(parent,ids.getFirst());
                    orders.set(index,o);
                    for(int k=1;k<ids.size();k++)orders.add(child(parent,ids.get(k)));
                    p.setChanged();home.setChanged();
                }
            }
            if(o.joined()){
                if(extra)continue;
                if(o.revision!=o.revisionAt(p)||!o.posted)clearSource(o);
                else if(checkStops(o,level,now)){
                    o.aim(home.getBlockPos());
                }else if(o.joined()){
                    o.retry=now+20;status(o,p,8);continue;
                }
            }
            ItemStack gather=null;
            if(!o.joined()){
                var choice=plan(home,level,p,o,null,true);
                if(choice.sample.isEmpty()){
                    if(extra)continue;
                    if(choice.failure!=3||!dispatch(home,level,o,p,sites,now,i,choice)){
                        if(now<o.nextSupplier||choice.fallback.isEmpty()){
                            status(o,p,o.posted?8:choice.failure);o.retry=now+80;continue;
                        }
                        gather=choice.fallback;
                    }
                }else{
                    if(extra&&!choice.hold.isEmpty())continue;
                    if(choice.hold.isEmpty()||!dispatch(home,level,o,p,sites,now,i,choice))
                        gather=choice.sample;
                }
            }
            gatheringItem[i]=gather;
            nextClaim=(index+1)%orders.size();
            o.runner=i;
            if(o.visiting==i)p.phase(o.slot,o.phase=o.posted?9:7);else status(o,p,5);
            home.setChanged();
            return o;
        }
        return null;
    }
    // A different courier may have reserved the same item during the walk.
    private int withdrawable(ServerLevel level,Warehouse.Record home,Order job,ItemStack item,int limit){
        int locked=reserved(job,item);
        if(locked==0)return limit;
        return Math.min(limit,Cargo.count(Cargo.stock(level,home.hall()),item)-locked);
    }
    // Merge only this ticket's slots. The supplier leg can fill the last
    // partial stack even when there are no more empty backpack slots.
    private static void mergeLoad(Order job,Cargo bag,int free,ItemStack stack){
        for(int k=0;k<Cargo.MAX_SLOTS&&!stack.isEmpty();k++)if(job.owns(k)){
            var old=bag.pack.getItem(k);
            if(!ItemStack.isSameItemSameComponents(old,stack))continue;
            int n=Math.min(stack.getCount(),old.getMaxStackSize()-old.getCount());
            old.grow(n);stack.shrink(n);
        }
        if(!stack.isEmpty()){
            bag.pack.setItem(free,stack);job.slots|=1<<free;
        }
    }
    private int replan(Warehouse.Record home,Order job,Mailbox.Post p,Courier c,int i,long now){
        clearSource(job);
        // A later supplier failed. Salvage a valid load instead of hauling
        // everything back to the racks and immediately fetching it again.
        var bag=home.crew.cargo[i];
        var note=job.view(p);
        for(int k=0;k<Cargo.MAX_SLOTS;k++)if(job.owns(k)){
            var stack=bag.pack.getItem(k);
            if(stack.isEmpty()||note.wanted(stack)<=0)continue;
            int count=0;
            for(int j=k;j<Cargo.MAX_SLOTS;j++)if(job.owns(j)){
                var part=bag.pack.getItem(j);
                if(ItemStack.isSameItemSameComponents(part,stack))count+=part.getCount();
            }
            int room=Cargo.reserve(new ArrayList<>(p.in.getItems()),stack.copyWithCount(Math.min(count,note.batch(stack))));
            if(room<note.minimum(stack))continue;
            gatheringItem[i]=null;
            job.packed=true;job.nextSupplier=now+400;
            status(job,p,6);home.setChanged();
            return 21;
        }
        job.release(i);job.retry=now+80;job.nextSupplier=now+400;
        gatheringItem[i]=null;status(job,p,2);home.setChanged();
        c.patrol.abortSupply(c,home.hall(),i,now);
        return 0; // normal crew routine returns any real cargo to storage
    }
    // Zero lets the normal crew routine run, including returning any cancelled cargo.
    // Only the courier's board interaction can combine submitted lists.
    // Keep a separate delivery ticket if another runner has already committed goods.
    private void recordPapers(ServerLevel level,int courier){
        var appended=new ArrayList<Order>();
        for(var it=orders.iterator();it.hasNext();){
            var arriving=it.next();
            if(arriving.messenger!=courier)continue;
            arriving.messenger=-1;
            var box=post(level,arriving);
            if(box==null)continue;
            box.phase(arriving.slot,2);
            var extra=box.notes[arriving.slot];
            if(extra==null||extra.key.isBlank()||box.drafting[arriving.slot])continue;
            for(var existing:orders){
                if(existing==arriving||reports.containsKey(existing.id)||existing.messenger>=0||existing.runner>=0||existing.joined()
                    ||!existing.held.isEmpty()||!existing.combined.isEmpty()||!existing.box.equals(arriving.box)
                    ||!existing.valid(box)||busyPaper(existing.paper)||box.drafting[existing.slot])continue;
                var list=box.notes[existing.slot];
                if(list==null||!list.key.equals(extra.key)||list.lines.size()+extra.lines.size()>256)continue;
                int previous=list.lines.size();
                list.mergePaper(extra);
                if(existing.split())for(int k=previous;k<list.lines.size();k++){
                    var row=list.lines.get(k);
                    if(row.remaining<=0)continue;
                    row.claim=UUID.randomUUID();
                    appended.add(child(existing,row.claim));
                }
                list.revision++;
                existing.retry=existing.nextSupplier=0;
                box.write(arriving.slot,null);
                box.phase(existing.slot,2);
                it.remove();
                box.refresh();
                break;
            }
        }
        orders.addAll(appended);
    }
    int tick(Warehouse.Record home,ServerLevel level,int i,Courier c,int action,List<Mailbox.Post> sites,Sightings board,int[] budget){
        if(c.patrol.collecting()){
            if(c.patrol.pickupLeg(home,c,i,sites,board,budget,action==3))return 21;
            if(!more(i))c.patrol.abortSupply(c,home.hall(),i,level.getGameTime());
        }
        boolean due=reporting(i);
        if(!due&&orders.isEmpty()){c.patrol.stopWriting(c,home.hall(),i,level.getGameTime());return 0;}
        var bag=home.crew.cargo[i];
        long now=level.getGameTime();
        Order job=current(i,c);
        // Finish other stops on this load before returning to the board.
        boolean letters=job==null&&(due||orders.stream().anyMatch(o->o.messenger==i));
        boolean outbound=action==3&&job!=null&&(job.packed||job.posted&&job.visiting==i)
            &&orders.stream().anyMatch(o->o.has(i)&&o.rackLoad);
        if(letters||outbound){
            boolean occupied=false;
            for(var other:home.crew.workers)if(other!=null&&other!=c&&other.isAlive()&&other.writing())occupied=true;
            int visit=c.patrol.record(c,home.hall(),i,board,budget,occupied);
            if(visit<0&&!outbound)return 0;
            if(visit>0)return visit;
            if(visit<0){
                // Blocked writing spot. Deliver first and report accepted goods later.
                for(var o:orders)if(o.has(i))o.rackLoad=false;
            }else if(outbound){
                // One stop for the whole rack load, before any supplier pickups.
                for(var o:orders)if(o.has(i)&&o.rackLoad){
                    var dest=post(level,o);
                    if(dest==null||dest.notes[o.slot]==null){o.rackLoad=false;continue;}
                    var live=o.view(dest);
                    var left=live.snapshot();
                    for(int k=0;k<Cargo.MAX_SLOTS;k++)if(o.owns(k)){
                        var stack=bag.pack.getItem(k);
                        if(!stack.isEmpty())left.apply(stack,stack.getCount());
                    }
                    o.checkout(live,left);
                }
            }else{
                reports.values().removeIf(r->r.getInt("Courier")==i||r.getInt("Courier")<0);
                recordPapers(level,i);
            }
            home.setChanged();
            RequestBoard.refresh(level,home);
        }else c.patrol.stopWriting(c,home.hall(),i,now);
        if(action!=3&&job!=null){
            for(var o:orders)if(o.has(i)){
                if(o.visiting==i||o.joined())clearSource(o);
                o.release(i);status(o,post(level,o),2);
            }
            gatheringItem[i]=null;home.setChanged();
            c.patrol.abortSupply(c,home.hall(),i,now);
            return 0;
        }
        if(job==null){
            if(action!=3||!bag.pack.isEmpty()||!c.patrol.availableForOrder())return 0;
            job=claim(home,level,i,sites,now,false);
            if(job==null)return 0;
            c.endIdle();
        }
        var p=post(level,job);
        if(action!=3||p==null||!sites.contains(p)||!level.isPositionEntityTicking(job.box)){
            if(job.visiting==i||job.joined())clearSource(job);
            gatheringItem[i]=null;job.release(i);status(job,p,2);home.setChanged();
            c.patrol.abortSupply(c,home.hall(),i,now);
            return more(i)?21:0;
        }
        // Stock can span several double chests. Do not credit a single
        // fragment as a complete small request or send it out by itself.
        if(!job.packed&&job.visiting<0&&job.combined.isEmpty()){
            var paper=job.view(p);
            for(int k=0;k<Cargo.MAX_SLOTS;k++)if(job.owns(k)){
                var fragment=bag.pack.getItem(k);
                if(fragment.isEmpty())continue;
                int missing=paper.minimum(fragment)-fragment.getCount();
                if(missing<=0)continue;
                int before=fragment.getCount();
                int limit=withdrawable(level,home,job,fragment,missing);
                if(limit<=0||bag.fetchInto(home,level,c,fragment,limit,k)<0)
                    return replan(home,job,p,c,i,now);
                int added=fragment.getCount()-before;
                for(var hold:job.held)if(added>0&&ItemStack.isSameItemSameComponents(hold,fragment)){
                    int used=Math.min(added,hold.getCount());
                    hold.shrink(used);added-=used;
                }
                return 20;
            }
        }
        if(job.joined()){
            var joinedSource=supplier(job,sites,now);
            if(joinedSource==null||job.revision!=job.revisionAt(p)
                ||!level.isPositionEntityTicking(job.source)
                ||job.posted&&!joinedSource.seeds.ready(joinedSource,job.expected))
                return replan(home,job,p,c,i,now);
            if(job.posted&&job.visiting<0){
                if(bag.pack.isEmpty()&&!c.patrol.availableForOrder()
                    &&c.patrol.recall(c,home.hall(),i,board,budget))return 22;
                for(var held:job.held)if(!held.isEmpty()){
                    int free=bag.nextSlot(home.upgrades);
                    int limit=withdrawable(level,home,job,held,held.getCount());
                    if(free<0||limit<held.getCount())return replan(home,job,p,c,i,now);
                    int result=bag.fetch(home,level,c,held,limit);
                    if(result==0)return 20;
                    if(result<0)return replan(home,job,p,c,i,now);
                    var got=bag.pack.getItem(free);
                    held.shrink(got.getCount());
                    job.rackLoad=true;
                    mergeLoad(job,bag,free,got);
                    home.setChanged();return 20;
                }
                job.visiting=i;
                if(job.rackLoad)return 19;
            }
        }
        if(job.visiting==i){
            var src=supplier(job,sites,now);
            int arrival=src==null||!level.isPositionEntityTicking(job.source)?-1:c.patrol.supply(c,job.source,now,budget);
            p.phase(job.slot,job.phase=job.posted?9:7);
            if(arrival==0)return 21;
            var sample=src==null?ItemStack.EMPTY:src.seeds.sample();
            if(arrival<0)return replan(home,job,p,c,i,now);
            // Already at this supplier. Take new mail even if the load is full.
            collect(home,src,i);
            ItemStack wanted;
            if(!job.combined.isEmpty()){
                wanted=job.combined;
                if(!ItemStack.isSameItemSameComponents(wanted,sample)
                    ||job.view(p).batch(sample)<wanted.getCount()
                    ||Cargo.reserve(new ArrayList<>(p.in.getItems()),wanted)<wanted.getCount())
                    return replan(home,job,p,c,i,now);
            }else{
                wanted=plan(home,level,p,job,sample).sample;
                if(wanted.isEmpty()||job.expected<job.view(p).minimum(sample))
                    return replan(home,job,p,c,i,now);
            }
            if(!job.posted){
                src.seeds.post(now);
                for(var stop:job.stops)if(stop.site==src)stop.sent=true;
                job.aim(c.blockPosition());
                if(!job.posted)return 21;
                job.deadline=now+BatchPolicy.WAIT;
                job.visiting=-1;job.release(i);job.retry=now+40;
                status(job,p,8);home.setChanged();
                c.patrol.abortSupply(c,home.hall(),i,now);
                return 14;
            }
            int left=job.expected;
            int slot=SeedRoute.slot(src);
            // Consume this validated physical allocation across outbox slots.
            while(slot>=0&&left>0){
                int free=bag.nextSlot(home.upgrades);
                int room=free>=0?wanted.getMaxStackSize():0;
                for(int k=0;k<Cargo.MAX_SLOTS;k++)if(job.owns(k)){
                    var old=bag.pack.getItem(k);
                    if(ItemStack.isSameItemSameComponents(old,wanted))room+=old.getMaxStackSize()-old.getCount();
                }
                if(room<=0)break;
                var stack=src.out.removeItem(slot,Math.min(left,room));
                if(stack.isEmpty())break;
                left-=stack.getCount();
                mergeLoad(job,bag,free,stack);
                slot=SeedRoute.slot(src);
            }
            if(left!=0)return replan(home,job,p,c,i,now);
            release(job,src);
            job.stops.removeIf(stop->stop.site==src);
            if(job.joined())job.aim(c.blockPosition());
            else{
                if(!job.combined.isEmpty()){
                    int loaded=0;
                    for(int k=0;k<Cargo.MAX_SLOTS;k++)if(job.owns(k)){
                        var stack=bag.pack.getItem(k);
                        if(ItemStack.isSameItemSameComponents(stack,job.combined))loaded+=stack.getCount();
                    }
                    if(loaded<job.combined.getCount())return replan(home,job,p,c,i,now);
                }
                clearSource(job);job.packed=job.slots!=0;status(job,p,6);
            }
            home.setChanged();return 21;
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
                var ticket=job.view(p);
                int limit=want.isEmpty()?0:withdrawable(level,home,job,want,want.getCount());
                int result=limit<=0||limit<ticket.minimum(want)?-1:bag.fetch(home,level,c,want,limit);
                gatheringItem[i]=result==0?want:null;
                if(result==0)return 20;
                if(result>0){
                    job.slots|=1<<slot;job.rackLoad=true;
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
                var note=o.view(p);
                var before=o.wall(note);
                for(int k=0;k<Cargo.MAX_SLOTS;k++)if(o.owns(k)){
                    var stack=bag.pack.getItem(k);
                    if(stack.isEmpty())continue;
                    int demand=note.batch(stack);
                    if(demand<=0)continue;
                    // Count this ticket's matching slots together. A supplier
                    // can split one batch across stacks (e.g. 64 + 1).
                    int available=0;
                    for(int j=k;j<Cargo.MAX_SLOTS;j++)if(o.owns(j)){
                        var part=bag.pack.getItem(j);
                        if(ItemStack.isSameItemSameComponents(part,stack))available+=part.getCount();
                    }
                    int limit=Math.min(available,demand);
                    int room=Cargo.reserve(new ArrayList<>(p.in.getItems()),stack.copyWithCount(limit));
                    if(room<note.minimum(stack)){blocked=true;continue;}
                    int allowed=BatchPolicy.fit(stack.getMaxStackSize(),demand,room,note.exact(stack));
                    var sample=stack.copyWithCount(1);
                    int moved=0;
                    for(int j=k;j<Cargo.MAX_SLOTS&&moved<allowed;j++)if(o.owns(j)){
                        var part=bag.pack.getItem(j);
                        if(!ItemStack.isSameItemSameComponents(part,sample))continue;
                        int n=Math.min(allowed-moved,part.getCount());
                        int accepted=n-p.in.addItem(part.copyWithCount(n)).getCount();
                        part.shrink(accepted);moved+=accepted;
                        if(accepted<n){blocked=true;break;}
                    }
                    if(moved>0){
                        note.apply(sample,moved);
                        if(o.split()){
                            var row=p.notes[o.slot].row(o.id);
                            row.remaining=note.remaining;
                            System.arraycopy(note.keep,0,row.keep,0,row.keep.length);
                        }
                        p.delivered(note,now);
                        o.partialAt=now+BatchPolicy.WAIT;
                        p.setChanged();
                    }
                }
                if(Order.needsReport(before,note))delivered(o,i,p,before.save(level.registryAccess()));
                if(p.notes[o.slot].done())p.edit(o.slot,ItemStack.EMPTY);
                if(note.done())it.remove();
            }
            o.release(i);o.retry=now+(arrival>0?20:80);
            status(o,p,blocked?4:2);
        }
        home.setChanged();
        // Papers weigh nothing. Take them at the current stop, but do not
        // take a detour or visit the board while deliveries remain.
        if(arrival>0)c.patrol.pickupHere(home,c,i,p,board,now);
        if(more(i))return 21;
        if(reporting(i)||orders.stream().anyMatch(o->o.messenger==i))return 19;
        if(arrival>0&&Shift.stage(level.getDayTime())==0)c.patrol.planPickup(home,c,i,sites,board,now,job.box,home.getBlockPos());
        if(c.patrol.collecting())return 21;
        c.patrol.abortSupply(c,home.hall(),i,now);
        return 14;
    }
}
