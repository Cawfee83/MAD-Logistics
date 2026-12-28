package com.cawfee83.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class WarehouseMenu extends AbstractContainerMenu {
    private final Warehouse.Record controller;
    private final BlockPos pos;
    private final ContainerData data=new SimpleContainerData(50);
    private long next;
    WarehouseMenu(int id,Inventory inv,RegistryFriendlyByteBuf buf){this(id,buf.readBlockPos(),null);}
    WarehouseMenu(int id,Inventory inv,Warehouse.Record be){this(id,be.getBlockPos(),be);}
    private WarehouseMenu(int id,BlockPos p,Warehouse.Record be){
        super(Logistics.MENU.get(),id);
        controller=be;pos=p;refresh();addDataSlots(data);
    }
    int value(int i){return data.get(i);}
    private void refresh(){
        if(controller==null)return;
        var l=controller.getLevel();
        if(l==null||l.getGameTime()<next)return;
        next=l.getGameTime()+10;
        var h=controller.hall();
        int[] rows=new int[8];
        int[] used=new int[32];
        int count=h.scan(l,rows,used);
        data.set(49,controller.networked?1:0);
        data.set(48,h.tower()?1:0);
        for(int i=0;i<32;i++)data.set(16+i,used[i]);
        int mask=0;
        for(int i=0;i<4;i++){
            data.set(11+i,controller.crew.status[i]);
            var hook=Crew.hook(h,i);
            if(!l.hasChunkAt(hook)){count=-1;continue;}
            var s=l.getBlockState(hook);
            if(controller.crew.away(i)||s.is(Logistics.STAND.get())&&s.getValue(Logistics.Hook.PACKED))mask|=1<<i;
        }
        for(int i=0;i<8;i++)data.set(i,rows[i]);
        data.set(15,controller.upgrades);
        data.set(8,count);data.set(9,mask);
        data.set(10,l.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK)?1:0);
    }
    @Override public void broadcastChanges(){refresh();super.broadcastChanges();}
    @Override public boolean stillValid(Player p){
        return controller==null||controller.built&&!controller.isRemoved()&&p.level()==controller.getLevel()
            &&p.distanceToSqr(Vec3.atCenterOf(pos))<=64;
    }
    @Override public boolean clickMenuButton(Player p,int id){
        if(id==1&&controller!=null&&stillValid(p)&&controller.canUpgrade(p)&&controller.owner!=null){
            controller.networked=!controller.networked;
            controller.setChanged();next=0;refresh();return true;
        }
        if(id!=0||controller==null||!stillValid(p)||!controller.canUpgrade(p))return false;
        controller.removeUpgrade(p);next=0;refresh();return true;
    }
    @Override public ItemStack quickMoveStack(Player player,int index){return ItemStack.EMPTY;}
}
