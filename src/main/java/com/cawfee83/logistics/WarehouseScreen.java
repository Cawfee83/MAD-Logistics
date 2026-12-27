package com.cawfee83.logistics;
import com.cawfee83.mad_core.client.WorkerCard;
import com.cawfee83.mad_core.client.WorkerPortrait.Look;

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
    private Button remove;
    private void updateRemoval(){
        if(remove!=null){remove.visible=page==3;remove.active=remove.visible&&menu.value(15)>0;}
    }
    @Override protected void containerTick(){super.containerTick();updateRemoval();}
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
        String[] names={"Overview","Storage","Couriers","Upgrades"};
        for(int i=0;i<4;i++){
            int tab=i;
            addRenderableWidget(new Button(leftPos+8+i*72,topPos+23,68,18,Component.literal(names[i]),b->{page=tab;updateRemoval();},supplier->supplier.get()){
                @Override protected void renderWidget(GuiGraphics g,int x,int y,float t){
                    boolean selected=page==tab;
                    outline(g,getX(),getY(),68,18,4,selected||isHovered()?GOLD:LINE,selected?0xff57422e:CARD);
                    g.drawCenteredString(WarehouseScreen.this.font,getMessage(),getX()+34,getY()+5,selected?GOLD:TEXT);
                }
            });
        }
        remove=addRenderableWidget(new Button(leftPos+80,topPos+169,140,18,Component.literal("Remove Speed Upgrade"),b->{
            if(minecraft!=null&&minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0);
        },supplier->supplier.get()){
            @Override protected void renderWidget(GuiGraphics g,int x,int y,float t){
                outline(g,getX(),getY(),140,18,4,active&&isHovered()?GOLD:LINE,CARD);
                g.drawCenteredString(WarehouseScreen.this.font,getMessage(),getX()+70,getY()+5,active?TEXT:MUTED);
            }
        });
        updateRemoval();
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        super.render(g,x,y,partial);
        int dx=x-leftPos-91,dy=y-topPos-128;
        if(page==1){
            for(int i=0;i<8;i++){
                int slotX=x-leftPos-15-i%4*69,slotY=y-topPos-68-i/4*69;
                if(slotX<0||slotX>=60||slotY<0||slotY>=40||slotY%10>=8)continue;
                int shelf=3-slotY/10;
                boolean filled=(menu.value(i)&(1<<shelf))!=0;
                g.renderComponentTooltip(font,java.util.List.of(
                    Component.literal("Rack "+(i+1)+" • Shelf "+(shelf+1)).withStyle(net.minecraft.ChatFormatting.YELLOW),
                    Component.literal(filled?"Double chest installed":"Place a double chest facing the aisle.").withStyle(filled?net.minecraft.ChatFormatting.GRAY:net.minecraft.ChatFormatting.AQUA)),x,y);
                return;
            }
        }
        if(page!=3||dx<0||dx>=120||dx%30>=27||dy<0||dy>=25)return;
        int count=menu.value(15);
        g.renderComponentTooltip(font,java.util.List.of(
            Component.literal("Speed Upgrade").withStyle(net.minecraft.ChatFormatting.YELLOW),
            Component.literal(dx/30<count?"Use Remove Speed Upgrade to take one out.":"Right-click the controller with an upgrade.").withStyle(net.minecraft.ChatFormatting.AQUA),
            Component.literal("Level "+(dx/30+1)+" • "+Cargo.capacity(dx/30+1)+" slots per courier").withStyle(net.minecraft.ChatFormatting.GRAY)),x,y);
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        outline(g,leftPos,topPos,imageWidth,imageHeight,8,EDGE,BACK);
        rounded(g,leftPos+5,topPos+47,290,145,6,PANEL);
    }
    private static final Look[] CREW={Look.PIP,Look.HAZEL,Look.JASPER,Look.CLOVER};
    private void courier(GuiGraphics g,int i,int x,int y,int w,int h,boolean full){
        WorkerCard.draw(g,font,x,y,w,h,CREW[i],(i+1)+" • "+Shift.NAMES[i],
            Shift.STATUS[menu.value(11+i)],full?GREEN:MUTED);
    }
    private void label(GuiGraphics g,String s,int x,int y,int color){g.drawString(font,s,x,y,color,false);}
    @Override protected void renderLabels(GuiGraphics g,int x,int y){
        int n=menu.value(8),mask=menu.value(9);
        label(g,title.getString(),10,9,GOLD);
        boolean on=menu.value(10)!=0; String status=on?"ONLINE":"OFFLINE";
        label(g,status,290-font.width(status),9,on?GREEN:RED);
        if(page==3){
            int count=menu.value(15);
            label(g,"Courier Movement",12,58,TEXT);
            label(g,Math.round(Warehouse.travel(count)*100)+"%",241,58,CYAN);
            label(g,"Mail and Rack Work",12,75,TEXT);
            label(g,Math.round(Warehouse.rate(count)*100)+"%",241,75,CYAN);
            label(g,"Backpack Slots per Courier",12,92,TEXT);
            label(g,""+Cargo.capacity(count),241,92,CYAN);
            g.drawCenteredString(font,"MAD Speed Upgrades: "+count+"/4",150,113,GOLD);
            for(int i=0;i<4;i++){
                int dx=91+30*i;
                outline(g,dx,128,27,25,3,i<count?GOLD:LINE,i<count?CARD:INSET);
                if(i<count)g.renderItem(new net.minecraft.world.item.ItemStack(Warehouse.speedItem()),dx+5,132);
                else g.drawCenteredString(font,""+(i+1),dx+13,136,MUTED);
            }
            label(g,on?"Applies to all active couriers":"Power required for courier work",10,201,on?GOLD:MUTED);
            return;
        }
        if(n<0){label(g,"Warehouse partially unloaded",12,60,RED);return;}
        if(page==0){
            label(g,"Installed Double Chests",14,58,GOLD);
            label(g,n+" / 32",236,58,TEXT);
            bar(g,14,75,272,6,n/32.0,CYAN);
            label(g,"Storage Slots",14,96,TEXT);
            label(g,(n*54)+" / 1728",207,96,TEXT);
            label(g,"Equipped Stations",14,118,TEXT);
            label(g,Integer.bitCount(mask)+" / 4",236,118,GREEN);
            if(mask==0)label(g,"Place paired chests facing the aisle.",14,157,MUTED);
            else {
                int slot=0;
                for(int i=0;i<4;i++)if((mask & (1<<i))!=0){
                    courier(g,i,10+141*(slot%2),132+30*(slot/2),139,28,true);
                    slot++;
                }
            }
        }else if(page==1){
            for(int i=0;i<8;i++){
                int dx=15+i%4*69,dy=56+i/4*69;
                label(g,"Rack "+(i+1),dx,dy,GOLD);
                for(int j=0;j<4;j++)rounded(g,dx,dy+12+(3-j)*10,60,8,2,(menu.value(i)&(1<<j))!=0?GREEN:INSET);
            }
        }else{
            for(int i=0;i<4;i++){
                boolean full=(mask&(1<<i))!=0;
                courier(g,i,10,49+i*30,280,28,full);
            }
            label(g,"Empty hand on hook to recall or remove pack.",14,171,MUTED);
        }
        label(g,page==1?"Green = installed     Racks 1–4 on the left":"Village patrol • Supply deliveries",10,201,GOLD);
    }
}
