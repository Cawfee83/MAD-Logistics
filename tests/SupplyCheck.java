package com.cawfee83.logistics;

import java.util.UUID;
import net.minecraft.nbt.*;

final class SupplyCheck {
    static void check(){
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
        book.retire(2);
        book.save(saved);
        assert saved.getList("SupplyOrders",Tag.TAG_COMPOUND).getCompound(0).getInt("Runner")==-1;
        book.load(new CompoundTag());
        assert !book.contains(id);
        System.out.println("Supply order persistence and reassignment passed");
    }
}
