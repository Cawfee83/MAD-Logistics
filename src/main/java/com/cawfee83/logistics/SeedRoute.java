package com.cawfee83.logistics;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Short-lived supplier letter. The original saved order owns the debt.
 * Expired letters leave physical outbox goods available for ordinary pickup. */
public final class SeedRoute {
    // Transient offers are quantities above the producer's own reserves.
    // A null snapshot retains compatibility with cropLetter-only workers.
    private java.util.Map<Item,Integer> surplus;
    void advertise(BlockPos owner,java.util.Map<Item,Integer> stock,long now){
        if(!owner.equals(farm)){if(!reservedOutbox())release();farm=owner;}
        surplus=java.util.Map.copyOf(stock);
        advertised=now+400;
    }
    boolean allowsExport(Item item){return surplus!=null&&surplus.containsKey(item);}
    int quantity(Item item){return surplus==null?64:surplus.getOrDefault(item,0);}
    private Item crop=Items.WHEAT_SEEDS;
    ItemStack sample(){return reserved.isEmpty()?new ItemStack(product):reserved.copy();}
    boolean reservedOutbox(){return !reserved.isEmpty();}
    boolean offers(OrderNote note,ItemStack sample){
        if(surplus!=null)return quantity(sample.getItem())>0
            &&ItemStack.isSameItemSameComponents(sample,new ItemStack(sample.getItem()));
        var legacy=offer(note);
        return !legacy.isEmpty()&&ItemStack.isSameItemSameComponents(sample,legacy);
    }
    ItemStack offer(OrderNote note){return offer(note,s->true);}
    ItemStack offer(OrderNote note,java.util.function.Predicate<ItemStack> fits){
        if(surplus!=null){
            for(var row:note.lines)if(row.remaining>0)for(var choice:row.options)
                if(quantity(choice.getItem())>0&&ItemStack.isSameItemSameComponents(choice,new ItemStack(choice.getItem()))
                    &&note.wanted(choice)>0&&fits.test(choice))return choice.copyWithCount(1);
            return ItemStack.EMPTY;
        }
        if(!(note.key.equals("chicken_feed")||note.key.equals("cow_feed")||note.key.equals("pig_feed")||note.key.equals("sheep_feed")))return ItemStack.EMPTY;
        Item food=crop==Items.BEETROOT_SEEDS?Items.BEETROOT:crop;
        if(crop==Items.WHEAT_SEEDS&&(note.key.equals("cow_feed")||note.key.equals("sheep_feed")))food=Items.WHEAT;
        var sample=new ItemStack(food);
        return note.wanted(sample)>0?sample:ItemStack.EMPTY;
    }
    public static ItemStack cropLetter(BlockEntity worker,BlockPos address,ItemStack planting){
        var p=WorkerMail.find(worker);
        if(p==null||!address.equals(p.getBlockPos()))return ItemStack.EMPTY;
        p.seeds.surplus=null;
        Item next=planting.getItem();
        if(next!=Items.WHEAT_SEEDS&&next!=Items.BEETROOT_SEEDS&&next!=Items.POTATO&&next!=Items.CARROT)return ItemStack.EMPTY;
        if(p.seeds.crop!=next){p.seeds.release();p.seeds.crop=next;p.refresh();}
        p.seeds.advertised=worker.getLevel().getGameTime()+400;
        return letter(worker,address);
    }
    private Item product=Items.WHEAT_SEEDS;
    private ItemStack reserved=ItemStack.EMPTY;
    void reserveStack(ItemStack sample){reserved=sample.copyWithCount(1);}
    private BlockPos farm,destination;
    private int line;
    private long advertised,expires;
    private UUID ticket;
    private int count;
    private int minimumPickup=1;
    void renew(long now){expires=Math.max(expires,now+800);}
    int waiting(Mailbox.Post p){
        int n=0;
        for(var stack:p.out.getItems())if(matches(stack))n+=stack.getCount();
        return n;
    }
    boolean ready(Mailbox.Post p,int wanted){
        return wanted>0&&waiting(p)>=Math.min(wanted,minimumPickup);
    }
    private boolean posted;
    boolean claimed(long now){return ticket!=null&&now<expires;}
    boolean owns(UUID id,long now){return claimed(now)&&id.equals(ticket);}
    boolean available(long now){return now<advertised&&!claimed(now);}
    void claim(UUID id,int amount,long now,BlockPos box,int slot,Item item){
        claim(id,amount,now,box,slot,item,1);
    }
    void claim(UUID id,int amount,long now,BlockPos box,int slot,Item item,int minimum){
        reserved=ItemStack.EMPTY;
        product=item;minimumPickup=minimum;
        destination=box;line=slot;
        ticket=id;count=amount;posted=false;expires=now+800;
    }
    void post(long now){posted=true;expires=now+2400;}
    void release(){ticket=null;posted=false;reserved=ItemStack.EMPTY;}
    boolean matches(ItemStack s){
        return !s.isEmpty()&&s.is(product)&&ItemStack.isSameItemSameComponents(s,
            reserved.isEmpty()?new ItemStack(product):reserved);
    }
    static int slot(Mailbox.Post p){
        for(int i=0;i<p.out.getContainerSize();i++)if(p.seeds.matches(p.out.getItem(i)))return i;
        return -1;
    }
    public static ItemStack letter(BlockEntity worker,BlockPos address){
        int amount=visit(worker,address,ItemStack.EMPTY,false);
        if(amount<=0)return ItemStack.EMPTY;
        var p=WorkerMail.find(worker);
        return p==null?ItemStack.EMPTY:p.seeds.sample().copyWithCount(Math.min(amount,p.seeds.sample().getMaxStackSize()));
    }
    // A supplier letter reserves a product, never direct access to a chest.
    public static int visit(BlockEntity worker,BlockPos address,ItemStack batch,boolean put){
        var p=WorkerMail.find(worker);
        if(p==null||!address.equals(p.getBlockPos()))return 0;
        var r=p.seeds;
        long now=worker.getLevel().getGameTime();
        if(r.reservedOutbox())return 0;
        if(!worker.getBlockPos().equals(r.farm)){r.release();r.farm=worker.getBlockPos();r.surplus=null;}

        if(!r.claimed(now)||!r.posted)return 0;
        var level=worker.getLevel();
        if(!level.hasChunkAt(r.destination))return 0;
        if(!(level.getBlockEntity(r.destination) instanceof Mailbox.Post target)
            ||target.notes[r.line]==null){
            r.release();p.refresh();return 0;
        }
        var paper=target.notes[r.line];
        var demand=r.ticket.equals(target.tickets[r.line])?paper:paper.isolated(r.ticket);
        if(demand==null){r.release();p.refresh();return 0;}
        r.count=Math.min(r.count,demand.batch(new ItemStack(r.product)));
        if(r.count<=0){r.release();p.refresh();return 0;}
        int waiting=r.waiting(p);
        for(int i=0;i<p.out.getContainerSize();i++)if(p.out.getItem(i).isEmpty()){
            if(batch.isEmpty())return waiting>=Math.min(r.minimumPickup,r.count)?0:r.count-waiting;
            if(!r.matches(batch)||batch.getCount()>batch.getMaxStackSize())return 0;
            if(batch.getCount()>r.count-waiting)return 0;
            if(put)p.out.setItem(i,batch.copy());
            return batch.getCount();
        }
        return 0;
    }
}
