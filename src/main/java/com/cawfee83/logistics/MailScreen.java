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
import static com.cawfee83.logistics.MailMenu.*;

@EventBusSubscriber(modid=Logistics.ID,value=Dist.CLIENT)
public final class MailScreen extends AbstractContainerScreen<MailMenu>{
    private ItemStack shown=ItemStack.EMPTY;
    private OrderNote note;
    private int[] transit=new int[0];
    private int page,pages;
    @SubscribeEvent public static void register(RegisterMenuScreensEvent e){e.register(Logistics.MAIL_MENU.get(),MailScreen::new);}
    MailScreen(MailMenu m,Inventory inv,Component title){
        super(m,inv,title);imageWidth=304;imageHeight=223;
    }
    @Override protected void init(){
        super.init();
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose()).bounds(leftPos+253,topPos+5,44,17).build());
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        outline(g,leftPos,topPos,imageWidth,imageHeight,6,EDGE,BACK);
        for(int i=0;i<menu.slots.size();i++){
            var s=menu.getSlot(i);
            int x=leftPos+s.x,y=topPos+s.y;
            outline(g,x-1,y-1,18,18,2,i<OUT&&s.hasItem()?CYAN:EDGE,INSET);
            if(i>=PAPERS&&i<PLAYER&&s.hasItem()){
                int phase=menu.phase(i-PAPERS);
                int color=switch(phase){case 0->CYAN;case 3,4->AMBER;case 6->GREEN;default->GOLD;};
                g.fill(x,y+17,x+16,y+19,color);
            }
        }
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        // Ink follows the paper icon, above the slot layer.
        g.pose().pushPose();g.pose().translate(0,0,250);
        for(int i=PAPERS;i<PLAYER;i++){
            var slot=menu.getSlot(i);
            if(!slot.hasItem())continue;
            int x=slot.x,y=slot.y;
            for(int row=0;row<3;row++){
                int a=x+5-row,b=y+5+row*2;
                g.fill(a,b,a+3,b+1,0xff584535);
                g.fill(a+4,b,a+7-row,b+1,0xff775746);
            }
        }
        g.pose().popPose();
        g.drawString(font,title,10,8,GOLD,false);
        boolean ready=menu.pickup();
        g.drawString(font,ready?"Pickup ready":"Torch out",95,8,ready?CYAN:MUTED,false);
        int d=menu.distance();
        g.drawString(font,d<0?"No warehouse in range":"Nearest warehouse • "+d+" blocks",10,20,MUTED,false);
        String label=menu.assignment();
        if(font.width(label)>230)label=font.plainSubstrByWidth(label,220)+"…";
        g.drawString(font,label,10,31,CYAN,false);
        g.drawString(font,"Outgoing",11,45,TEXT,false);
        g.drawString(font,"Incoming",185,45,TEXT,false);
        g.drawString(font,"Requests",11,84,GOLD,false);
        g.drawString(font,"Click to add a sample",96,95,TEXT,false);
        g.drawString(font,"Right-click empty to cancel",96,106,MUTED,false);
        g.drawString(font,"Inventory",72,128,TEXT,false);
    }
    private boolean requestHover(){
        return hoveredSlot!=null&&hoveredSlot.index>=PAPERS&&hoveredSlot.index<PLAYER;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(requestHover()&&pages>1&&dy!=0){
            page=Math.floorMod(page+(dy<0?1:-1),pages);
            return true;
        }
        return super.mouseScrolled(x,y,dx,dy);
    }
    private java.util.List<Component> details(int slot){
        var lines=new java.util.ArrayList<Component>();
        var stack=menu.getSlot(slot+PAPERS).getItem();
        if(stack!=shown){
            shown=stack;
            var data=stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            note=null;pages=0;page=0;
            if(data!=null){
                var tag=data.copyTag();
                note=OrderNote.load(tag,minecraft.level.registryAccess());
                transit=tag.getIntArray("Transit");
            }
        }
        if(note==null)return java.util.List.of(Component.literal("Click with a sample item to start a request.").withStyle(net.minecraft.ChatFormatting.AQUA));
        boolean compost=note.key.equals("compost");
        lines.add(Component.literal((compost?"Composting supplies":"Supply request")+" • "+SupplyBook.LABEL[menu.phase(slot)]).withStyle(net.minecraft.ChatFormatting.YELLOW));
        // Options on one line share a quantity. Separate lines are independent needs.
        boolean mixed=!compost&&!note.key.equals("pig_feed")&&note.lines.stream().anyMatch(row->row.options.size()>1);
        int size=compost?4:5;
        int n=compost?note.options.size():note.lines.size();
        pages=mixed?note.lines.stream().mapToInt(row->Math.ceilDiv(row.options.size(),4)).sum():Math.ceilDiv(n,size);
        int first=page*size,last=Math.min(n,first+size);
        int optionStart=0;
        if(mixed){
            int local=page;
            first=0;
            while(first<note.lines.size()-1){
                int span=Math.ceilDiv(note.lines.get(first).options.size(),4);
                if(local<span)break;
                local-=span;
                first++;
            }
            last=first+1;
            optionStart=local*4;
        }
        if(note.key.equals("pig_feed")){
            lines.add(Component.literal(OrderNote.PIG_CHOICES).withStyle(net.minecraft.ChatFormatting.AQUA));
            lines.add(Component.literal(note.total+" total • Any mix").withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.literal((note.total-note.remaining)+" delivered • "+note.remaining+" left • "+transit[0]+" en route").withStyle(net.minecraft.ChatFormatting.GRAY));
        }else if(compost){
            lines.add(Component.literal("Requested "+note.total+" • Delivered "+(note.total-note.remaining)+" pts").withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.literal("Remaining "+note.remaining+" • In transit "+transit[0]+" pts").withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.literal("Use any mix of these items").withStyle(net.minecraft.ChatFormatting.AQUA));
            for(int i=first;i<last;i++)lines.add(Component.literal((i==first?"":"or ")+note.need(i)+" × ").append(note.options.get(i).getHoverName()).withStyle(net.minecraft.ChatFormatting.GRAY));
        }else{
            lines.add(Component.literal(mixed?"Line "+(first+1)+"/"+n+(note.lines.get(first).options.size()>1?" • Alternatives share one total":" • Required separately"):"All listed items required").withStyle(net.minecraft.ChatFormatting.AQUA));
            for(int i=first;i<last;i++){
                var line=note.lines.get(i);
                if(mixed&&line.options.size()>1){
                    for(int k=optionStart;k<Math.min(optionStart+4,line.options.size());k++)
                        lines.add(Component.literal((k==0?"":"  OR ")+line.need(k)+" × ")
                            .append(line.options.get(k).getHoverName()).withStyle(net.minecraft.ChatFormatting.GRAY));
                    String units=note.key.equals("sheep_feed")?" batches":line.value[0]>1?" ingot equivalents":"";
                    lines.add(Component.literal("  "+line.remaining+units+" left • "+transit[i]+" en route").withStyle(net.minecraft.ChatFormatting.GRAY));
                    continue;
                }
                lines.add(Component.literal(line.total+" × ").append(line.options.getFirst().getHoverName()).withStyle(net.minecraft.ChatFormatting.GRAY));
                lines.add(Component.literal("  "+(line.total-line.remaining)+" delivered • "+line.remaining+" left • "+transit[i]+" en route").withStyle(net.minecraft.ChatFormatting.GRAY));
            }
            if(menu.phase(slot)==0&&note.key.isEmpty())lines.add(Component.literal("Click to add items. Close to post.").withStyle(net.minecraft.ChatFormatting.AQUA));
        }
        if(pages>1)lines.add(Component.literal("Scroll • "+(page+1)+"/"+pages).withStyle(net.minecraft.ChatFormatting.AQUA));
        return lines;
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        super.render(g,x,y,partial);
        if(requestHover())g.renderComponentTooltip(font,details(hoveredSlot.index-PAPERS),x,y);
        else {page=0;renderTooltip(g,x,y);}
    }
}
