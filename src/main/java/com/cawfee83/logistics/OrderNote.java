package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;

/** Units are item counts for ordinary notes, organic points for compost.
 * Samples are always single items. Keep deficits are separate from production. */
final class OrderNote {
    static final String PIG_CHOICES="Carrots OR Potatoes OR Beetroot";
    final String key;
    // Each line is required. Within a line, options are interchangeable.
    final List<OrderNote> lines=new ArrayList<>();
    int revision;
    // Assigned only when a signed worker paper is divided into courier jobs.
    UUID claim;
    int lineRevision;
    OrderNote row(UUID id){
        for(var line:lines)if(id.equals(line.claim))return line;
        return null;
    }
    OrderNote isolated(UUID id){
        var line=row(id);
        if(line==null)return null;
        var view=new OrderNote(key,line.total,line.options,line.value,line.keep);
        view.remaining=line.remaining;
        view.revision=line.lineRevision;
        return view;
    }
    void inheritClaims(OrderNote old){
        for(var prior:old.lines)if(prior.claim!=null&&prior.remaining>0){
            for(var line:lines)if(line.claim==null&&line.index(prior.options.getFirst())==0){
                line.claim=prior.claim;
                boolean same=line.remaining==prior.remaining&&Arrays.equals(line.value,prior.value)
                    &&Arrays.equals(line.keep,prior.keep)&&line.options.size()==prior.options.size();
                for(int k=0;same&&k<line.options.size();k++)same=prior.index(line.options.get(k))==k;
                line.lineRevision=prior.lineRevision+(same?0:1);
                break;
            }
        }
    }
    int total;
    int remaining;
    final List<ItemStack> options;
    final int[] value,keep;
    OrderNote(String key,int total,List<ItemStack> items,int[] value,int[] keep){
        lines.add(this);
        this.key=key;this.total=remaining=total;
        options=items.stream().map(x->x.copyWithCount(1)).toList();
        this.value=value.clone();this.keep=keep.clone();
    }
    static OrderNote plain(ItemStack sample){
        return new OrderNote("",sample.getCount(),List.of(sample),new int[]{1},new int[]{0});
    }
    boolean add(ItemStack item,int count){
        if(count<=0||item.isEmpty())return false;
        for(var line:lines)if(line.index(item)>=0){
            if(line.total>Integer.MAX_VALUE-count)return false;
            line.total+=count;line.remaining+=count;return true;
        }
        if(lines.size()>=256)return false;
        lines.add(new OrderNote("",count,List.of(item),new int[]{1},new int[]{0}));
        return true;
    }
    // Use the root's ownership for every child row, and the actual option's
    // stack size. A pickaxe alternative must not exempt a stack of ingots.
    private boolean reusableBucket(ItemStack sample){
        return key.equals("guardian_food")&&sample.is(net.minecraft.world.item.Items.BUCKET);
    }
    // Fragments of a choice line have no individual floor. Gate the projected
    // trip once, then transfer only the physical amount still useful.
    boolean alternative(ItemStack sample){
        for(var line:lines)if(line.remaining>0&&line.index(sample)>=0)return line.options.size()>1&&line.options.stream().allMatch(s->s.getMaxStackSize()>1);
        return false;
    }
    boolean dispatchable(List<ItemStack> load){
        for(var line:lines){
            if(line.remaining<=0)continue;
            int units=0;
            for(var stack:load){
                if(stack.isEmpty())continue;
                int k=line.index(stack);
                if(k<0)continue;
                if(line.options.size()==1||key.isBlank()||key.equals("compost"))return true;
                units+=stack.getCount();
                if(units>=(stack.getMaxStackSize()+1)/2)return true;
            }
            // A complete remainder (including weighted ingredients) must never stall.
            if(units>0){
                var test=line.copyLine();
                for(var stack:load){
                    int k=test.index(stack);
                    if(k>=0)test.accept(k,stack.getCount());
                    if(test.remaining==0)return true;
                }
            }
        }
        return false;
    }
    boolean exact(ItemStack sample){return alternative(sample)||reusableBucket(sample)||key.isBlank()||key.equals("compost")||sample.getMaxStackSize()==1;}
    int minimum(ItemStack sample){
        return BatchPolicy.target(sample.getMaxStackSize(),wanted(sample),exact(sample));
    }
    int batch(ItemStack sample){
        return BatchPolicy.quantity(sample.getMaxStackSize(),wanted(sample),exact(sample));
    }
    int portion(ItemStack sample){
        return BatchPolicy.portion(sample.getMaxStackSize(),wanted(sample),exact(sample));
    }
    boolean smallRefill(){
        if(key.isBlank())return false;
        for(var line:lines)if(line.remaining>0){
            var main=line.options.getFirst();
            if(reusableBucket(main)||main.getMaxStackSize()==1||line.need(0)>=(main.getMaxStackSize()+1)/2)return false;
        }
        return true;
    }
    boolean done(){return lines.stream().allMatch(x->x.remaining==0);}
    void apply(ItemStack item,int count){
        for(var line:lines){
            int i=line.index(item);
            if(i>=0&&line.remaining>0){line.accept(i,count);revision++;return;}
        }
    }
    int wanted(ItemStack item){
        for(var line:lines){
            int i=line.index(item);
            if(i>=0&&line.remaining>0)return line.need(i);
        }
        return 0;
    }
    // Consolidate only after the courier brings the new paper to the board.
    void mergePaper(OrderNote extra){
        for(var row:extra.snapshot().lines){
            var match=lines.stream().filter(old->old.remaining>0
                &&old.options.size()==row.options.size()&&Arrays.equals(old.value,row.value)
                &&Arrays.stream(row.keep).allMatch(n->n==0)
                &&(long)old.total+row.total<=Integer.MAX_VALUE
                &&java.util.stream.IntStream.range(0,row.options.size()).allMatch(k->old.index(row.options.get(k))==k))
                .findFirst().orElse(null);
            if(match==null)lines.add(row);
            else{match.total+=row.total;match.remaining+=row.remaining;}
        }
    }
    OrderNote snapshot(){
        var first=copyLine();
        for(int i=1;i<lines.size();i++)first.lines.add(lines.get(i).copyLine());
        return first;
    }
    private OrderNote copyLine(){
        var n=new OrderNote(key,total,options,value,keep);
        n.remaining=remaining;return n;
    }
    int index(ItemStack item){
        for(int i=0;i<options.size();i++)if(ItemStack.isSameItemSameComponents(options.get(i),item))return i;
        return -1;
    }
    int need(int i){return MailSignal.units(remaining,value[i],keep[i]);}
    void accept(int i,int count){
        remaining-=MailSignal.credit(remaining,count,value[i],keep[i]);
        keep[i]=Math.max(0,keep[i]-count);
    }
    CompoundTag save(HolderLookup.Provider reg){
        var t=saveLine(reg);
        var others=new ListTag();
        for(int i=1;i<lines.size();i++)others.add(lines.get(i).saveLine(reg));
        t.put("More",others);
        return t;
    }
    private CompoundTag saveLine(HolderLookup.Provider reg){
        var t=new CompoundTag();
        if(claim!=null)t.putUUID("LineClaim",claim);
        t.putString("Key",key);t.putInt("Total",total);t.putInt("Left",remaining);
        t.putIntArray("Value",value);t.putIntArray("Keep",keep);
        var list=new ListTag();
        for(var x:options)list.add(x.save(reg));
        t.put("Options",list);
        return t;
    }
    static OrderNote load(CompoundTag t,HolderLookup.Provider reg){
        var note=loadLine(t,reg);
        if(note==null)return null;
        var others=t.getList("More",Tag.TAG_COMPOUND);
        for(int i=0;i<others.size();i++){
            var line=loadLine(others.getCompound(i),reg);
            if(line!=null)note.lines.add(line);
        }
        return note;
    }
    private static OrderNote loadLine(CompoundTag t,HolderLookup.Provider reg){
        var list=t.getList("Options",Tag.TAG_COMPOUND);
        int[] value=t.getIntArray("Value"),keep=t.getIntArray("Keep");
        if(list.isEmpty()||list.size()!=value.length||value.length!=keep.length||t.getInt("Total")<=0)return null;
        var items=new ArrayList<ItemStack>();
        for(int i=0;i<list.size();i++){
            if(value[i]<=0||keep[i]<0)return null;
            ItemStack.parse(reg,list.getCompound(i)).ifPresent(items::add);
        }
        if(items.size()!=list.size())return null;
        var n=new OrderNote(t.getString("Key"),t.getInt("Total"),items,value,keep);
        if(t.hasUUID("LineClaim"))n.claim=t.getUUID("LineClaim");
        n.remaining=Math.clamp(t.getInt("Left"),0,n.total);
        return n;
    }
}
