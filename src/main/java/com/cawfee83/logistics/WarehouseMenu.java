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
    private final ContainerData data=new SimpleContainerData(18);
    static final int SHOW=0,HIDE=1,PREV=2,NEXT=3;
    private final RequestList requests=new RequestList();
    private final net.minecraft.world.SimpleContainer display=new net.minecraft.world.SimpleContainer(RequestList.SIZE);
    final boolean board;
    private boolean watching;
    private int page;
    private long refreshAt;
    int page(){return data.get(15);}
    int pages(){return Math.max(1,data.get(16));}
    int papers(){return data.get(17);}
    ItemStack row(int i){return display.getItem(i);}
    private void updateRequests(){
        if(!watching||controller==null||!(controller.getLevel() instanceof net.minecraft.server.level.ServerLevel level))return;
        if(level.getGameTime()<refreshAt)return;
        refreshAt=level.getGameTime()+10;
        requests.read(controller,level);
        page=Math.clamp(page,0,requests.pages()-1);
        data.set(15,page);data.set(16,requests.pages());data.set(17,requests.papers());
        for(int i=0;i<RequestList.SIZE;i++)display.setItem(i,requests.display(level,page*RequestList.SIZE+i));
    }
    @Override public boolean clickMenuButton(Player player,int action){
        if(controller==null||!stillValid(player))return false;
        if(action==SHOW){watching=true;page=0;}
        else if(action==HIDE){watching=false;return true;}
        else if(watching&&action==PREV)page=Math.max(0,page-1);
        else if(watching&&action==NEXT)page=Math.min(page+1,pages()-1);
        else return false;
        refreshAt=0;
        return true;
    }
    // These slots transport display data only, including for creative players.
    @Override public void clicked(int index,int button,ClickType type,Player player){}
    private long next;
    WarehouseMenu(int id,Inventory inv,RegistryFriendlyByteBuf buf){this(id,buf.readBlockPos(),null,buf.readBoolean());}
    WarehouseMenu(int id,Inventory inv,Warehouse.Record be){this(id,be.getBlockPos(),be,false);}
    WarehouseMenu(int id,Inventory inv,Warehouse.Record be,boolean board){this(id,be.getBlockPos(),be,board);}
    private WarehouseMenu(int id,BlockPos p,Warehouse.Record be,boolean board){
        super(Logistics.MENU.get(),id);
        controller=be;pos=p;this.board=board;watching=board;
        for(int i=0;i<RequestList.SIZE;i++)addSlot(new Slot(display,i,-1000,-1000){
            @Override public boolean isActive(){return false;}
            @Override public boolean mayPickup(Player player){return false;}
            @Override public boolean mayPlace(ItemStack stack){return false;}
        });
        refresh();updateRequests();addDataSlots(data);
    }
    int value(int i){return data.get(i);}
    private void refresh(){
        if(controller==null)return;
        var l=controller.getLevel();
        if(l==null||l.getGameTime()<next)return;
        next=l.getGameTime()+10;
        var h=controller.hall();
        int[] rows=new int[8];
        int count=h.scan(l,rows);
        int mask=0;
        for(int i=0;i<4;i++){
            data.set(11+i,controller.crew.status[i]);
            var hook=Crew.hook(h,i);
            if(!l.hasChunkAt(hook)){count=-1;continue;}
            var s=l.getBlockState(hook);
            if(controller.crew.away(i)||s.is(Logistics.STAND.get())&&s.getValue(Logistics.Hook.PACKED))mask|=1<<i;
        }
        for(int i=0;i<8;i++)data.set(i,rows[i]);
        data.set(8,count);data.set(9,mask);
        data.set(10,l.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK)?1:0);
    }
    @Override public void broadcastChanges(){refresh();updateRequests();super.broadcastChanges();}
    @Override public boolean stillValid(Player p){
        return controller==null||controller.built&&!controller.isRemoved()&&p.level()==controller.getLevel()
            &&p.distanceToSqr(Vec3.atCenterOf(pos))<=64;
    }
    @Override public ItemStack quickMoveStack(Player player,int index){return ItemStack.EMPTY;}
}
