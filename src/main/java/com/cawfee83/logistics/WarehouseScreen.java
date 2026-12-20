package com.cawfee83.logistics;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import static com.cawfee83.logistics.WarehouseStyle.*;

@EventBusSubscriber(modid=Logistics.ID,value=Dist.CLIENT)
public final class WarehouseScreen extends AbstractContainerScreen<WarehouseMenu>{
    private int page;
    @SubscribeEvent public static void register(RegisterMenuScreensEvent e){e.register(Logistics.MENU.get(),WarehouseScreen::new);
        e.register(Logistics.REQUEST_MENU.get(),RequestScreen::new);
        e.register(Logistics.PACK_MENU.get(),PackScreen::new);
        e.register(Logistics.CONSTRUCTION.get(),com.cawfee83.mad_core.construction.ConstructionScreen<HallConstruction>::new);
    }
    WarehouseScreen(WarehouseMenu m,Inventory inv,Component title){
        super(m,inv,title);imageWidth=300;imageHeight=220;
    }
    @Override protected void init(){
        super.init();
        String[] names={"Overview","Storage","Couriers"};
        for(int i=0;i<3;i++){
            int tab=i;
            addRenderableWidget(new Button(leftPos+8+i*96,topPos+23,92,18,Component.literal(names[i]),b->page=tab,supplier->supplier.get()){
                @Override protected void renderWidget(GuiGraphics g,int x,int y,float t){
                    boolean selected=page==tab;
                    outline(g,getX(),getY(),92,18,4,selected||isHovered()?GOLD:LINE,selected?0xff57422e:CARD);
                    g.drawCenteredString(WarehouseScreen.this.font,getMessage(),getX()+46,getY()+5,selected?GOLD:TEXT);
                }
            });
        }
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        outline(g,leftPos,topPos,imageWidth,imageHeight,8,EDGE,BACK);
        rounded(g,leftPos+5,topPos+47,290,145,6,PANEL);
    }
    private void label(GuiGraphics g,String s,int x,int y,int color){g.drawString(font,s,x,y,color,false);}
    @Override protected void renderLabels(GuiGraphics g,int x,int y){
        int n=menu.value(8),mask=menu.value(9);
        label(g,title.getString(),10,9,GOLD);
        boolean on=menu.value(10)!=0; String status=on?"ONLINE":"OFFLINE";
        label(g,status,290-font.width(status),9,on?GREEN:RED);
        if(n<0){label(g,"Warehouse partially unloaded",12,60,RED);return;}
        if(page==0){
            label(g,"Installed Double Chests",14,58,GOLD);
            label(g,n+" / 32",236,58,TEXT);
            bar(g,14,75,272,6,n/32.0,CYAN);
            label(g,"Storage Slots",14,96,TEXT);
            label(g,(n*54)+" / 1728",207,96,TEXT);
            label(g,"Equipped Stations",14,118,TEXT);
            label(g,Integer.bitCount(mask)+" / 4",236,118,GREEN);
            label(g,"Place paired chests facing the aisle.",14,157,MUTED);
        }else if(page==1){
            for(int i=0;i<8;i++){
                int dx=15+i%4*69,dy=56+i/4*69;
                label(g,"Rack "+(i+1),dx,dy,GOLD);
                for(int j=0;j<4;j++)rounded(g,dx,dy+12+(3-j)*10,60,8,2,(menu.value(i)&(1<<j))!=0?GREEN:INSET);
            }
        }else{
            for(int i=0;i<4;i++){
                boolean full=(mask&(1<<i))!=0;
                label(g,(i+1)+" • "+Shift.NAMES[i],14,60+i*26,GOLD);
                label(g,Shift.STATUS[menu.value(11+i)],120,60+i*26,full?GREEN:MUTED);
            }
            label(g,"Empty hand on hook to recall or remove pack.",14,171,MUTED);
        }
        label(g,page==1?"Green = installed     Racks 1–4 on the left":"Village patrol • Supply deliveries",10,201,GOLD);
    }
}
