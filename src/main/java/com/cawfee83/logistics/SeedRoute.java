package com.cawfee83.logistics;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Short-lived supplier letter. The original saved order owns the debt.
 * Expired letters leave physical outbox goods available for ordinary pickup. */
public final class SeedRoute {
    private Item crop=Items.WHEAT_SEEDS;
    ItemStack sample(){return new ItemStack(product);}
    ItemStack offer(OrderNote note){
        Item food=crop==Items.BEETROOT_SEEDS?Items.BEETROOT:crop;
        if(crop==Items.WHEAT_SEEDS&&(note.key.equals("cow_feed")||note.key.equals("sheep_feed")))food=Items.WHEAT;
        var sample=new ItemStack(food);
        return note.wanted(sample)>0?sample:ItemStack.EMPTY;
    }
    public static ItemStack cropLetter(BlockEntity worker,BlockPos address,ItemStack planting){
        var p=WorkerMail.find(worker);
        if(p==null||!address.equals(p.getBlockPos()))return ItemStack.EMPTY;
        Item next=planting.getItem();
        if(next!=Items.WHEAT_SEEDS&&next!=Items.BEETROOT_SEEDS&&next!=Items.POTATO&&next!=Items.CARROT)return ItemStack.EMPTY;
        if(p.seeds.crop!=next){p.seeds.release();p.seeds.crop=next;p.refresh();}
        return letter(worker,address);
    }
    private Item product=Items.WHEAT_SEEDS;
    private BlockPos farm,destination;
    private int line;
    private long advertised,expires;
    private UUID ticket;
    private int count;
    private boolean posted;
    boolean claimed(long now){return ticket!=null&&now<expires;}
    boolean owns(UUID id,long now){return claimed(now)&&id.equals(ticket);}
    boolean available(long now){return now<advertised&&!claimed(now);}
    void claim(UUID id,int amount,long now,BlockPos box,int slot,Item item){
        product=item;
        destination=box;line=slot;
        ticket=id;count=amount;posted=false;expires=now+800;
    }
    void post(long now){posted=true;expires=now+2400;}
    void release(){ticket=null;posted=false;}
    boolean matches(ItemStack s){
        return !s.isEmpty()&&s.is(product)&&ItemStack.isSameItemSameComponents(s,new ItemStack(product));
    }
    static int slot(Mailbox.Post p){
        for(int i=0;i<p.out.getContainerSize();i++)if(p.seeds.matches(p.out.getItem(i)))return i;
        return -1;
    }
    public static ItemStack letter(BlockEntity worker,BlockPos address){
        int amount=visit(worker,address,ItemStack.EMPTY,false);
        if(amount<=0)return ItemStack.EMPTY;
        var p=WorkerMail.find(worker);
        return p==null?ItemStack.EMPTY:new ItemStack(p.seeds.product,amount);
    }
    // Called by the resident. Advertise trade only, never chest contents.
    public static int visit(BlockEntity worker,BlockPos address,ItemStack batch,boolean put){
        var p=WorkerMail.find(worker);
        if(p==null||!address.equals(p.getBlockPos()))return 0;
        var r=p.seeds;
        long now=worker.getLevel().getGameTime();
        if(!worker.getBlockPos().equals(r.farm)){r.release();r.farm=worker.getBlockPos();}
        r.advertised=now+400;
        if(!r.claimed(now)||!r.posted||slot(p)>=0)return 0;
        var level=worker.getLevel();
        if(!level.hasChunkAt(r.destination))return 0;
        if(!(level.getBlockEntity(r.destination) instanceof Mailbox.Post target)
            ||!r.ticket.equals(target.tickets[r.line])||target.notes[r.line]==null){
            r.release();p.refresh();return 0;
        }
        r.count=Math.min(r.count,target.notes[r.line].wanted(new ItemStack(r.product)));
        if(r.count<32){r.release();p.refresh();return 0;}
        for(int i=0;i<p.out.getContainerSize();i++)if(p.out.getItem(i).isEmpty()){
            if(batch.isEmpty())return r.count;
            if(!r.matches(batch)||batch.getCount()!=r.count)return 0;
            if(put)p.out.setItem(i,batch.copy());
            return r.count;
        }
        return 0;
    }
}
