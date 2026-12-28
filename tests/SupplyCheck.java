package com.cawfee83.logistics;

import java.util.UUID;
import java.util.List;
import net.minecraft.world.item.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;

final class SupplyCheck {
    private static void checkRepeatOrders(){
        var food=List.of(new ItemStack(Items.BEEF),new ItemStack(Items.CHICKEN));
        for(String key:List.of("guardian_food","cow_feed","pig_feed","chicken_feed","sheep_feed","farmer","forestry_supplies","mine_supplies","compost")){
            var first=new OrderNote(key,64,food,new int[]{1,1},new int[2]);
            first.apply(food.get(1),32);
            var slots=new OrderNote[]{first,null,OrderNote.plain(food.getFirst()),null};
            var draft=new boolean[4];
            var papers=new WorkerMail.Papers(null,key,slots,draft);
            papers.allocate(new OrderNote(key,48,food,new int[]{1,1},new int[2]),new OrderReview(List.of()),false,true);
            assert papers.fresh==null;
            papers.allocate(new OrderNote(key,64,food,new int[]{1,1},new int[2]),new OrderReview(List.of(food.getFirst())),false,true);
            assert papers.fresh==null;
            papers.allocate(new OrderNote(key,64,food,new int[]{1,1},new int[2]),new OrderReview(List.of()),false,true);
            assert papers.fresh.remaining==32&&first.remaining==32&&first.total==64;
            slots[1]=papers.fresh;
            var repeat=new WorkerMail.Papers(null,key,slots,draft);
            repeat.allocate(new OrderNote(key,64,food,new int[]{1,1},new int[2]),new OrderReview(List.of()),true,true);
            assert repeat.fresh==null&&repeat.retained[0].remaining==32&&repeat.retained[1].remaining==32;
            var review=new OrderReview(List.of(food.getFirst().copyWithCount(8)));
            assert review.reduceNext(first,key,false,i->48,null).remaining==32;
            assert review.reduceNext(slots[1],key,false,i->48,null).remaining==8;
            first.mergePaper(slots[1]);
            assert first.lines.size()==1&&first.remaining==64&&first.total==96;
            first.apply(food.get(0),64);
            assert first.done();
        }
    }
    private static void checkMixedLoads(){
        var meats=List.of(new ItemStack(Items.BEEF),new ItemStack(Items.CHICKEN),
            new ItemStack(Items.MUTTON),new ItemStack(Items.PORKCHOP));
        var paper=new OrderNote("guardian_food",64,meats,new int[]{1,1,1,1},new int[4]);
        var left=paper.snapshot();
        var pack=new java.util.ArrayList<ItemStack>(java.util.Collections.nCopies(Cargo.capacity(0),ItemStack.EMPTY));
        var inbox=new java.util.ArrayList<ItemStack>(java.util.Collections.nCopies(4,ItemStack.EMPTY));
        for(int i=0;i<4;i++){
            var part=meats.get(i).copyWithCount(16);
            assert left.minimum(part)==1&&left.portion(part)==64-16*i;
            assert Cargo.reserve(pack,part)==16;
            left.apply(part,16);
            assert paper.dispatchable(pack)==(i>=1);
        }
        assert left.done()&&paper.remaining==64;
        for(var part:pack){
            int n=BatchPolicy.fit(64,paper.batch(part),part.getCount(),paper.exact(part));
            assert n==16&&Cargo.reserve(inbox,part)==16;
            paper.apply(part,n);
        }
        assert paper.done();
        var fish=new OrderNote("guardian_food",64,List.of(new ItemStack(Items.COD),new ItemStack(Items.SALMON)),new int[]{1,1},new int[2]);
        fish.lines.add(new OrderNote("guardian_food",64,meats,new int[]{1,1,1,1},new int[4]));
        assert !fish.dispatchable(List.of(new ItemStack(Items.COD,16),new ItemStack(Items.BEEF,16)));
        assert fish.dispatchable(pack);
        var wood=new OrderNote("mine_supplies",40,List.of(new ItemStack(Items.STICK),new ItemStack(Items.OAK_PLANKS)),new int[]{1,2},new int[2]);
        assert wood.dispatchable(List.of(new ItemStack(Items.STICK,8),new ItemStack(Items.OAK_PLANKS,16)));
        assert !wood.dispatchable(List.of(new ItemStack(Items.STICK,8),new ItemStack(Items.OAK_PLANKS,15)));
    }
    private static void checkAutomaticBatches(){
        assert java.util.Arrays.equals(BatchPolicy.combine(64,32,64,20,12),new int[]{20,12});
        assert BatchPolicy.combine(64,32,64,20,11).length==0;
        assert BatchPolicy.combine(64,32,31,20,12).length==0;
        assert java.util.Arrays.equals(BatchPolicy.combine(64,32,64,0,14,12,10),new int[]{0,14,12,6});
        assert java.util.Arrays.equals(BatchPolicy.combine(16,8,16,3,10),new int[]{3,5});
        var seed=new ItemStack(Items.WHEAT_SEEDS);
        var wheat=new ItemStack(Items.WHEAT);
        var egg=new ItemStack(Items.EGG);
        var pick=new ItemStack(Items.IRON_PICKAXE);
        var iron=new ItemStack(Items.IRON_INGOT);
        var planks=new ItemStack(Items.OAK_PLANKS);
        var stick=new ItemStack(Items.STICK);
        for(String key:List.of("chicken_feed","cow_feed","pig_feed","sheep_feed","farmer","mine_supplies")){
            var note=new OrderNote(key,1,List.of(seed),new int[]{1},new int[]{0});
            assert note.wanted(seed)==1&&note.batch(seed)==32;
            assert note.add(wheat,1)&&note.snapshot().batch(wheat)==32;
            note.apply(seed,32);
            assert note.batch(seed)==0&&note.batch(wheat)==32;
            note.apply(wheat,32);
            assert note.done();
        }
        var compost=new OrderNote("compost",1,List.of(egg,wheat),new int[]{2,4},new int[]{0,0});
        assert compost.batch(egg)==1&&compost.batch(wheat)==1;
        compost.apply(egg,1);
        assert compost.done()&&compost.batch(wheat)==0;
        // Compost orders round up only to the next whole item, even after partial delivery.
        var mixed=new OrderNote("compost",13,List.of(egg,wheat),new int[]{2,4},new int[]{0,0});
        assert mixed.batch(egg)==7&&mixed.batch(wheat)==4;
        mixed.apply(wheat,3);
        assert mixed.remaining==1&&mixed.batch(egg)==1&&mixed.batch(wheat)==1;
        mixed.apply(egg,1);
        assert mixed.done();
        var tools=new OrderNote("mine_supplies",3,List.of(pick,iron),new int[]{3,1},new int[]{0,0});
        assert tools.batch(pick)==1&&tools.batch(iron)==32;
        var wood=new OrderNote("mine_supplies",64,List.of(stick,planks),new int[]{1,2},new int[]{0,0});
        assert wood.batch(stick)==64&&wood.batch(planks)==32;
        assert OrderNote.plain(seed).batch(seed)==1;
    }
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
    private static void checkReview(){
        var wheat=new ItemStack(Items.WHEAT);
        var carrots=new ItemStack(Items.CARROT);
        var potatoes=new ItemStack(Items.POTATO);
        var manual=OrderNote.plain(wheat.copyWithCount(32));
        manual.add(carrots,12);
        var empty=new OrderReview(List.of());
        assert empty.reduce(manual,"farmer",false,i->0,null)==manual;
        assert empty.reduce(manual,"",false,i->0,null)==manual;
        assert manual.wanted(wheat)==32&&manual.wanted(carrots)==12;
        var paper=new OrderNote("farmer",32,List.of(wheat),new int[]{1},new int[]{0});
        paper.add(carrots,64);
        paper.apply(wheat,8);
        assert empty.reduce(paper,"farmer",true,i->0,null)==paper;
        assert empty.reduce(paper,"other",false,i->0,null)==paper;
        assert empty.reduce(paper,"farmer",false,i->0,null)==null;
        var reduced=new OrderReview(List.of(wheat.copyWithCount(4))).reduce(paper,"farmer",false,
            i->i==Items.WHEAT?16:128,null);
        assert reduced.remaining==12&&reduced.total==20&&reduced.wanted(carrots)==64;
        // Both runners may leave with old quantities. Each handoff sees the live balance.
        var packed=reduced.snapshot();
        int firstDrop=Math.min(8,packed.wanted(wheat));
        packed.apply(wheat,firstDrop);
        int otherDrop=Math.min(16,packed.wanted(wheat));
        packed.apply(wheat,otherDrop);
        assert firstDrop==8&&otherDrop==4&&packed.wanted(wheat)==0&&packed.wanted(carrots)==64;
        assert manual.wanted(wheat)==32;
        var second=empty.reduce(reduced,"farmer",false,i->i==Items.CARROT?8:0,null);
        assert second.key.equals("farmer")&&second.lines.size()==1&&second.wanted(carrots)==8;
        var weighted=new OrderNote("compost",48,List.of(carrots,potatoes),new int[]{4,3},new int[]{0,1});
        var rest=new OrderReview(List.of(potatoes.copyWithCount(5))).reduce(weighted,"compost",false,i->24,i->1);
        assert rest.remaining==12&&rest.wanted(potatoes)==4;
        var shared=new OrderNote("mine_supplies",1,List.of(wheat,potatoes),new int[]{1,1},new int[2]);
        shared.lines.add(new OrderNote("",1,List.of(carrots,potatoes),new int[]{1,1},new int[2]));
        var single=new OrderReview(List.of(potatoes)).reduce(shared,"mine_supplies",false,i->1,null);
        assert single!=null&&single.wanted(carrots)==1&&single.wanted(wheat)==0;
        shared.apply(potatoes,1);
        assert shared.wanted(potatoes)==1;
        shared.apply(potatoes,1);
        assert shared.done();
        assert com.cawfee83.mad_core.logistics.WorkerDemand.missing(64,8,52)==20;
        assert com.cawfee83.mad_core.logistics.WorkerDemand.missing(0,8,0)==0;
    }
    static void check(){
        checkReview();
        var reg=RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        checkRefills();
        checkAutomaticBatches();
        checkMixedLoads();
        checkRepeatOrders();
        for(String owner:List.of("guardian_food","cow_feed","farmer","mine_supplies","future_worker")){
            var meals=new OrderNote(owner,64,List.of(new ItemStack(Items.BEEF),new ItemStack(Items.CHICKEN)),new int[]{1,1},new int[2]);
            meals.add(new ItemStack(Items.COD),64);
            meals.add(new ItemStack(Items.BUCKET),1);
            var ids=SupplyBook.issueLines(meals);
            assert ids.size()==3&&ids.stream().distinct().count()==3;
            var savedMeals=OrderNote.load(meals.save(reg),reg);
            var meat=savedMeals.isolated(ids.getFirst());
            assert meat.wanted(new ItemStack(Items.COD))==0;
            meat.apply(new ItemStack(Items.BEEF),16);
            meat.apply(new ItemStack(Items.CHICKEN),16);
            assert meat.remaining==32&&savedMeals.isolated(ids.get(1)).remaining==64;
            var revised=new OrderNote(owner,48,List.of(new ItemStack(Items.COD)),new int[]{1},new int[1]);
            revised.inheritClaims(savedMeals);
            assert revised.isolated(ids.get(1)).revision==1;
            var untouched=new OrderNote(owner,64,List.of(new ItemStack(Items.COD)),new int[]{1},new int[1]);
            untouched.inheritClaims(savedMeals);
            assert untouched.isolated(ids.get(1)).revision==0;
            assert revised.row(ids.getFirst())==null&&revised.row(ids.get(1))==revised;
            assert savedMeals.isolated(ids.get(2)).key.equals(owner);
        }
        var manualList=OrderNote.plain(new ItemStack(Items.BEEF));
        manualList.add(new ItemStack(Items.COD),16);
        assert SupplyBook.issueLines(manualList).isEmpty();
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
        assert WorkerMail.sameOrder(mining,fresh);
        fresh.apply(stone,32);
        assert !WorkerMail.sameOrder(mining,fresh);
        assert !WorkerMail.sameOrder(null,mining)&&WorkerMail.sameOrder(null,null);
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
        normalized.put("DeliveryReports",new ListTag());
        var migratedRow=normalized.getList("SupplyOrders",Tag.TAG_COMPOUND).getCompound(0);
        migratedRow.putLong("PartialAt",0L);
        migratedRow.putBoolean("RackLoad",false);
        migratedRow.putIntArray("RackCredits",new int[0]);
        assert saved.equals(normalized):"Legacy order migration changed unrelated fields: "+saved;

        // A running deadline must survive reload without truncation or reset.
        data=normalized;
        orders=data.getList("SupplyOrders",Tag.TAG_COMPOUND);
        row=orders.getCompound(0);
        row.putLong("PartialAt",4_294_967_321L);
        row.putBoolean("RackLoad",true);
        row.putIntArray("RackCredits",new int[]{12,4});
        var report=new CompoundTag();
        report.putUUID("Ticket",UUID.randomUUID());
        report.putInt("Courier",2);
        var reports=new ListTag();
        reports.add(report);
        data.put("DeliveryReports",reports);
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
        // Same mailbox, same paper, independent owners and pack slots after reload.
        var parallel=data.copy();
        var pair=parallel.getList("SupplyOrders",Tag.TAG_COMPOUND);
        var common=UUID.randomUUID();
        pair.getCompound(0).putUUID("Paper",common);
        var fish=pair.getCompound(1);
        fish.putUUID("Paper",common);
        fish.putLong("Box",row.getLong("Box"));
        fish.putInt("Runner",1);fish.putInt("Away",2);fish.putInt("CargoSlots",1);
        packs[1].pack.setItem(0,new ItemStack(Items.COD));
        book.load(parallel);book.restoreSlots(packs);book.save(saved);
        assert book.contains(common)&&saved.equals(parallel);
        book.retire(1);book.save(saved);
        assert saved.getList("SupplyOrders",Tag.TAG_COMPOUND).getCompound(0).getInt("Runner")==2;
        packs[1].pack.setItem(0,ItemStack.EMPTY);
        second.putInt("CargoSlots",(1<<17)|1);
        book.load(data);book.restoreSlots(packs);book.save(saved);
        assert saved.getList("SupplyOrders",Tag.TAG_COMPOUND).getCompound(1).getInt("CargoSlots")==1<<17;
        book.retire(2);book.save(saved);
        assert saved.getList("DeliveryReports",Tag.TAG_COMPOUND).getCompound(0).getInt("Courier")==-1;
        for(var entry:saved.getList("SupplyOrders",Tag.TAG_COMPOUND))
            assert ((CompoundTag)entry).getInt("Runner")==-1&&!((CompoundTag)entry).contains("CargoSlots");
        assert packs[2].pack.getItem(17).is(Items.WHEAT);
        // Legacy team trips migrate to a single departed owner.
        orders.remove(1);
        row.remove("CargoSlots");
        row.remove("RackLoad");
        row.remove("RackCredits");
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
