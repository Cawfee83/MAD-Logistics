package com.cawfee83.logistics;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.phys.Vec3;

final class MailMenu extends AbstractContainerMenu {
    static final int OUT=9, PAPERS=OUT+MailSignal.SLOTS, PLAYER=PAPERS+MailSignal.REQUESTS;
    private final Mailbox.Post post;
    private final SimpleContainerData data=new SimpleContainerData(70);
    // Display-only samples. Never rotate the actual paper or its ticket.
    private final SimpleContainer orders=new SimpleContainer(4);
    private final OrderNote[] lastNote=new OrderNote[4];
    private final int[] lastRevision=new int[4];
    private final int[][] lastTransit=new int[4][];
    private long next;
    MailMenu(int id,Inventory inv,RegistryFriendlyByteBuf buf){this(id,inv,(Mailbox.Post)null);}
    MailMenu(int id,Inventory inv,Mailbox.Post post){
        super(Logistics.MAIL_MENU.get(),id);
        this.post=post;
        var out=post==null?new SimpleContainer(OUT):post.out;
        var in=post==null?new SimpleContainer(MailSignal.SLOTS):post.in;
        for(int i=0;i<OUT;i++)addSlot(new Slot(out,i,12+i*18,56));
        for(int i=0;i<MailSignal.SLOTS;i++)addSlot(new Slot(in,i,186+i*18,56));
        for(int i=0;i<4;i++)addSlot(new Slot(orders,i,12+i*20,96){
            @Override public boolean mayPickup(Player p){return false;}
            @Override public boolean mayPlace(ItemStack s){return false;}
        });
        for(int row=0;row<4;row++)for(int x=0;x<9;x++)
            addSlot(new Slot(inv,row==3?x:9+row*9+x,72+x*18,row==3?199:141+row*18));
        addDataSlots(data);
        if(post!=null){post.open(true);refresh();}
    }
    private void refresh(){
        if(post!=null)data.set(69,post.pending()?1:0);
        if(post!=null)for(int i=0;i<4;i++){
            data.set(65+i,post.phases[i]);
            var note=post.notes[i];
            if(note==null){
                if(!orders.getItem(i).isEmpty())orders.setItem(i,ItemStack.EMPTY);
                continue;
            }
            if(!(post.getLevel() instanceof ServerLevel server))continue;
            var transit=new int[note.lines.size()];
            var owner=post.owner[i];
            if(owner!=null&&server.hasChunkAt(owner)&&server.getBlockEntity(owner) instanceof Warehouse.Record home)
                home.crew.orders.transit(home,post,i,transit);
            if(lastNote[i]==note&&lastRevision[i]==note.revision&&java.util.Arrays.equals(lastTransit[i],transit))continue;
            lastNote[i]=note;lastRevision[i]=note.revision;lastTransit[i]=transit;
            var paper=new ItemStack(Items.PAPER);
            var tag=note.save(server.registryAccess());
            tag.putIntArray("Transit",transit);
            paper.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
            orders.setItem(i,paper);
        }
        if(post==null||!(post.getLevel() instanceof ServerLevel level)||level.getGameTime()<next)return;
        next=level.getGameTime()+10;
        String label=post.assignment;
        for(int i=0;i<64;i++)data.set(i+1,i<label.length()?label.charAt(i):0);
        var root=HallProtection.get(level).nearestWarehouse(level,post.getBlockPos());
        data.set(0,root==null?0:1+(int)Math.ceil(Math.sqrt(root.distSqr(post.getBlockPos()))));
    }
    String assignment(){
        var text=new StringBuilder();
        for(int i=1;i<=64&&data.get(i)!=0;i++)text.append((char)data.get(i));
        return text.toString();
    }
    int distance(){return data.get(0)-1;}
    int phase(int i){return data.get(65+i);}
    boolean pickup(){return data.get(69)!=0;}
    @Override public void broadcastChanges(){refresh();super.broadcastChanges();}
    @Override public boolean stillValid(Player p){
        return post==null||!post.isRemoved()&&p.level()==post.getLevel()&&!p.isSpectator()
            &&p.distanceToSqr(Vec3.atCenterOf(post.getBlockPos()))<=64&&p.level().mayInteract(p,post.getBlockPos());
    }
    @Override public void removed(Player p){
        super.removed(p);
        if(post!=null)post.open(false);
    }
    @Override public void clicked(int index,int button,ClickType type,Player p){
        if(index>=PAPERS&&index<PLAYER){
            if(post!=null&&stillValid(p)&&type==ClickType.PICKUP){
                var sample=getCarried();
                if(button==1&&sample.isEmpty())post.edit(index-PAPERS,ItemStack.EMPTY);
                else if(button==0&&!sample.isEmpty()){
                    int i=index-PAPERS;
                    var note=post.notes[i];
                    if(note==null){post.edit(i,sample.copy());post.drafting[i]=true;post.refresh();}
                    else if(note.key.isEmpty()&&post.tickets[i]==null&&note.add(sample,sample.getCount())){
                        note.revision++;post.drafting[i]=true;post.setChanged();post.refresh();
                    }
                }
                broadcastChanges();
            }
            return;
        }
        super.clicked(index,button,type,p);
    }
    @Override public ItemStack quickMoveStack(Player p,int i){
        if(i<0||i>=slots.size()||i>=PAPERS&&i<PLAYER||!stillValid(p))return ItemStack.EMPTY;
        var slot=getSlot(i);
        var stack=slot.getItem();
        if(stack.isEmpty())return ItemStack.EMPTY;
        var before=stack.copy();
        if(!(i<PAPERS?moveItemStackTo(stack,PLAYER,slots.size(),true):moveItemStackTo(stack,0,OUT,false)))return ItemStack.EMPTY;
        if(stack.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
        return before;
    }
}
