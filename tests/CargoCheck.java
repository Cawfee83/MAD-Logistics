package com.cawfee83.logistics;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import java.util.*;

final class CargoCheck {
    static void check(){
        var existing=new ItemStack(Items.STONE,60);
        var slots=new ArrayList<>(List.of(existing,ItemStack.EMPTY));
        var stone=new ItemStack(Items.STONE,64);
        assert Cargo.reserve(slots,stone)==64;
        assert existing.getCount()==60&&stone.getCount()==64;
        assert Cargo.reserve(slots,new ItemStack(Items.DIRT,12))==0;
        assert Cargo.reserve(slots,stone)==4;
        assert Cargo.reserve(slots,stone)==0;
        var bag=new Cargo();
        assert bag.pack.getContainerSize()==2;
        bag.pack.setItem(0,stone);
        bag.pack.setItem(1,new ItemStack(Items.DIRT,12));
        var tag=new CompoundTag();
        var registry=RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        bag.save(tag,2,registry);
        var restored=new Cargo();
        restored.load(tag,2,registry);
        assert restored.pack.getItem(0).is(Items.STONE)&&restored.pack.getItem(0).getCount()==64;
        assert restored.pack.getItem(1).is(Items.DIRT)&&restored.pack.getItem(1).getCount()==12;
        restored.load(tag,1,registry);
        assert restored.pack.isEmpty();
        System.out.println("Cargo reservations and station reload checks passed");
    }
}
