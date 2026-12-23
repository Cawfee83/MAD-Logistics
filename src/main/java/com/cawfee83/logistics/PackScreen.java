package com.cawfee83.logistics;

import com.cawfee83.mad_core.CargoScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class PackScreen extends CargoScreen<PackMenu>{
    PackScreen(PackMenu menu,Inventory inv,Component title){super(menu,inv,title);imageHeight=118;}
    @Override protected void renderBg(net.minecraft.client.gui.GuiGraphics g,float partial,int mx,int my){
        super.renderBg(g,partial,mx,my);
        for(var slot:menu.slots)if(!slot.isActive()){
            int x=leftPos+slot.x,y=topPos+slot.y;
            g.fill(x-3,y-3,x+19,y+19,0xff211c19);
        }
    }
    @Override protected String activity(){return menu.activity()+" • "+menu.capacity()+" slots";}
}
