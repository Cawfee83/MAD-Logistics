package com.cawfee83.logistics;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static com.cawfee83.logistics.WarehouseStyle.*;

final class RequestScreen extends AbstractContainerScreen<RequestMenu>{
    private static final int INK=0xff3c261a, SECONDARY=0xff614937, WAX=0xff962d23,
        SHEET=0xffead39c, BRIGHT=0xfff8e5b6, OAK=0xff684124;
    private Button prev,next;
    private int hovered=-1,offset;
    private final net.minecraft.world.item.ItemStack[] shown=new net.minecraft.world.item.ItemStack[RequestList.SIZE];
    private final OrderNote[] notes=new OrderNote[RequestList.SIZE];
    private final net.minecraft.nbt.CompoundTag[] tags=new net.minecraft.nbt.CompoundTag[RequestList.SIZE];
    RequestScreen(RequestMenu m,Inventory inv,Component title){
        super(m,inv,title);imageWidth=300;imageHeight=220;
    }
    @Override protected void init(){
        super.init();
        addRenderableWidget(Button.builder(Component.literal("Close"),b->onClose()).bounds(leftPos+245,topPos+9,45,18).build());
        prev=addRenderableWidget(Button.builder(Component.literal("<"),b->send(RequestMenu.PREV)).bounds(leftPos+213,topPos+195,18,18).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->send(RequestMenu.NEXT)).bounds(leftPos+273,topPos+195,18,18).build());
    }
    private void send(int action){
        if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);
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
    private String requester(int i){
        var tag=tags[i];
        if(notes[i]==null)return "Mailbox";
        return (tag.getBoolean("Manual")?"Player order for ":"Requested by ")+tag.getString("Site");
    }
    private static int quantity(OrderNote row,int k,boolean manual){
        return BatchPolicy.quantity(row.options.get(k).getMaxStackSize(),row.need(k),manual||row.exact(row.options.get(k)));
    }
    private void requests(GuiGraphics g){
        if(menu.papers()==0){
            g.drawCenteredString(font,"No active requests",150,104,GREEN);
            g.drawCenteredString(font,"Couriers bring shopping lists here.",150,121,MUTED);
        }
        for(int i=0;i<RequestList.SIZE;i++){
            refreshRow(i);
            var t=tags[i];
            if(t==null)continue;
            int y=51+45*i;
            int phase=t.getInt("Phase");
            int color=phase<0||phase==3||phase==4?WAX:phase==6?0xff205b3b:0xff255452;
            rounded(g,10,y+1,282,42,2,0xff25170f);
            rounded(g,9,y,282,42,2,hovered==i?BRIGHT:SHEET);
            rounded(g,10,y+4,2,34,1,color);
            var note=notes[i];
            String state=phase<0?"Mailbox unloaded":SupplyBook.LABEL[phase];
            label(g,fit(requester(i),260-font.width(state)),17,y+4,INK);
            label(g,state,285-font.width(state),y+4,color);
            if(note==null){
                label(g,"Last known location",17,y+17,INK);
                label(g,net.minecraft.core.BlockPos.of(t.getLong("Box")).toShortString(),17,y+29,SECONDARY);
                continue;
            }
            boolean compost=note.key.equals("compost");
            var sample=note.options.getFirst();
            g.renderItem(compost?new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COMPOSTER):sample,17,y+18);
            if(note.key.equals("pig_feed")){
                label(g,fit(note.total+" × "+OrderNote.PIG_CHOICES,246),39,y+16,INK);
                label(g,(note.total-note.remaining)+" credited   "+t.getInt("Packed")+" packed   "+note.remaining+" left",39,y+28,SECONDARY);
                bar(g,39,y+39,245,2,(double)(note.total-note.remaining)/note.total,0xff3f8663);
                continue;
            }
            boolean pigment=note.options.size()>1&&sample.getItem() instanceof net.minecraft.world.item.DyeItem;
            boolean choices=!compost&&!pigment&&note.options.size()>1;
            String item=pigment?sample.getHoverName().getString()+(note.options.size()==2?" or "+note.options.get(1).getHoverName().getString():" or alternatives")
                :compost?note.total+" compost points":choices?quantity(note,0,t.getBoolean("Manual"))+" × "+sample.getHoverName().getString()+" or alternatives"
                :note.total+" × "+sample.getHoverName().getString();
            String amount=choices?"":note.remaining+(pigment?" batches left":compost?" pts outstanding":" outstanding");
            label(g,fit(item,Math.max(14,240-font.width(amount))),39,y+16,INK);
            label(g,amount,285-font.width(amount),y+16,INK);
            int packed=t.getInt("Packed");
            String crew=t.getString("Crew");
            String progress=choices&&note.value[0]>1
                ?(note.total-note.remaining)+" ingots credited   "+packed+" packed"
                :(note.total-note.remaining)+" credited   "+packed+" packed";
            label(g,fit(progress+(crew.isBlank()?"":"   • Courier "+crew),246),39,y+28,SECONDARY);
            bar(g,39,y+39,245,2,(double)(note.total-note.remaining)/note.total,0xff3f8663);
        }
        label(g,menu.papers()+" active list"+(menu.papers()==1?"":"s")+"   •   Hover for details",10,201,GOLD);
        g.drawCenteredString(font,(menu.page()+1)+"/"+menu.pages(),252,200,TEXT);
    }
    private int hit(double x,double y){
        double dy=y-topPos-51;
        if(x<leftPos+9||x>=leftPos+291||dy<0||dy>=135||dy%45>=42)return -1;
        return (int)(dy/45);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(dy==0)return super.mouseScrolled(x,y,dx,dy);
        int i=hit(x,y);
        if(i>=0&&notes[i]!=null&&notes[i].options.size()>4){
            offset=Math.clamp(offset+(dy<0?4:-4),0,((notes[i].options.size()-1)/4)*4);
        }else if(dy<0&&menu.page()+1<menu.pages())send(RequestMenu.NEXT);
        else if(dy>0&&menu.page()>0)send(RequestMenu.PREV);
        return true;
    }
    private java.util.List<Component> details(int i){
        var t=tags[i];var n=notes[i];
        var lines=new java.util.ArrayList<Component>();
        lines.add(Component.literal(requester(i)).withStyle(net.minecraft.ChatFormatting.YELLOW));
        lines.add(Component.literal("Mailbox "+net.minecraft.core.BlockPos.of(t.getLong("Box")).toShortString()).withStyle(net.minecraft.ChatFormatting.GRAY));
        if(n==null)return lines;
        int packed=t.getInt("Packed");
        boolean compost=n.key.equals("compost");
        boolean pigment=n.options.size()>1&&n.options.getFirst().getItem() instanceof net.minecraft.world.item.DyeItem;
        boolean choices=!compost&&!pigment&&n.options.size()>1;
        String units=pigment?" batches":compost?" pts":choices&&n.value[0]>1?" ingot equivalents":"";
        lines.add(Component.literal("Requested "+n.total+units+"   Credited "+(n.total-n.remaining)+units).withStyle(net.minecraft.ChatFormatting.GRAY));
        if(t.getInt("Phase")==10)lines.add(Component.literal("Last recorded balance. Courier returning to the board.").withStyle(net.minecraft.ChatFormatting.AQUA));
        else lines.add(Component.literal("Packed "+packed+units+"   To pack "+(n.remaining-packed)+units).withStyle(net.minecraft.ChatFormatting.GRAY));
        if(t.getInt("Reserved")>0)lines.add(Component.literal("Reserved on racks • "+t.getInt("Reserved")+units).withStyle(net.minecraft.ChatFormatting.AQUA));
        for(String source:t.getString("Supplier").split("\n"))if(!source.isBlank())lines.add(Component.literal("Supplier • "+source).withStyle(net.minecraft.ChatFormatting.AQUA));
        if(!t.getString("Crew").isBlank())lines.add(Component.literal("Courier • "+t.getString("Crew")).withStyle(net.minecraft.ChatFormatting.GRAY));
        if(n.key.equals("pig_feed")){
            lines.add(Component.literal(OrderNote.PIG_CHOICES).withStyle(net.minecraft.ChatFormatting.AQUA));
            lines.add(Component.literal("Any mix counts toward the total.").withStyle(net.minecraft.ChatFormatting.GRAY));
            return lines;
        }
        if(choices)lines.add(Component.literal("Alternatives share one total. Supply any option.").withStyle(net.minecraft.ChatFormatting.AQUA));
        if(pigment)lines.add(Component.literal("Choose from the listed dye or mixing supplies").withStyle(net.minecraft.ChatFormatting.AQUA));
        if(compost)lines.add(Component.literal("Use any mix of these items").withStyle(net.minecraft.ChatFormatting.AQUA));
        for(int k=offset;k<Math.min(offset+4,n.options.size());k++)
            lines.add(Component.literal((k>0?"or ":"")+quantity(n,k,t.getBoolean("Manual"))+" × ").append(n.options.get(k).getHoverName()).withStyle(net.minecraft.ChatFormatting.GRAY));
        if(n.options.size()>4)lines.add(Component.literal("Scroll for more • "+(offset/4+1)+"/"+((n.options.size()+3)/4)).withStyle(net.minecraft.ChatFormatting.AQUA));
        return lines;
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        prev.active=menu.page()>0;next.active=menu.page()+1<menu.pages();
        int i=hit(x,y);
        if(i!=hovered){hovered=i;offset=0;}
        super.render(g,x,y,partial);
        if(i>=0&&tags[i]!=null)g.renderComponentTooltip(font,details(i),x,y);
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int x,int y){
        outline(g,leftPos,topPos,imageWidth,imageHeight,6,EDGE,BACK);
        outline(g,leftPos+4,topPos+4,292,188,4,OAK,0xff402b20);
        rounded(g,leftPos+9,topPos+8,231,21,2,SHEET);
        for(int dx:new int[]{15,233}){
            rounded(g,leftPos+dx-2,topPos+16,5,5,2,0xff945916);
            rounded(g,leftPos+dx-2,topPos+15,4,4,1,0xffffd455);
        }
    }
    private void label(GuiGraphics g,String s,int x,int y,int color){g.drawString(font,s,x,y,color,false);}
    @Override protected void renderLabels(GuiGraphics g,int x,int y){
        String heading=title.getString();
        label(g,heading,124-font.width(heading)/2,15,INK);
        label(g,"Active requests",12,35,GOLD);
        label(g,"Live",266,35,GREEN);
        requests(g);
    }
}
