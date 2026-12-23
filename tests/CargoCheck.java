package com.cawfee83.logistics;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import java.util.*;

final class CargoCheck {
    static void check(){
        var inbox=new net.minecraft.world.SimpleContainer(6);
        for(int i=0;i<5;i++)inbox.setItem(i,new ItemStack(Items.CARROT,64-i));
        inbox.setItem(5,new ItemStack(Items.IRON_AXE));
        var preview=WorkerMail.contents(inbox,false);
        assert preview.size()==6;
        preview.getFirst().shrink(1);
        assert inbox.getItem(0).getCount()==64;
        var collected=WorkerMail.contents(inbox,true);
        assert inbox.isEmpty()&&collected.size()==6&&collected.getLast().is(Items.IRON_AXE);
        assert collected.stream().mapToInt(ItemStack::getCount).sum()==311;
        assert WorkerMail.contents(inbox,true).isEmpty();
        var existing=new ItemStack(Items.STONE,60);
        var slots=new ArrayList<>(List.of(existing,ItemStack.EMPTY));
        var stone=new ItemStack(Items.STONE,64);
        assert Cargo.reserve(slots,stone)==64;
        assert existing.getCount()==60&&stone.getCount()==64;
        assert Cargo.reserve(slots,new ItemStack(Items.DIRT,12))==0;
        assert Cargo.reserve(slots,stone)==4;
        assert Cargo.reserve(slots,stone)==0;
        var bag=new Cargo();
        assert bag.pack.getContainerSize()==18;
        int[] expected={4,6,9,12,18};
        for(int level=0;level<expected.length;level++){
            bag.pack.clearContent();
            for(int i=0;i<expected[level];i++){
                assert bag.nextSlot(level)==i;
                bag.pack.setItem(i,stone.copy());
            }
            assert bag.nextSlot(level)==-1;
        }
        bag.pack.removeItemNoUpdate(2);
        assert bag.nextSlot(0)==-1;
        assert bag.nextSlot(4)==2;
        bag.pack.setItem(0,stone);
        bag.pack.setItem(1,new ItemStack(Items.DIRT,12));
        var tag=new CompoundTag();
        var registry=RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        bag.save(tag,2,registry);
        var restored=new Cargo();
        restored.load(tag,2,registry);
        assert restored.pack.getItem(0).is(Items.STONE)&&restored.pack.getItem(0).getCount()==64;
        assert restored.pack.getItem(1).is(Items.DIRT)&&restored.pack.getItem(1).getCount()==12;
        assert restored.pack.getItem(17).is(Items.STONE);
        assert restored.nextSlot(0)==-1;
        restored.load(tag,1,registry);
        assert restored.pack.isEmpty();
        System.out.println("Cargo reservations and station reload checks passed");
    }
}
