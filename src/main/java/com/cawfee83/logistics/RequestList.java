package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Only signed papers belong on the warehouse wall. */
final class RequestList {
    static final int SIZE=3;
    private record Row(BlockPos box,int slot,String site,OrderNote line,int phase,int packed,String people,String supplier,int reserved,boolean manual){}
    private final List<Row> rows=new ArrayList<>();
    private int papers;
    private final Set<BlockPos> recorded=new HashSet<>();
    private static boolean onWall(Row row){return !row.manual()&&row.phase()>=2;}

    void read(Warehouse.Record home,ServerLevel level){
        rows.clear();recorded.clear();
        papers=0;
        home.crew.orders.describe(this,home,level);
        rows.sort(Comparator.comparing(Row::box).thenComparingInt(r->onWall(r)?0:1).thenComparingInt(Row::slot));
    }
    void awaiting(CompoundTag report,OrderNote original){
        var box=BlockPos.of(report.getLong("Destination"));
        boolean manual=original.key.isBlank();
        if(manual||recorded.add(box))papers++;
        int runner=report.getInt("Courier");
        String name=report.getString("Assignment");
        if(name.startsWith("Assigned to • "))name=name.substring("Assigned to • ".length());
        String courier=runner>=0&&runner<Shift.NAMES.length?Shift.NAMES[runner]:"";
        for(var line:original.lines)if(line.remaining>0)
            rows.add(new Row(box,report.getInt("Slot"),name,line,10,0,courier,"",0,manual));
    }
    void unavailable(BlockPos pos,int slot){
        papers++;
        rows.add(new Row(pos,slot,"Mailbox",null,-1,0,"","",0,false));
    }
    void add(Mailbox.Post p,int slot,OrderNote unpacked,String people){
        add(p,slot,unpacked,people,List.of(),List.of());
    }
    void add(Mailbox.Post p,int slot,OrderNote unpacked,String people,List<Mailbox.Post> suppliers,List<ItemStack> holds){
        add(p,slot,unpacked,people,suppliers,holds,p.notes[slot]);
    }
    void add(Mailbox.Post p,int slot,OrderNote unpacked,String people,List<Mailbox.Post> suppliers,List<ItemStack> holds,OrderNote note){
        add(p,slot,unpacked,people,suppliers,holds,note,p.phases[slot]);
    }
    void add(Mailbox.Post p,int slot,OrderNote unpacked,String people,List<Mailbox.Post> suppliers,List<ItemStack> holds,OrderNote note,int phase){
        if(note==null||note.done())return;
        // In-flight reservations retain separate identities behind one wall list.
        if(note.key.isBlank()||p.phases[slot]<2||recorded.add(p.getBlockPos()))papers++;
        String name=p.assignment;
        String prefix="Assigned to • ";
        if(name.startsWith(prefix))name=name.substring(prefix.length());
        else name="Mailbox";
        var after=unpacked==null?null:unpacked.snapshot();
        for(var stack:holds)if(after!=null&&!stack.isEmpty())after.apply(stack,stack.getCount());
        for(int i=0;i<note.lines.size();i++){
            var line=note.lines.get(i);
            if(line.remaining==0)continue;
            int packed=unpacked==null?0:line.remaining-unpacked.lines.get(i).remaining;
            int reserved=after==null?0:unpacked.lines.get(i).remaining-after.lines.get(i).remaining;
            String from="";
            for(var supplier:suppliers)if(line.index(supplier.seeds.sample())>=0){
                String label=supplier.assignment;
                from+=(from.isEmpty()?"":"\n")+(label.startsWith(prefix)?label.substring(prefix.length()):"Mailbox")+" • "+supplier.getBlockPos().toShortString();
            }
            rows.add(new Row(p.getBlockPos(),slot,name,line,phase,packed,people,from,reserved,note.key.isEmpty()));
        }
    }
    int pages(){return Math.max(1,(rows.size()+SIZE-1)/SIZE);}
    int papers(){return papers;}
    ItemStack display(ServerLevel level,int index){
        if(index<0||index>=rows.size())return ItemStack.EMPTY;
        var row=rows.get(index);
        var line=row.line();
        int packed=row.packed(),reserved=row.reserved();
        CompoundTag t;
        if(line==null)t=new CompoundTag();
        else{
            // Serialize just this line. The first line of a shopping list owns its siblings.
            int amount=line.remaining;
            // Keep weighted credits intact. For ordinary rows show the actual
            // dispatch quantity, including children on an automatic paper.
            if(line.options.size()==1&&!row.manual()&&!line.exact(line.options.getFirst())&&Arrays.stream(line.value).allMatch(v->v==1)
                &&Arrays.stream(line.keep).allMatch(v->v==0)
                &&line.options.stream().allMatch(s->s.getMaxStackSize()==line.options.getFirst().getMaxStackSize()))
                amount=BatchPolicy.quantity(line.options.getFirst().getMaxStackSize(),amount,false);
            var single=new OrderNote(line.key,line.total-line.remaining+amount,line.options,line.value,line.keep);
            single.remaining=amount;
            if(amount!=line.remaining){
                if(packed==line.remaining)packed=amount;
                if(reserved==line.remaining)reserved=amount;
            }
            t=single.save(level.registryAccess());
        }
        t.putLong("Box",row.box().asLong());
        t.putInt("Paper",row.slot()+1);
        t.putString("Site",row.site());
        t.putBoolean("Manual",row.manual());
        t.putString("Crew",row.people());
        t.putString("Supplier",row.supplier());
        t.putInt("Phase",row.phase());
        t.putInt("Packed",packed);
        t.putInt("Reserved",reserved);
        var stack=new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(t));
        return stack;
    }
}
