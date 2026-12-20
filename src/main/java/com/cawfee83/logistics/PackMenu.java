package com.cawfee83.logistics;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** Only copies are visible to the menu. No click ever reaches the cargo container. */
final class PackMenu extends AbstractContainerMenu {
    private final Courier courier;
    private final SimpleContainer view=new SimpleContainer(2);
    private final SimpleContainerData info=new SimpleContainerData(1);
    PackMenu(int id,Inventory inventory,RegistryFriendlyByteBuf buffer){this(id,(Courier)null);}
    PackMenu(int id,Courier courier){
        super(Logistics.PACK_MENU.get(),id);
        this.courier=courier;
        for(int i=0;i<2;i++)addSlot(new Slot(view,i,73+26*i,48){
            @Override public boolean mayPickup(Player p){return false;}
            @Override public boolean mayPlace(ItemStack item){return false;}
        });
        addDataSlots(info);
        refresh();
    }
    private void refresh(){
        if(courier==null)return;
        var bag=courier.cargo().pack;
        for(int i=0;i<2;i++)if(!ItemStack.matches(view.getItem(i),bag.getItem(i)))
            view.setItem(i,bag.getItem(i).copy());
        info.set(0,courier.activity());
    }
    String activity(){return Shift.STATUS[info.get(0)];}
    @Override public void broadcastChanges(){refresh();super.broadcastChanges();}
    @Override public boolean stillValid(Player p){
        return courier==null||courier.onRoster()&&courier.level()==p.level()&&courier.distanceToSqr(p)<=16*16;
    }
    @Override public void clicked(int slot,int button,ClickType type,Player p){}
    @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
}
