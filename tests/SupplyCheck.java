package com.cawfee83.logistics;

import java.util.UUID;
import java.util.List;
import net.minecraft.world.item.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;

final class SupplyCheck {
    private static void checkRefills(){
        var recent=new RefillHistory();
        var dye=new ItemStack(Items.MAGENTA_DYE);
        var lapis=new ItemStack(Items.LAPIS_LAZULI);
        var need=new OrderNote("sheep_feed",1,List.of(dye,lapis),new int[]{1,1},new int[]{0,0});
        assert recent.bonus(need,lapis,0)==0;
        recent.delivered(need,lapis,1,100);
        assert recent.bonus(need,lapis,2500)==0;
        recent.delivered(need,lapis,1,2500);
        assert recent.bonus(need,lapis,4900)==1;
        assert recent.bonus(need,dye,4900)==0;
        assert recent.bonus(OrderNote.plain(lapis),lapis,4900)==0;
        assert RefillHistory.extra(1,1,4)==0&&RefillHistory.extra(16,1,4)==1;
        assert RefillHistory.extra(64,1,4)==3&&RefillHistory.extra(64,4,4)==0;
        assert recent.bonus(need,lapis,12101)==0;
        recent.clear();
    }
    static void check(){
        var reg=RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        checkRefills();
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
        var stone=new ItemStack(Items.COBBLESTONE);
        var mining=new OrderNote("mine_supplies",128,List.of(stone),new int[]{1},new int[]{0});
        mining.apply(stone,64);
        var fresh=new OrderNote("mine_supplies",64,List.of(stone),new int[]{1},new int[]{0});
        assert WorkerMail.sameMineOrder(mining,fresh);
        fresh.apply(stone,32);
        assert !WorkerMail.sameMineOrder(mining,fresh);
        assert !WorkerMail.sameMineOrder(null,mining)&&WorkerMail.sameMineOrder(null,null);
        var book=new SupplyBook();
        var data=new CompoundTag();
        var orders=new ListTag();
        var id=UUID.randomUUID();
        var row=new CompoundTag();
        row.putUUID("Id",id);
        row.putInt("Messenger",-1);
        row.putInt("Runner",2);
        row.putInt("CargoSlots",1);
        row.putLong("Box",1234567L);
        row.putInt("Slot",3);
        orders.add(row);
        data.put("SupplyOrders",orders);
        book.load(data);
        assert book.contains(id)&&!book.contains(UUID.randomUUID());
        var saved=new CompoundTag();
        book.save(saved);
        // Pre-batching orders have no deadline. Saving normalizes them to
        // zero so the first claim can start a fresh wait window.
        var normalized=data.copy();
        normalized.getList("SupplyOrders",Tag.TAG_COMPOUND).getCompound(0).putLong("PartialAt",0L);
        assert saved.equals(normalized):"Legacy order migration changed unrelated fields: "+saved;

        // A running deadline must survive reload without truncation or reset.
        row.putLong("PartialAt",4_294_967_321L);
        book.load(data);book.save(saved);
        assert saved.equals(data):"Active order deadline failed to round-trip: "+saved;
        var packs=new Cargo[]{new Cargo(),new Cargo(),new Cargo(),new Cargo()};
        packs[2].pack.setItem(0,wheat.copy());
        packs[2].pack.setItem(1,potatoes.copy()); // return freight
        packs[2].pack.setItem(17,wheat.copy());
        var second=row.copy();
        second.putUUID("Id",UUID.randomUUID());
        second.putLong("Box",7654321L);
        second.putLong("PartialAt",9876543L);
        second.putInt("CargoSlots",1<<17);
        second.putInt("Away",4);
        orders.add(second);
        book.load(data);book.restoreSlots(packs);book.save(saved);
        assert saved.equals(data);
        second.putInt("CargoSlots",(1<<17)|1);
        book.load(data);book.restoreSlots(packs);book.save(saved);
        assert saved.getList("SupplyOrders",Tag.TAG_COMPOUND).getCompound(1).getInt("CargoSlots")==1<<17;
        book.retire(2);book.save(saved);
        for(var entry:saved.getList("SupplyOrders",Tag.TAG_COMPOUND))
            assert ((CompoundTag)entry).getInt("Runner")==-1&&!((CompoundTag)entry).contains("CargoSlots");
        assert packs[2].pack.getItem(17).is(Items.WHEAT);
        // Legacy team trips migrate to a single departed owner.
        orders.remove(1);
        row.remove("CargoSlots");
        row.putInt("Runners",15);row.putInt("Away",10);
        packs[1].pack.setItem(3,wheat.copy());
        book.load(data);book.restoreSlots(packs);book.save(saved);
        var migrated=saved.getList("SupplyOrders",Tag.TAG_COMPOUND).getCompound(0);
        assert migrated.getInt("Runner")==1&&migrated.getInt("CargoSlots")==8&&!migrated.contains("Runners");
        book.load(new CompoundTag());
        assert !book.contains(id);
        System.out.println("Supply order persistence and reassignment passed");
    }
}
