package com.cawfee83.logistics;
import com.cawfee83.mad_core.client.Dashboard;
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
    private final Button[] tabs=new Button[4];
    private Button remove,network;
    private void updateRemoval(){
        for(int i=0;i<tabs.length;i++)if(tabs[i]!=null)tabs[i].active=i!=page;
        if(network!=null){
            network.visible=page==1;
            network.setMessage(Component.literal(menu.value(49)==1?"Networked":"Local only"));
        }
        if(remove!=null){remove.visible=page==3;remove.active=remove.visible&&menu.value(15)>0;}
    }
    @Override protected void containerTick(){super.containerTick();updateRemoval();}
    @SubscribeEvent public static void register(RegisterMenuScreensEvent e){e.register(Logistics.MENU.get(),WarehouseScreen::new);
        e.register(Logistics.REQUEST_MENU.get(),RequestScreen::new);
        e.register(Logistics.PACK_MENU.get(),PackScreen::new);
        e.register(Logistics.CONSTRUCTION.get(),com.cawfee83.mad_core.construction.ConstructionScreen<HallConstruction>::new);
    }
    WarehouseScreen(WarehouseMenu m,Inventory inv,Component title){
        super(m,inv,title);imageWidth=300;imageHeight=246;
    }
    @Override protected void init(){
        super.init();
        String[] names={"Overview","Storage","Couriers","Upgrades"};
        for(int i=0;i<4;i++){
            int tab=i;
            tabs[i]=addRenderableWidget(Dashboard.tab(leftPos,topPos,i,4,names[i],()->{page=tab;updateRemoval();}));
        }
        network=addRenderableWidget(Button.builder(Component.literal("Local only"),b->{
            if(minecraft!=null&&minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,1);
        }).bounds(leftPos+98,topPos+180,104,18).build());
        network.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
            "Enable at both warehouses to share pickups within 256 blocks. Same builder and power required. Couriers use home racks first.")));
        remove=addRenderableWidget(new Dashboard.Key(leftPos+80,topPos+169,140,18,"Remove Speed Upgrade",Dashboard.Icon.GEAR,false,()->{
            if(minecraft!=null&&minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0);
        }));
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
                    Component.literal((menu.value(48)==1?((i&2)==0?"Lower • ":"Upper • "):"")+"Rack "+(i+1)+" • Shelf "+(shelf+1)).withStyle(net.minecraft.ChatFormatting.YELLOW),
                    Component.literal(filled?menu.value(16+i*4+shelf)+" / 54 slots used":"Place a double chest facing the aisle.").withStyle(filled?net.minecraft.ChatFormatting.GRAY:net.minecraft.ChatFormatting.AQUA)),x,y);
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
        Dashboard.frame(g,leftPos,topPos,imageWidth,imageHeight);
        if(page==0)Dashboard.overview(g,leftPos,topPos);
    }
    private static final Look[] CREW={Look.PIP,Look.HAZEL,Look.JASPER,Look.CLOVER};
    private void courier(GuiGraphics g,int i,int x,int y,int w,int h,boolean full){
        WorkerCard.draw(g,font,x,y,w,h,CREW[i],(i+1)+" • "+Shift.NAMES[i],
            Shift.STATUS[menu.value(11+i)],full?GREEN:MUTED);
    }
    private void label(GuiGraphics g,String s,int x,int y,int color){g.drawString(font,s,x,y,color,false);}
    @Override protected void renderLabels(GuiGraphics g,int x,int y){
        int n=menu.value(8),mask=menu.value(9);
        boolean on=menu.value(10)!=0;
        Dashboard.heading(g,font,Dashboard.Icon.CRATE,title.getString(),on,300);
        Dashboard.footer(g,font,222,"Couriers "+Integer.bitCount(mask)+" / 4","Speed: "+Math.round(Warehouse.rate(menu.value(15))*100)+"%");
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
            return;
        }
        if(n<0){
            if(page==0)Dashboard.job(g,font,"Warehouse partially unloaded",RED);
            else label(g,"Warehouse partially unloaded",12,60,RED);
            return;
        }
        if(page==0){
            int stations=Integer.bitCount(mask),free=n*54;
            for(int i=0;i<32;i++)free-=menu.value(16+i);
            label(g,"Courier stations",13,55,GOLD);
            for(int i=0;i<4;i++){
                boolean equipped=(mask&(1<<i))!=0;
                int row=76+i*22;
                String assignment=equipped?Shift.STATUS[menu.value(11+i)]:"No pack";
                com.cawfee83.mad_core.client.ControllerUi.line(g,font,Shift.NAMES[i],13,row,46,TEXT);
                com.cawfee83.mad_core.client.ControllerUi.line(g,font,assignment,61,row,101,equipped?GREEN:MUTED);
            }
            Dashboard.stat(g,font,0,"Stations",stations+" / 4",GREEN);
            Dashboard.stat(g,font,1,"Chests",n+" / 32",TEXT);
            Dashboard.stat(g,font,2,"Free",free+" / "+(n*54),free==0?RED:GREEN);

            Dashboard.stat(g,font,5,"Used",n*54-free,TEXT);
            Dashboard.progress(g,n==0?0:(n*54-free)/(54.0*n),GREEN);
            label(g,"Storage used",179,152,MUTED);
            Dashboard.job(g,font,!on?"No power":n==0?"Place paired chests facing the aisle.":
                stations==0?"Equip a courier station.":free==0?"Storage full":"Warehouse online • "+stations+" equipped",TEXT);
        }else if(page==1){
            for(int i=0;i<8;i++){
                int dx=15+i%4*69,dy=56+i/4*69;
                label(g,"Rack "+(i+1),dx,dy,GOLD);
                for(int j=0;j<4;j++){
                    int top=dy+12+(3-j)*10;
                    if((menu.value(i)&(1<<j))==0)rounded(g,dx,top,60,8,2,INSET);
                    else com.cawfee83.mad_core.client.ControllerUi.meter(g,dx,top,60,8,menu.value(16+i*4+j)/54.0,GREEN);
                }
            }
        }else{
            for(int i=0;i<4;i++){
                boolean full=(mask&(1<<i))!=0;
                courier(g,i,10,49+i*30,280,28,full);
            }
            label(g,"Empty hand on hook to recall or remove pack.",14,171,MUTED);
        }

    }
}
