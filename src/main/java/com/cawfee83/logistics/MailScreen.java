package com.cawfee83.logistics;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import static com.cawfee83.logistics.WarehouseStyle.*;

@EventBusSubscriber(modid=Logistics.ID,value=Dist.CLIENT)
public final class MailScreen extends AbstractContainerScreen<MailMenu>{
    private final ItemStack paper=new ItemStack(Items.PAPER);
    @SubscribeEvent public static void register(RegisterMenuScreensEvent e){e.register(Logistics.MAIL_MENU.get(),MailScreen::new);}
    MailScreen(MailMenu m,Inventory inv,Component title){
        super(m,inv,title);imageWidth=250;imageHeight=223;
    }
    @Override protected void init(){
        super.init();
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose()).bounds(leftPos+199,topPos+5,44,17).build());
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        outline(g,leftPos,topPos,imageWidth,imageHeight,6,EDGE,BACK);
        for(int i=0;i<menu.slots.size();i++){
            var s=menu.getSlot(i);
            int x=leftPos+s.x,y=topPos+s.y;
            outline(g,x-1,y-1,18,18,2,i<6&&s.hasItem()?CYAN:EDGE,INSET);
            if(i>=12&&i<16&&s.hasItem()){
                int phase=menu.phase(i-12);
                int color=switch(phase){case 0->CYAN;case 3,4->AMBER;case 6->GREEN;default->GOLD;};
                g.fill(x,y+17,x+16,y+19,color);
            }
            if(i>=12&&i<16&&!s.hasItem()){
                g.renderFakeItem(paper,x,y);
                g.fill(x,y,x+16,y+16,0xaa191715);
            }
        }
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        g.drawString(font,title,10,8,GOLD,false);
        boolean ready=menu.pickup();
        g.drawString(font,ready?"Pickup ready":"Torch out",95,8,ready?CYAN:MUTED,false);
        int d=menu.distance();
        g.drawString(font,d<0?"No warehouse in range":"Nearest warehouse • "+d+" blocks",10,20,MUTED,false);
        String label=menu.assignment();
        if(font.width(label)>230)label=font.plainSubstrByWidth(label,220)+"…";
        g.drawString(font,label,10,31,CYAN,false);
        g.drawString(font,"Outgoing",11,45,TEXT,false);
        g.drawString(font,"Incoming",131,45,TEXT,false);
        g.drawString(font,"Requests",11,84,GOLD,false);
        g.drawString(font,"Click with a sample stack",96,95,TEXT,false);
        g.drawString(font,"Right-click empty to cancel",96,106,MUTED,false);
        g.drawString(font,"Inventory",45,128,TEXT,false);
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        super.render(g,x,y,partial);
        if(hoveredSlot!=null&&hoveredSlot.index>=12&&hoveredSlot.index<16){
            var stack=hoveredSlot.getItem();
            g.renderTooltip(font,Component.literal(stack.isEmpty()?"Request a copy of the held quantity":SupplyBook.LABEL[menu.phase(hoveredSlot.index-12)]+(menu.flexible(hoveredSlot.index-12)?" • Any one of these • ":" • ")+stack.getCount()+" × "+stack.getHoverName().getString()),x,y);
        }else renderTooltip(g,x,y);
    }
}
