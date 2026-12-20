package com.cawfee83.logistics;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static com.cawfee83.logistics.WarehouseStyle.*;

final class PackScreen extends AbstractContainerScreen<PackMenu>{
    PackScreen(PackMenu menu,Inventory inv,Component title){
        super(menu,inv,title);imageWidth=188;imageHeight=94;
    }
    @Override protected void init(){
        super.init();
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose()).bounds(leftPos+134,topPos+6,45,17).build());
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        outline(g,leftPos,topPos,imageWidth,imageHeight,6,EDGE,BACK);
        for(var slot:menu.slots)
            outline(g,leftPos+slot.x-3,topPos+slot.y-3,22,22,3,slot.hasItem()?GOLD:LINE,INSET);
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        g.drawString(font,title,10,10,GOLD,false);
        g.drawCenteredString(font,menu.activity(),94,29,CYAN);
        g.drawCenteredString(font,"Cargo • View only",94,75,MUTED);
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        super.render(g,x,y,partial);
        renderTooltip(g,x,y);
    }
}
