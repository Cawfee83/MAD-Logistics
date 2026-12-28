package com.cawfee83.logistics;

import java.util.*;
import java.util.function.ToIntFunction;
import net.minecraft.world.item.Item;
import com.cawfee83.mad_core.logistics.WorkerDemand;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Optional worker bridge. Resolve the live assignment again at every handoff. */
public final class WorkerMail {
    /** Snapshot the same loaded double-chest halves used by the courier. */
    public static Map<Item,Integer> warehouseStock(BlockEntity worker,UUID owner,Set<BlockPos> local){
        if(worker.isRemoved()||!(worker.getLevel() instanceof ServerLevel level))return Map.of();
        var root=HallProtection.get(level).nearestWarehouse(level,worker.getBlockPos());
        if(root==null||!level.hasChunkAt(root)||!(level.getBlockEntity(root) instanceof Warehouse.Record hall)
            ||!hall.built||hall.owner!=null&&!hall.owner.equals(owner))return Map.of();
        Map<Item,Integer> counts=new HashMap<>();
        var racks=Cargo.racks(level,hall.hall());
        var excluded=new HashSet<ChestVisits.Pair>();
        for(var rack:racks)if(rack.chest() instanceof BlockEntity chest&&local.contains(chest.getBlockPos()))excluded.add(rack.pair());
        for(var rack:racks){
            if(excluded.contains(rack.pair()))continue;
            for(int slot=0;slot<rack.chest().getContainerSize();slot++){
                var stack=rack.chest().getItem(slot);
                if(!stack.isEmpty())counts.merge(stack.getItem(),stack.getCount(),(a,b)->(int)Math.min(Integer.MAX_VALUE,(long)a+b));
            }
        }
        return counts;
    }

    private WorkerMail(){}
    static Mailbox.Post find(BlockEntity worker){
        if(worker.isRemoved()||!(worker.getLevel() instanceof ServerLevel level)
            ||level.getBlockEntity(worker.getBlockPos())!=worker)return null;
        return MailDirectory.get(level).assigned(worker.getBlockPos());
    }
    // Evaluate the producer's policy synchronously. Never retain a controller
    // reference or callback. Zero marks an allowed export already in transit.
    public static void advertiseProducts(BlockEntity worker,BlockPos address,Map<net.minecraft.world.item.Item,Integer> stock,
            java.util.function.Predicate<net.minecraft.world.item.Item> product){
        var post=find(worker);
        if(post==null||!post.getBlockPos().equals(address))return;
        var allowed=new java.util.HashMap<>(stock);
        for(var stack:post.out.getItems())if(!stack.isEmpty()&&product.test(stack.getItem()))
            allowed.putIfAbsent(stack.getItem(),0);
        advertiseSurplus(worker,address,allowed);
    }
    public static void advertiseSurplus(BlockEntity worker,BlockPos address,Map<net.minecraft.world.item.Item,Integer> stock){
        var post=find(worker);
        if(post==null||!post.getBlockPos().equals(address))return;
        long now=worker.getLevel().getGameTime();
        post.seeds.advertise(worker.getBlockPos(),stock,now);
        if(post.seeds.claimed(now)&&SeedRoute.slot(post)<0&&post.seeds.quantity(post.seeds.sample().getItem())==0){
            post.seeds.release();
            post.refresh();
        }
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
    // A mine sends the current shortfall after local supplies. Each sample's
    // count is its credit (one coal can make four torches). Only a physical
    // visit may add work. Keep the UUID so packed goods remain reservations.
    public static boolean separatePapers(){return true;}
    public static boolean mineList(BlockEntity worker,BlockPos address,List<List<ItemStack>> rows,
                                   int[] amounts,boolean post){
        return updateChoices(worker,address,"mine_supplies",rows,amounts,post,false);
    }
    public static boolean trimMine(BlockEntity worker,BlockPos address,List<List<ItemStack>> rows,int[] amounts){
        return updateChoices(worker,address,"mine_supplies",rows,amounts,true,true);
    }
    /** One reusable tool, even when the player leaves a stack in the inbox. */
    public static boolean caretakerBucket(BlockEntity worker,BlockPos address,boolean take){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address))return false;
        var sample=new ItemStack(Items.BUCKET);
        for(int i=0;i<p.in.getContainerSize();i++){
            if(ItemStack.isSameItemSameComponents(sample,p.in.getItem(i)))
                return !take||!p.in.removeItem(i,1).isEmpty();
        }
        return false;
    }
    public static void reviewCaretakerBucket(BlockEntity worker,boolean needed){
        review(worker,"guardian_food",item->item==Items.BUCKET?(needed?1:0):-1,null);
    }
    /** Same physical papers and inbox credit as mine orders, with independent ownership. */
    public static boolean caretakerList(BlockEntity worker,BlockPos address,List<List<ItemStack>> rows,int[] amounts,boolean post,boolean trim){
        return updateChoices(worker,address,"guardian_food",rows,amounts,post,trim);
    }
    private static boolean updateChoices(BlockEntity worker,BlockPos address,String key,List<List<ItemStack>> rows,int[] amounts,boolean post,boolean trim){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address)||rows.size()!=amounts.length||rows.size()>256)return false;
        var papers=new Papers(p,key);
        var inbox=new OrderReview(p.in.getItems());
        for(int i=0;i<amounts.length;i++){
            var choices=rows.get(i);
            if(choices.isEmpty()||amounts[i]<=0||choices.stream().anyMatch(ItemStack::isEmpty))return false;
            papers.allocate(new OrderNote(key,amounts[i],choices,
                choices.stream().mapToInt(ItemStack::getCount).toArray(),new int[choices.size()]),inbox,trim,!trim);
        }
        return trim?papers.trim():papers.submit(post);
    }
    // Each slot is a separate trip. Existing papers may shrink, but new lines
    // only go onto an unused paper when the worker is physically at the box.
    static final class Papers {
        final Mailbox.Post box;
        final String key;
        final OrderNote[] notes,retained;
        final boolean[] drafting;
        int free=-1;
        OrderNote fresh;
        Papers(Mailbox.Post box,String key){
            this(box,key,box.notes,box.drafting);
        }
        Papers(Mailbox.Post box,String key,OrderNote[] notes,boolean[] drafting){
            this.box=box;this.key=key;this.notes=notes;this.drafting=drafting;
            retained=new OrderNote[notes.length];
            for(int i=0;i<notes.length;i++)if(!drafting[i]&&notes[i]==null){free=i;break;}
        }
        boolean owns(int i){
            return notes[i]!=null&&WorkerDemand.owns(notes[i].key,key,drafting[i]);
        }
        // A ticket stays outstanding through pickup and travel. Only physical
        // delivery lowers remaining, at which point the inbox supplies the credit.
        void allocate(OrderNote demand,OrderReview inbox,boolean trim,boolean offer){
            int live=inbox.apply(demand.remaining,demand.options,demand.value,demand.keep);
            var main=demand.options.getFirst();
            boolean single=key.equals("pig_feed")||key.equals("chicken_feed")||key.equals("compost")||key.equals("legacy");
            boolean pending=false;
            for(int i=0;i<notes.length&&live>0;i++){
                if(!owns(i))continue;
                for(var old:notes[i].lines){
                    if(old.remaining<=0||!single&&old.index(main)!=0)continue;
                    int covered=Math.min(live,old.remaining);
                    if(covered==0)break;
                    if(trim){
                        int delivered=old.total-old.remaining;
                        var row=new OrderNote(key,delivered+covered,demand.options,demand.value,demand.keep);
                        row.remaining=covered;
                        add(i,row);
                    }
                    live-=covered;
                    pending=true;
                    // A local reserve applies once across the outstanding papers.
                    Arrays.fill(demand.keep,0);
                }
            }
            if(!offer||live<=0)return;
            long batch=(long)((main.getMaxStackSize()+1)/2)*demand.value[0];
            if(pending&&live<batch)return;
            add(-1,new OrderNote(key,live,demand.options,demand.value,demand.keep));
        }
        void add(int slot,OrderNote line){
            if(slot<0){
                if(fresh==null)fresh=line;else fresh.lines.add(line);
            }else if(retained[slot]==null)retained[slot]=line;
            else retained[slot].lines.add(line);
        }
        boolean trim(){
            boolean changed=false;
            for(int i=0;i<retained.length;i++)if(owns(i)&&!sameOrder(box.notes[i],retained[i])){
                revise(box,i,key,retained[i]);changed=true;
                if(free<0&&box.notes[i]==null)free=i;
            }
            return changed;
        }
        boolean submit(boolean post){
            if(free<0||fresh==null||box.defer(fresh))return false;
            if(post)box.write(free,fresh);
            return true;
        }
    }
    static boolean sameOrder(OrderNote a,OrderNote b){
        if(a==null||b==null)return a==b;
        if(a.lines.size()!=b.lines.size())return false;
        for(int i=0;i<a.lines.size();i++){
            var x=a.lines.get(i);var y=b.lines.get(i);
            if(x.remaining!=y.remaining||!Arrays.equals(x.keep,y.keep)||!Arrays.equals(x.value,y.value))return false;
            for(int k=0;k<x.options.size();k++)if(y.index(x.options.get(k))!=k)return false;
        }
        return true;
    }
    /** Exact shopping list: all lines required, quantities independent of stack sizes. */
    public static boolean requestList(BlockEntity worker,BlockPos address,String key,
            List<ItemStack> items,int[] quantities,boolean post){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address)||key.isBlank()||items.isEmpty()
            ||items.size()!=quantities.length||items.getFirst().isEmpty()||quantities[0]<=0)return false;
        var papers=new Papers(p,key);
        var inbox=new OrderReview(p.in.getItems());
        for(int i=0;i<items.size();i++){
            var item=items.get(i);
            if(item.isEmpty()||quantities[i]<=0)return false;
            papers.allocate(new OrderNote(key,quantities[i],List.of(item),new int[]{1},new int[]{0}),inbox,false,true);
        }
        return papers.submit(post);
    }
    /** The key identifies the supply group across separate physical papers. */
    public static boolean requestOrder(BlockEntity worker,BlockPos address,String key,int total,
            List<ItemStack> choices,int[] values,int[] keep,boolean post){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address)||key.isBlank()||total<=0||choices.isEmpty()
            ||choices.size()!=values.length||values.length!=keep.length)return false;
        for(int i=0;i<values.length;i++)if(values[i]<=0||keep[i]<0||choices.get(i).isEmpty())return false;
        var papers=new Papers(p,key);
        // Old compost papers predate named ownership. Let them finish before switching.
        if(key.equals("compost"))for(var old:p.notes)if(old!=null&&old.key.equals("legacy"))return false;
        papers.allocate(new OrderNote(key,total,choices,values,keep),new OrderReview(p.in.getItems()),false,true);
        return papers.submit(post);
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
            if(size==0||old.done()){revise(p,i,old.key,null);continue;}
            var revised=new OrderNote(old.key,old.total,kept,
                Arrays.copyOf(values,size),Arrays.copyOf(keep,size));
            revised.remaining=old.remaining;
            revised.revision=old.revision+1;
            revise(p,i,old.key,revised);
        }
    }
    // The root key owns the whole paper. Children (including worker lines) have blank keys.
    /** Preserve the normal first-order trigger while a partial shipment is open. */
    public static boolean pendingLine(BlockEntity worker,String key,ItemStack sample){
        var p=find(worker);
        if(p==null||sample.isEmpty())return false;
        for(int i=0;i<p.notes.length;i++){
            var note=p.notes[i];
            if(note==null||!WorkerDemand.owns(note.key,key,p.drafting[i]))continue;
            for(var line:note.lines)if(line.remaining>0&&
                (key.equals("pig_feed")||key.equals("chicken_feed")||line.index(sample)==0))return true;
        }
        return false;
    }
    public static boolean hasWorkerOrder(BlockEntity worker,String key){
        if(key==null||key.isBlank())return false;
        var p=find(worker);
        if(p!=null)for(var n:p.notes)
            if(n!=null&&(key.equals(n.key)||key.equals("compost")&&n.key.equals("legacy")))return true;
        return false;
    }
    /** Shared entry for current and future workers. A missing or unloaded site is unknown. */
    static void review(BlockEntity worker,String key,ToIntFunction<Item> deficit,ToIntFunction<Item> reserve){
        var p=find(worker);
        if(p==null)return;
        var review=new OrderReview(p.in.getItems());
        for(int slot=0;slot<p.notes.length;slot++){
            var old=p.notes[slot];
            if(old==null)continue;
            String owner="compost".equals(key)&&"legacy".equals(old.key)?"legacy":key;
            if(!WorkerDemand.owns(old.key,owner,p.drafting[slot]))continue;
            var next=review.reduceNext(old,owner,false,deficit,reserve);
            if(!sameOrder(old,next))revise(p,slot,owner,next);
        }
    }

    private static void revise(Mailbox.Post p,int slot,String key,OrderNote next){
        var old=p.notes[slot];
        if(old==null||!WorkerDemand.owns(old.key,key,p.drafting[slot]))return;
        if(next==null){p.write(slot,null);p.refresh();return;}
        if(!key.equals(next.key)&&!("legacy".equals(key)&&"compost".equals(next.key)))return;
        next.inheritClaims(old);
        next.revision=old.revision+1;
        p.notes[slot]=next;
        p.requests.setItem(slot,next.options.getFirst().copy());
        p.setChanged();p.refresh();
    }
    public static void trimFarmer(BlockEntity worker,net.minecraft.world.item.Item seed,int seeds,int meal){
        trimFarmerBeds(worker,java.util.Map.of(seed,seeds),meal);
    }
    public static void trimFarmerBeds(BlockEntity worker,java.util.Map<net.minecraft.world.item.Item,Integer> deficits,int meal){
        review(worker,"farmer",item->item==Items.BONE_MEAL?meal:deficits.getOrDefault(item,0),null);
    }
    public static void trimCompost(BlockEntity worker,int points){
        review(worker,"compost",item->Math.max(0,points),null);
    }
    /** Reduce only a resident farmer’s seed line. Keep delivered credit and
     * the ticket for partial revisions. SupplyBook rechecks wanted() at handoff. */
    public static void trimFarmerSeeds(BlockEntity worker,net.minecraft.world.item.Item seed,int deficit){
        trimSeeds(worker,"farmer",seed,deficit);
    }
    public static void trimPigFeed(BlockEntity worker,int deficit){
        review(worker,"pig_feed",item->Math.max(0,deficit),null);
    }
    /** Preview can release stale sheep barn demand;
     * only the worker standing at the mailbox may add or increase lines. */
    public static boolean sheepList(BlockEntity worker,BlockPos address,int wheat,int order,int[] dyes,boolean post){
        return sheepMixList(worker,address,wheat,order,dyes,Collections.nCopies(16,List.of()),new int[16],post);
    }
    // Capability marker for barns that offer different dye colors on one line.
    public static boolean sheepBlendList(BlockEntity worker,BlockPos address,int wheat,int order,int[] dyes,
                                         List<List<ItemStack>> options,int[] dyeKeep,boolean post){
        return sheepMixList(worker,address,wheat,order,dyes,options,dyeKeep,post);
    }
    public static boolean sheepMixList(BlockEntity worker,BlockPos address,int wheat,int order,int[] dyes,
                                       List<List<ItemStack>> flowers,int[] dyeKeep,boolean post){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address)||dyes.length!=16||flowers.size()!=16||dyeKeep.length!=16)return false;
        var papers=new Papers(p,"sheep_feed");
        var inbox=new OrderReview(p.in.getItems());
        // Wheat is always first when present, so existing farmer dispatch still works.
        for(int i=-1;i<16;i++){
            var item=i<0?Items.WHEAT:DyeItem.byColor(DyeColor.byId(i));
            var sample=new ItemStack(item);
            int want=i<0?wheat:dyes[i];
            if(want<=0)continue;
            List<ItemStack> alternatives=i<0?List.of():flowers.get(i);
            var options=new ArrayList<ItemStack>();
            options.add(sample);
            options.addAll(alternatives);
            int[] values=new int[options.size()],keep=new int[options.size()];
            values[0]=1;
            if(!alternatives.isEmpty()){
                // Only raw dye must also cover a local dye reserve. Flowers bypass it.
                keep[0]=Math.min(want,Math.max(0,dyeKeep[i]));
                want-=keep[0];
            }
            for(int k=1;k<values.length;k++)values[k]=options.get(k).getCount();
            papers.allocate(new OrderNote("sheep_feed",want,options,values,keep),inbox,true,i>=0||order>0);
        }
        papers.trim();
        return papers.submit(post);
    }
    public static void trimSheepWheat(BlockEntity worker,int deficit){
        trimSeeds(worker,"sheep_feed",net.minecraft.world.item.Items.WHEAT,deficit);
    }
    public static void trimCowWheat(BlockEntity worker,int deficit){
        trimSeeds(worker,"cow_feed",net.minecraft.world.item.Items.WHEAT,deficit);
    }
    public static void trimChickenSeeds(BlockEntity worker,int deficit){
        trimSeeds(worker,"chicken_feed",net.minecraft.world.item.Items.WHEAT_SEEDS,deficit);
    }
    private static void trimSeeds(BlockEntity worker,String key,net.minecraft.world.item.Item seed,int deficit){
        review(worker,key,item->item==seed?Math.max(0,deficit):
            item==Items.BONE_MEAL||key.equals("sheep_feed")||key.equals("cow_feed")?-1:0,null);
    }
    public static boolean waiting(BlockEntity worker){
        var p=find(worker);
        if(p!=null)for(var n:p.notes)if(n!=null&&!n.key.isEmpty())return true;
        return false;
    }
    public static int freeOutgoing(BlockEntity worker,BlockPos address){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address))return 0;
        int free=0;
        for(var s:p.out.getItems())if(s.isEmpty())free++;
        return free;
    }
    public static int send(BlockEntity worker,BlockPos address,ItemStack offer,boolean put){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address)||offer.isEmpty())return 0;
        if(offer.getCount()!=offer.getMaxStackSize())return 0;
        // Do not split the batch over half-full slots or top up a player's partial stack.
        for(int i=0;i<p.out.getContainerSize();i++)if(p.out.getItem(i).isEmpty()){
            if(put)p.out.setItem(i,offer.copy());
            return offer.getCount();
        }
        return 0;
    }
}
