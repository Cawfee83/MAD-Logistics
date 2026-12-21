package com.cawfee83.logistics;

import com.cawfee83.mad_core.CargoScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class PackScreen extends CargoScreen<PackMenu>{
    PackScreen(PackMenu menu,Inventory inv,Component title){super(menu,inv,title);}
    @Override protected String activity(){return menu.activity();}
}
