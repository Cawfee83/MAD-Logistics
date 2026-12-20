package com.cawfee83.logistics;

import java.util.UUID;
import java.util.List;
import net.minecraft.world.item.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;

final class SupplyCheck {
    static void check(){
        var reg=RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var carrots=new ItemStack(Items.CARROT);
        var potatoes=new ItemStack(Items.POTATO);
        var wheat=new ItemStack(Items.WHEAT);
        var axe=new ItemStack(Items.IRON_AXE);
        var paper=OrderNote.plain(carrots.copyWithCount(32));
        assert paper.add(potatoes,16)&&paper.add(wheat,42)&&paper.add(axe,1);
        paper.apply(carrots,32);paper.apply(potatoes,16);
        paper=OrderNote.load(paper.save(reg),reg);
        assert paper.lines.size()==4&&paper.wanted(carrots)==0&&paper.wanted(wheat)==42;
        paper.apply(wheat,42);assert !paper.done();
        paper.apply(axe,1);assert paper.done();
        var big=new OrderNote("compost",4800,List.of(carrots,wheat),new int[]{4,3},new int[]{0,0});
        assert big.need(0)==1200&&big.need(1)==1600;
        var available=big.snapshot();
        for(int trip=0;trip<9;trip++){
            available.apply(carrots,64);available.apply(carrots,64);
        }
        assert available.need(0)==48&&big.need(0)==1200;
        available.apply(wheat,64);assert available.done();
        var book=new SupplyBook();
        var data=new CompoundTag();
        var orders=new ListTag();
        var id=UUID.randomUUID();
        var row=new CompoundTag();
        row.putUUID("Id",id);
        row.putInt("Messenger",-1);
        row.putInt("Runner",2);
        row.putLong("Box",1234567L);
        row.putInt("Slot",3);
        orders.add(row);
        data.put("SupplyOrders",orders);
        book.load(data);
        assert book.contains(id)&&!book.contains(UUID.randomUUID());
        var saved=new CompoundTag();
        book.save(saved);
        assert saved.equals(data);
        // Older saves with a four-person team must keep at most two.
        row.putInt("Runners",15);row.putInt("Away",10);
        book.load(data);book.save(saved);
        assert saved.getList("SupplyOrders",Tag.TAG_COMPOUND).getCompound(0).getInt("Runners")==10;
        row.putInt("Runners",6);row.putInt("Away",2);
        book.load(data);book.retire(1);
        book.save(saved);
        assert saved.getList("SupplyOrders",Tag.TAG_COMPOUND).getCompound(0).getInt("Runner")==2;
        book.retire(2);
        book.save(saved);
        assert saved.getList("SupplyOrders",Tag.TAG_COMPOUND).getCompound(0).getInt("Runner")==-1;
        book.load(new CompoundTag());
        assert !book.contains(id);
        System.out.println("Supply order persistence and reassignment passed");
    }
}
