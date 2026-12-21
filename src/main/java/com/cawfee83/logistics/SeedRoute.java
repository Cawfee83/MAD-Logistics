package com.cawfee83.logistics;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Short-lived supplier letter. The original saved order owns the debt.
 * Expired letters leave physical outbox goods available for ordinary pickup. */
public final class SeedRoute {
    private BlockPos farm,destination;
    private int line;
    private long advertised,expires;
    private UUID ticket;
    private int count;
    private boolean posted;
    boolean claimed(long now){return ticket!=null&&now<expires;}
    boolean owns(UUID id,long now){return claimed(now)&&id.equals(ticket);}
    boolean available(long now){return now<advertised&&!claimed(now);}
    void claim(UUID id,int amount,long now,BlockPos box,int slot){
        destination=box;line=slot;
        ticket=id;count=amount;posted=false;expires=now+800;
    }
    void post(long now){posted=true;expires=now+2400;}
    void release(){ticket=null;posted=false;}
    static boolean seed(ItemStack s){
        return s.is(Items.WHEAT_SEEDS)&&ItemStack.isSameItemSameComponents(s,new ItemStack(Items.WHEAT_SEEDS));
    }
    static int slot(Mailbox.Post p){
        for(int i=0;i<p.out.getContainerSize();i++)if(seed(p.out.getItem(i)))return i;
        return -1;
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
        r.count=Math.min(r.count,target.notes[r.line].wanted(new ItemStack(Items.WHEAT_SEEDS)));
        if(r.count<32){r.release();p.refresh();return 0;}
        for(int i=0;i<p.out.getContainerSize();i++)if(p.out.getItem(i).isEmpty()){
            if(batch.isEmpty())return r.count;
            if(!seed(batch)||batch.getCount()!=r.count)return 0;
            if(put)p.out.setItem(i,batch.copy());
            return r.count;
        }
        return 0;
    }
}
