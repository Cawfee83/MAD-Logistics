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
    private Button prev,next;
    private int hovered=-1,offset;
    private final net.minecraft.world.item.ItemStack[] shown=new net.minecraft.world.item.ItemStack[RequestList.SIZE];
    private final OrderNote[] notes=new OrderNote[RequestList.SIZE];
    private final net.minecraft.nbt.CompoundTag[] tags=new net.minecraft.nbt.CompoundTag[RequestList.SIZE];
    @SubscribeEvent public static void register(RegisterMenuScreensEvent e){e.register(Logistics.MENU.get(),WarehouseScreen::new);
        e.register(Logistics.PACK_MENU.get(),PackScreen::new);
        e.register(Logistics.CONSTRUCTION.get(),com.cawfee83.mad_core.construction.ConstructionScreen<HallConstruction>::new);
    }
    WarehouseScreen(WarehouseMenu m,Inventory inv,Component title){
        super(m,inv,title);imageWidth=300;imageHeight=220;page=m.board?3:0;
    }
    @Override protected void init(){
        super.init();
        String[] names={"Overview","Storage","Couriers","Requests"};
        for(int i=0;i<4;i++){
            int tab=i;
            addRenderableWidget(new Button(leftPos+8+i*72,topPos+23,68,18,Component.literal(names[i]),b->select(tab),supplier->supplier.get()){
                @Override protected void renderWidget(GuiGraphics g,int x,int y,float t){
                    boolean selected=page==tab;
                    outline(g,getX(),getY(),68,18,4,selected||isHovered()?GOLD:LINE,selected?0xff57422e:CARD);
                    g.drawCenteredString(WarehouseScreen.this.font,getMessage(),getX()+34,getY()+5,selected?GOLD:TEXT);
                }
            });
        }
        prev=addRenderableWidget(Button.builder(Component.literal("<"),b->send(WarehouseMenu.PREV)).bounds(leftPos+213,topPos+195,18,18).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->send(WarehouseMenu.NEXT)).bounds(leftPos+273,topPos+195,18,18).build());
    }
    private void send(int action){
        if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);
    }
    private void select(int tab){
        if(tab==page)return;
        if(tab==3)send(WarehouseMenu.SHOW);
        else if(page==3)send(WarehouseMenu.HIDE);
        page=tab;hovered=-1;offset=0;
    }
    private String fit(String text,int width){
        return font.width(text)<=width?text:font.plainSubstrByWidth(text,width-font.width("…"))+"…";
    }
    private void refreshRow(int i){
        var stack=menu.row(i);
        if(shown[i]==stack)return;
        shown[i]=stack;
        var data=stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        tags[i]=data==null?null:data.copyTag();
        notes[i]=data==null?null:OrderNote.load(tags[i],minecraft.level.registryAccess());
        if(hovered==i)offset=0;
    }
    private void requests(GuiGraphics g){
        if(menu.papers()==0){
            g.drawCenteredString(font,"No active requests",150,104,GREEN);
            g.drawCenteredString(font,"New papers appear here automatically.",150,121,MUTED);
        }
        for(int i=0;i<RequestList.SIZE;i++){
            refreshRow(i);
            var t=tags[i];
            if(t==null)continue;
            int y=51+45*i;
            int phase=t.getInt("Phase");
            int color=phase<0?RED:phase==3||phase==4?AMBER:phase==6?GREEN:CYAN;
            rounded(g,9,y,282,42,4,hovered==i?LINE:CARD);
            rounded(g,10,y+4,2,34,1,color);
            var note=notes[i];
            String state=phase<0?"Mailbox unloaded":SupplyBook.LABEL[phase];
            label(g,fit(t.getString("Site"),169),17,y+4,GOLD);
            label(g,state,285-font.width(state),y+4,color);
            if(note==null){
                label(g,"Last known location",17,y+17,TEXT);
                label(g,net.minecraft.core.BlockPos.of(t.getLong("Box")).toShortString(),17,y+29,MUTED);
                continue;
            }
            boolean compost=note.key.equals("compost");
            var sample=note.options.getFirst();
            g.renderItem(compost?new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COMPOSTER):sample,17,y+18);
            String item=compost?"Compost inputs":sample.getHoverName().getString();
            String amount=note.remaining+" / "+note.total+(compost?" pts left":" left");
            label(g,fit(item,244-font.width(amount)),39,y+16,TEXT);
            label(g,amount,285-font.width(amount),y+16,TEXT);
            int packed=t.getInt("Packed");
            String crew=t.getString("Crew");
            label(g,fit((note.total-note.remaining)+" delivered   "+packed+" packed"+(crew.isBlank()?"":"   • "+crew),246),39,y+28,MUTED);
            bar(g,39,y+39,245,2,(double)(note.total-note.remaining)/note.total,GREEN);
        }
        label(g,menu.papers()+" active paper"+(menu.papers()==1?"":"s")+"   •   Hover for details",10,201,GOLD);
        g.drawCenteredString(font,(menu.page()+1)+"/"+menu.pages(),252,200,TEXT);
    }
    private int hit(double x,double y){
        double dy=y-topPos-51;
        if(page!=3||x<leftPos+9||x>=leftPos+291||dy<0||dy>=135||dy%45>=42)return -1;
        return (int)(dy/45);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(page!=3||dy==0)return super.mouseScrolled(x,y,dx,dy);
        int i=hit(x,y);
        if(i>=0&&notes[i]!=null&&notes[i].options.size()>4){
            offset=Math.clamp(offset+(dy<0?4:-4),0,((notes[i].options.size()-1)/4)*4);
        }else if(dy<0&&menu.page()+1<menu.pages())send(WarehouseMenu.NEXT);
        else if(dy>0&&menu.page()>0)send(WarehouseMenu.PREV);
        return true;
    }
    private java.util.List<Component> details(int i){
        var t=tags[i];var n=notes[i];
        var lines=new java.util.ArrayList<Component>();
        lines.add(Component.literal(t.getString("Site")).withStyle(net.minecraft.ChatFormatting.GOLD));
        lines.add(Component.literal("Mailbox "+net.minecraft.core.BlockPos.of(t.getLong("Box")).toShortString()+"  •  Paper "+t.getInt("Paper")));
        if(n==null)return lines;
        int packed=t.getInt("Packed");
        boolean compost=n.key.equals("compost");
        String units=compost?" pts":"";
        lines.add(Component.literal("Requested "+n.total+units+"   Delivered "+(n.total-n.remaining)+units));
        lines.add(Component.literal("Packed "+packed+units+"   Still needed "+(n.remaining-packed)+units));
        if(!t.getString("Crew").isBlank())lines.add(Component.literal("Courier • "+t.getString("Crew")));
        if(compost)lines.add(Component.literal("Any mix of approved inputs").withStyle(net.minecraft.ChatFormatting.AQUA));
        for(int k=offset;k<Math.min(offset+4,n.options.size());k++)
            lines.add(Component.literal((compost&&k>0?"or ":"")+n.need(k)+" × ").append(n.options.get(k).getHoverName()));
        if(n.options.size()>4)lines.add(Component.literal("Scroll for inputs   "+(offset/4+1)+"/"+((n.options.size()+3)/4)));
        return lines;
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        prev.visible=next.visible=page==3;
        prev.active=menu.page()>0;next.active=menu.page()+1<menu.pages();
        int i=hit(x,y);
        if(i!=hovered){hovered=i;offset=0;}
        super.render(g,x,y,partial);
        if(i>=0&&tags[i]!=null)g.renderComponentTooltip(font,details(i),x,y);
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
        if(page==3){requests(g);return;}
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
