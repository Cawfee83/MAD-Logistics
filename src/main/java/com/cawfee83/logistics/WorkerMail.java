package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Optional worker bridge. Resolve the live assignment again at every handoff. */
public final class WorkerMail {
    private WorkerMail(){}
    static Mailbox.Post find(BlockEntity worker){
        if(worker.isRemoved()||!(worker.getLevel() instanceof ServerLevel level)
            ||level.getBlockEntity(worker.getBlockPos())!=worker)return null;
        return MailDirectory.get(level).assigned(worker.getBlockPos());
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
    public static boolean mineList(BlockEntity worker,BlockPos address,List<List<ItemStack>> rows,
                                   int[] amounts,boolean post){
        return updateMine(worker,address,rows,amounts,post,false);
    }
    public static boolean trimMine(BlockEntity worker,BlockPos address,List<List<ItemStack>> rows,int[] amounts){
        return updateMine(worker,address,rows,amounts,true,true);
    }
    private static boolean updateMine(BlockEntity worker,BlockPos address,List<List<ItemStack>> rows,int[] amounts,boolean post,boolean trim){
        var p=find(worker);
        if(p==null||!p.getBlockPos().equals(address)||rows.size()!=amounts.length||rows.size()>256)return false;
        int slot=-1;
        for(int i=0;i<p.notes.length;i++){
            if(p.notes[i]!=null&&"mine_supplies".equals(p.notes[i].key)){slot=i;break;}
            if(slot<0&&!p.drafting[i]&&p.notes[i]==null)slot=i;
        }
        if(slot<0)return false;
        var old=p.notes[slot];
        OrderNote next=null;
        for(int i=0;i<amounts.length;i++){
            var choices=rows.get(i);
            if(choices.isEmpty()||amounts[i]<=0||choices.stream().anyMatch(ItemStack::isEmpty))return false;
            var line=new OrderNote(next==null?"mine_supplies":"",amounts[i],choices,
                choices.stream().mapToInt(ItemStack::getCount).toArray(),new int[choices.size()]);
            for(var stack:p.in.getItems())if(!stack.isEmpty())line.apply(stack,stack.getCount());
            if(trim){
                if(old==null)return false;
                OrderNote prior=null;
                for(var row:old.lines)if(row.index(choices.getFirst())==0){prior=row;break;}
                if(prior==null)continue;
                int cap=prior.need(0);
                line.remaining=(int)Math.min(line.remaining,(long)cap*line.value[0]);
            }
            if(line.done())continue;
            if(next==null)next=line;else next.lines.add(line);
        }
        if((old==null&&p.defer(next))||sameMineOrder(old,next))return false;
        if(trim){revise(p,slot,next);return true;}
        if(post){
            if(old==null||next==null)p.write(slot,next);
            else{
                next.revision=old.revision+1;
                p.notes[slot]=next;
                p.requests.setItem(slot,next.options.getFirst().copy());
                p.setChanged();p.refresh();
            }
        }
        return true;
    }
    static boolean sameMineOrder(OrderNote a,OrderNote b){
        if(a==null||b==null)return a==b;
        if(a.lines.size()!=b.lines.size())return false;
        for(int i=0;i<a.lines.size();i++){
            var x=a.lines.get(i);var y=b.lines.get(i);
            if(x.remaining!=y.remaining||!Arrays.equals(x.value,y.value))return false;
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
        int slot=-1;
        for(int i=0;i<p.notes.length;i++){
            if(p.notes[i]==null){if(slot<0&&!p.drafting[i])slot=i;}
            else if(p.notes[i].key.equals(key))return false;
        }
        if(slot<0)return false;
        var note=new OrderNote(key,quantities[0],List.of(items.getFirst()),new int[]{1},new int[]{0});
        for(int j=1;j<items.size();j++)if(!note.add(items.get(j),quantities[j]))return false;
        if(p.defer(note))return false;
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
            if(old==null){if(slot<0&&!p.drafting[i])slot=i;continue;}
            // Refill requests share one outstanding balance across all foods.
            if(key.equals("pig_feed")&&old.key.equals(key))return false;
            if(old.key.equals(key)||old.key.equals("legacy")&&key.equals("compost")){
                boolean changed=!key.equals(old.key)||old.options.size()!=choices.size();
                for(var x:choices)if(old.index(x)<0)changed=true;
                if(!MailSignal.revise(p.phases[i],old.remaining,changed?0:total,false,false))return false;
                slot=i;break;
            }
        }
        if(slot<0)return false;
        var note=new OrderNote(key,total,choices,values,keep);
        if(p.notes[slot]==null&&p.defer(note))return false;
        if(post){
            if(p.notes[slot]==null)p.write(slot,note);
            else revise(p,slot,note);
        }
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
            revise(p,i,revised);
        }
    }
    // The root key owns the whole paper. Children (including worker lines) have blank keys.
    public static boolean hasWorkerOrder(BlockEntity worker,String key){
        if(key==null||key.isBlank())return false;
        var p=find(worker);
        if(p!=null)for(var n:p.notes)
            if(n!=null&&(key.equals(n.key)||key.equals("compost")&&n.key.equals("legacy")))return true;
        return false;
    }
    private static void revise(Mailbox.Post p,int slot,OrderNote next){
        var old=p.notes[slot];
        if(old==null||old.key.isBlank()||p.drafting[slot])return;
        if(next==null){p.write(slot,null);return;}
        next.revision=old.revision+1;
        p.notes[slot]=next;
        p.requests.setItem(slot,next.options.getFirst().copy());
        p.setChanged();p.refresh();
    }
    public static void trimFarmer(BlockEntity worker,net.minecraft.world.item.Item seed,int seeds,int meal){
        trimFarmerBeds(worker,java.util.Map.of(seed,seeds),meal);
    }
    public static void trimFarmerBeds(BlockEntity worker,java.util.Map<net.minecraft.world.item.Item,Integer> deficits,int meal){
        var p=find(worker);
        if(p==null)return;
        for(int slot=0;slot<p.notes.length;slot++){
            var old=p.notes[slot];
            if(old==null||!"farmer".equals(old.key))continue;
            OrderNote next=null;
            boolean changed=false;
            for(var line:old.lines){
                var item=line.options.getFirst().getItem();
                int cap=item==Items.BONE_MEAL?meal:deficits.getOrDefault(item,0);
                for(var stack:p.in.getItems())if(stack.is(item))cap=Math.max(0,cap-stack.getCount());
                int left=Math.clamp(cap,0,line.remaining);
                if(left!=line.remaining)changed=true;
                if(left==0)continue;
                var row=new OrderNote(next==null?old.key:"",line.total-line.remaining+left,line.options,line.value,line.keep);
                row.remaining=left;
                if(next==null)next=row;else next.lines.add(row);
            }
            if(changed)revise(p,slot,next);
        }
    }
    public static void trimCompost(BlockEntity worker,int points){
        var p=find(worker);
        if(p==null)return;
        for(int i=0;i<p.notes.length;i++){
            var n=p.notes[i];
            if(n==null||!(n.key.equals("compost")||n.key.equals("legacy")))continue;
            if(points<=0){revise(p,i,null);continue;}
            if(points>=n.remaining)continue;
            var copy=n.snapshot();
            copy.total-=copy.remaining-points;
            copy.remaining=points;
            revise(p,i,copy);
        }
    }
    /** Reduce only a resident farmer’s seed line. Keep delivered credit and
     * the ticket for partial revisions. SupplyBook rechecks wanted() at handoff. */
    public static void trimFarmerSeeds(BlockEntity worker,net.minecraft.world.item.Item seed,int deficit){
        trimSeeds(worker,"farmer",seed,deficit);
    }
    public static void trimPigFeed(BlockEntity worker,int deficit){
        var p=find(worker);
        if(p==null)return;
        for(int i=0;i<p.notes.length;i++){
            var note=p.notes[i];
            if(note==null||!note.key.equals("pig_feed"))continue;
            int want=Math.max(0,deficit);
            for(var stack:p.in.getItems())if(!stack.isEmpty()&&note.index(stack)>=0)
                want=Math.max(0,want-stack.getCount());
            if(want==0){p.write(i,null);continue;}
            if(want>=note.remaining)continue;
            note.total-=note.remaining-want;
            note.remaining=want;
            note.revision++;
            p.setChanged();
        }
    }
    /** One live shopping list per sheep barn. Preview can release stale demand;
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
        int slot=-1;
        for(int i=0;i<p.notes.length;i++){
            if(p.notes[i]!=null&&"sheep_feed".equals(p.notes[i].key)){slot=i;break;}
            if(slot<0&&!p.drafting[i]&&p.notes[i]==null)slot=i;
        }
        if(slot<0)return false;
        var old=p.notes[slot];
        OrderNote next=null;
        boolean additions=false,changed=false;
        int retained=0;
        // Wheat is always first when present, so existing farmer dispatch still works.
        for(int i=-1;i<16;i++){
            var item=i<0?Items.WHEAT:DyeItem.byColor(DyeColor.byId(i));
            var sample=new ItemStack(item);
            OrderNote prior=null;
            if(old!=null)for(var line:old.lines)if(line.index(sample)==0){prior=line;break;}
            int left=prior==null?0:prior.remaining;
            int want=i<0?(left>0?wheat:order):dyes[i];
            if(want<=0&&left==0)continue;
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
            for(var stack:p.in.getItems()){
                if(stack.isEmpty())continue;
                for(int k=0;k<options.size();k++)if(ItemStack.isSameItemSameComponents(options.get(k),stack)){
                    want-=MailSignal.credit(want,stack.getCount(),values[k],keep[k]);
                    keep[k]=Math.max(0,keep[k]-stack.getCount());
                    break;
                }
            }
            if(prior!=null&&want>0){
                boolean different=prior.options.size()!=options.size()||!Arrays.equals(prior.keep,keep)
                    ||!Arrays.equals(prior.value,values);
                for(int k=0;!different&&k<options.size();k++)different=prior.index(options.get(k))!=k;
                if(different)changed=true;
            }
            if(i<0&&left>0)want=Math.min(left,want);
            if(want>left){
                additions=true;
                if(!post)want=left;
            }
            if(want!=left)changed=true;
            if(want<=0)continue;
            retained++;
            int credit=prior==null?0:Math.min(Integer.MAX_VALUE-want,prior.total-left);
            var row=new OrderNote(next==null?"sheep_feed":"",want+credit,options,values,keep);
            row.remaining=want;
            if(next==null)next=row;else next.lines.add(row);
        }
        if(old==null&&p.defer(next))return false;
        if(changed||old!=null&&retained!=old.lines.size()){
            if(old==null||next==null)p.write(slot,next);
            else{
                // Keep the ticket. Couriers recheck the revised item balance at handoff.
                next.revision=old.revision+1;
                p.notes[slot]=next;
                p.requests.setItem(slot,next.options.getFirst().copy());
                p.setChanged();
            }
        }
        return additions;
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
        var p=find(worker);
        if(p==null)return;
        for(int slot=0;slot<p.notes.length;slot++){
            var note=p.notes[slot];
            if(note==null||!note.key.equals(key))continue;
            for(var line:note.lines){
                var sample=line.options.getFirst();
                if(key.equals("sheep_feed")&&sample.getItem()!=seed)continue;
                if(sample.getItem()==net.minecraft.world.item.Items.BONE_MEAL||line.remaining==0)continue;
                int wanted=sample.getItem()==seed?Math.max(0,deficit):0;
                for(var stack:p.in.getItems())if(stack.getItem()==seed)wanted=Math.max(0,wanted-stack.getCount());
                if(wanted>=line.remaining)continue;
                if(wanted==0){
                    // Drop the resolved line rather than crediting a fictitious delivery.
                    // Preserve an outstanding bone meal line, even if seed was the header.
                    OrderNote next=null;
                    for(var other:note.lines)if(other!=line&&other.remaining>0){
                        var copy=new OrderNote(next==null?key:"",other.total,other.options,other.value,other.keep);
                        copy.remaining=other.remaining;
                        if(next==null)next=copy;else next.lines.add(copy);
                    }
                    if(next==null)p.write(slot,null);
                    else{
                        next.revision=note.revision+1;
                        p.notes[slot]=next;
                        p.requests.setItem(slot,next.options.getFirst().copy());
                        p.setChanged();
                    }
                }else{
                    line.total-=line.remaining-wanted;
                    line.remaining=wanted;
                    note.revision++;
                    p.setChanged();
                }
                break;
            }
        }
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
