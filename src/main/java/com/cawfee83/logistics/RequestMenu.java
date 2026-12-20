package com.cawfee83.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class RequestMenu extends AbstractContainerMenu {
    private final Warehouse.Record controller;
    private final BlockPos pos;
    private final ContainerData data=new SimpleContainerData(3);
    static final int PREV=0,NEXT=1;
    private final RequestList requests=new RequestList();
    private final net.minecraft.world.SimpleContainer display=new net.minecraft.world.SimpleContainer(RequestList.SIZE);
    private int page;
    private long refreshAt;
    int page(){return data.get(0);}
    int pages(){return Math.max(1,data.get(1));}
    int papers(){return data.get(2);}
    ItemStack row(int i){return display.getItem(i);}
    private void updateRequests(){
        if(controller==null||!(controller.getLevel() instanceof net.minecraft.server.level.ServerLevel level))return;
        if(level.getGameTime()<refreshAt)return;
        refreshAt=level.getGameTime()+10;
        requests.read(controller,level);
        page=Math.clamp(page,0,requests.pages()-1);
        data.set(0,page);data.set(1,requests.pages());data.set(2,requests.papers());
        for(int i=0;i<RequestList.SIZE;i++)display.setItem(i,requests.display(level,page*RequestList.SIZE+i));
    }
    @Override public boolean clickMenuButton(Player player,int action){
        if(controller==null||!stillValid(player))return false;
        if(action==PREV)page=Math.max(0,page-1);
        else if(action==NEXT)page=Math.min(page+1,pages()-1);
        else return false;
        refreshAt=0;
        return true;
    }
    // These slots transport display data only, including for creative players.
    @Override public void clicked(int index,int button,ClickType type,Player player){}
    RequestMenu(int id,Inventory inv,RegistryFriendlyByteBuf buf){this(id,buf.readBlockPos(),null);}
    RequestMenu(int id,Inventory inv,Warehouse.Record home){this(id,home.hall().board(),home);}
    private RequestMenu(int id,BlockPos p,Warehouse.Record be){
        super(Logistics.REQUEST_MENU.get(),id);
        controller=be;pos=p;
        for(int i=0;i<RequestList.SIZE;i++)addSlot(new Slot(display,i,-1000,-1000){
            @Override public boolean isActive(){return false;}
            @Override public boolean mayPickup(Player player){return false;}
            @Override public boolean mayPlace(ItemStack stack){return false;}
        });
        updateRequests();addDataSlots(data);
    }
    @Override public void broadcastChanges(){updateRequests();super.broadcastChanges();}
    @Override public boolean stillValid(Player p){
        return controller==null||controller.built&&!controller.isRemoved()&&p.level()==controller.getLevel()
            &&p.level().hasChunkAt(pos)&&p.level().getBlockState(pos).is(Logistics.BOARD.get())
            &&p.distanceToSqr(Vec3.atCenterOf(pos))<=64;
    }
    @Override public ItemStack quickMoveStack(Player player,int index){return ItemStack.EMPTY;}
}
