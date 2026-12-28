package com.cawfee83.logistics;

import net.minecraft.core.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Inventory;
import com.cawfee83.mad_core.construction.ConstructionKit;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.*;
import static com.cawfee83.logistics.Logistics.*;

// Isolated JVM only. Populate a temporary block registry for the layout checks.
public class HallCheck {
    public static void main(String[] args){
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        checkKit();
        ShiftCheck.main(args);
        MailSignalCheck.main(args);
        MailClaimsCheck.main(args);
        SightingsCheck.main(args);
        StrollCheck.main(args);
        DoorLaneCheck.main(args);
        CargoCheck.check();
        SupplyCheck.check();
        OrderMatrix.check();
        var blocks=BuiltInRegistries.BLOCK;
        ((MappedRegistry<Block>)blocks).unfreeze();
        Registry.register(blocks,CONTROL.getId(),new Warehouse());
        Registry.register(blocks,BOARD.getId(),new RequestBoard());
        Registry.register(blocks,RACK.getId(),new Panel());
        Registry.register(blocks,STAND.getId(),new Hook());
        assert Warehouse.powerState(Blocks.REDSTONE_BLOCK.defaultBlockState()).getLightEmission()==7;
        assert Warehouse.powerState(Blocks.STONE.defaultBlockState()).getLightEmission()==0;
        for(var r:Rotation.values()){
            var h=new Hall(BlockPos.ZERO,r);
            checkTower(h.layout(true));
            var m=h.plan();
            assert h.board().equals(h.controller().relative(r.rotate(Direction.EAST)));
            assert m.get(h.board()).is(BOARD.get());
            assert m.get(h.board()).getValue(Panel.FACE)==r.rotate(Direction.SOUTH);
            assert h.writingSpot().equals(h.at(5,0,1));
            assert m.get(h.writingSpot()).isAir()&&m.get(h.writingSpot().above()).isAir();
            assert !m.get(h.writingSpot().below()).isAir();
            assert h.writingSpot().above().relative(h.boardFace().getOpposite()).equals(h.board());
            assert m.get(h.at(6,1,0)).is(Blocks.SPRUCE_DOOR);
            assert Warehouse.dismantleIssue(Blocks.SPRUCE_LOG.defaultBlockState(),m.get(h.board()))==null;
            assert Warehouse.dismantleIssue(Blocks.CHEST.defaultBlockState(),m.get(h.board()))!=null;
            var destinations=new java.util.HashSet<BlockPos>();
            for(int spot=0;spot<Shift.SPOTS;spot++){
                var aisle=h.aisle(spot);
                assert destinations.add(aisle.feet());
                assert m.get(aisle.rack()).is(RACK.get());
                assert m.get(aisle.feet()).isAir()&&m.get(aisle.feet().above()).isAir();
                assert !m.get(aisle.feet().below()).isAir();
            }
            var ground=new Hall(h.root(),r,false);
            var prior=ground.plan();
            var older=new Hall(h.root(),r,true);
            var oldRaised=older.plan();
            for(int x=6;x<=7;x++){
                assert oldRaised.get(h.at(x,0,9)).isAir();
                assert m.get(h.at(x,0,9)).is(Blocks.SPRUCE_FENCE);
                assert m.get(h.at(x,0,5)).isAir();
            }
            assert prior.get(h.root()).is(CONTROL.get())&&prior.get(h.root().above()).is(Blocks.BRICKS);
            assert m.get(h.root()).isAir()&&m.get(h.root().above()).is(CONTROL.get());
            assert m.get(h.root().below()).is(Blocks.STONE_BRICKS);
            assert prior.keySet().equals(m.keySet());
            for(var pos:m.keySet())if(!pos.equals(h.root())&&!pos.equals(h.controller()))assert prior.get(pos)==oldRaised.get(pos);
            for(int version=0;version<4;version++){
                boolean legacy=version==0;
                var model=version==3?h:version==2?older:ground;
                var guard=new HallProtection();
                var layout=legacy?model.legacyPlacement(h):model.plan();
                guard.index(model,legacy);
                for(var cell:layout.entrySet()){
                    var pos=cell.getKey();
                    var state=cell.getValue();
                    assert guard.matches(pos,state)==(!state.isAir()&&!pos.equals(model.power()));
                    assert !guard.matches(pos,Blocks.CHEST.defaultBlockState());
                }
                assert guard.matches(model.board(),Blocks.SPRUCE_LOG.defaultBlockState());
                assert guard.matches(model.board(),layout.get(model.board()).cycle(RequestBoard.ACTIVE));
                var wall=h.at(0,0,0);
                assert guard.matches(wall,layout.get(wall));
                guard.recordReplacement(wall);
                var restored=HallProtection.load(guard.save(new net.minecraft.nbt.CompoundTag(),null),null);
                restored.index(model,legacy);
                assert !restored.matches(wall,layout.get(wall))&&restored.replaced(model.controller(),wall);
                assert restored.matches(model.controller(),layout.get(model.controller()));
                restored.remove(model.controller());
                assert !restored.matches(model.controller(),layout.get(model.controller()))&&!restored.replaced(model.controller(),wall);
            }
            var starter=h.at(2,-3,5);
            assert Crew.hook(h,0).equals(starter);
            for(int i=0;i<4;i++){
                assert Crew.station(h,Crew.hook(h,i))==i;
                assert m.get(Crew.hook(h,i)).is(STAND.get());
                assert m.get(Crew.bed(h,i)).is(Blocks.CYAN_BED);
                assert m.get(Crew.bed(h,i)).getValue(BedBlock.PART)==net.minecraft.world.level.block.state.properties.BedPart.HEAD;
                var out=Crew.bedOut(h,i);
                var foot=Crew.bed(h,i).relative(out);
                assert m.get(foot).getValue(BedBlock.PART)==net.minecraft.world.level.block.state.properties.BedPart.FOOT;
                assert m.get(foot).getValue(BedBlock.FACING)==out.getOpposite();
                var landing=foot.relative(out);
                assert m.get(landing).isAir()&&m.get(landing.above()).isAir()&&!m.get(landing.below()).isAir();
                var feet=Crew.approach(h,i);
                assert m.get(feet).isAir()&&m.get(feet.above()).isAir()&&!m.get(feet.below()).isAir();
            }
            assert m.get(h.controller()).is(CONTROL.get());
            assert m.values().stream().filter(s->s.is(RACK.get())).count()==64;
            assert m.values().stream().filter(s->s.is(STAND.get())).count()==4;
            assert m.values().stream().filter(s->s.is(STAND.get())&&s.getValue(Hook.PACKED)).count()==1;
            assert m.values().stream().filter(s->s.is(Blocks.CYAN_BED)).count()==8;
            for(int x:new int[]{1,12})for(int z:new int[]{3,4,6,7,9,10,12,13})for(int y=0;y<4;y++){
                assert m.get(h.at(x,y,z)).isAir();
                var back=m.get(h.at(x==1?0:13,y,z));
                assert back.is(RACK.get());
                assert back.getValue(Panel.FACE)==r.rotate(x==1?Direction.EAST:Direction.WEST);
            }
            var old=ground.legacyPlacement(h);
            assert m.values().stream().noneMatch(s->s.is(Blocks.GLASS));
            assert old.values().stream().noneMatch(s->s.is(Blocks.GLASS_PANE));
            for(var e:m.entrySet()){
                var pos=e.getKey();var state=e.getValue();
                if(state.is(Blocks.GLASS_PANE)){
                    assert old.get(pos).is(Blocks.GLASS);
                    int arms=0;
                    for(var dir:Direction.Plane.HORIZONTAL){
                        if(state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir))){
                            arms++;
                            assert !m.get(pos.relative(dir)).isAir();
                            assert state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir.getOpposite()));
                        }
                    }
                    assert arms==2;
                }
                if(state.is(STAND.get())){
                    assert Warehouse.dismantleIssue(Blocks.AIR.defaultBlockState(),old.get(pos))==null;
                    assert Warehouse.dismantleIssue(Blocks.AIR.defaultBlockState(),state)==null;
                    assert Warehouse.dismantleIssue(Blocks.CHEST.defaultBlockState(),state)!=null;
                    assert Warehouse.dismantleIssue(Blocks.STONE.defaultBlockState(),state)!=null;
                    assert Warehouse.dismantleIssue(state.cycle(Hook.PACKED),state)!=null;
                }
            }
            assert Warehouse.dismantleIssue(Blocks.AIR.defaultBlockState(),Blocks.STONE.defaultBlockState())==null;
            for(int x:new int[]{6,7})for(int z=5;z<=8;z++){
                var stair=h.at(x,4-z,z);
                assert old.get(stair.below()).is(Blocks.SPRUCE_STAIRS);
                assert m.get(stair.below()).is(Blocks.STONE_BRICKS);
                assert m.get(stair).getValue(StairBlock.FACING)==r.rotate(Direction.NORTH);
                if(z==5)assert m.get(h.at(x,-1,4)).is(Blocks.SPRUCE_PLANKS);
                if(z==8)assert m.get(h.at(x,-5,9)).is(Blocks.STONE_BRICKS);
                assert m.get(stair).is(Blocks.SPRUCE_STAIRS);
                for(int y=1;y<=2;y++)assert m.get(stair.above(y)).isAir();
            }
            for(var facing:java.util.List.of(Direction.EAST,Direction.WEST)){
                var in=r.rotate(facing);
                var a=h.at(1,0,3);
                var b=a.relative(in.getClockWise());
                var chest=Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,in);
                var left=chest.setValue(ChestBlock.TYPE,net.minecraft.world.level.block.state.properties.ChestType.LEFT);
                var right=chest.setValue(ChestBlock.TYPE,net.minecraft.world.level.block.state.properties.ChestType.RIGHT);
                assert Hall.joined(left,a,b,in)&&Hall.joined(right,b,a,in);
                assert !Hall.joined(chest,a,b,in)&&!Hall.joined(right,a,b,in)&&!Hall.joined(left,a,b,in.getOpposite());
            }
            for(var delta:java.util.List.of(BlockPos.ZERO,h.marks().getFirst(),new BlockPos(-2,1,4),new BlockPos(27,-1,0))){
                for(var turn:Rotation.values()){
                    var shifted=new Hall(delta,turn);
                    var layout=shifted.placement(h);
                    assert layout.keySet().containsAll(h.marks())&&layout.containsKey(h.root());
                    assert layout.get(delta).isAir()&&layout.get(delta.above()).is(CONTROL.get());
                    assert layout.values().stream().filter(s->s.is(CONTROL.get())).count()==1;
                    assert layout.values().stream().filter(s->s.is(RACK.get())).count()==64;
                }
            }
            System.out.println(r+" passed");
        }
    }

    static void checkTower(Hall t){
        var map=t.plan();
        assert map.get(t.controller()).is(CONTROL.get())&&map.get(t.power()).isAir();
        assert map.get(t.board()).is(BOARD.get())&&map.get(t.writingSpot()).isAir();
        assert map.values().stream().filter(s->s.is(STAND.get())).count()==4;
        assert map.values().stream().filter(s->s.is(STAND.get())&&s.getValue(Hook.PACKED)).count()==1;
        var storage=new java.util.HashSet<BlockPos>();
        for(int i=0;i<4;i++){
            assert map.get(Crew.hook(t,i)).is(STAND.get());
            assert map.get(Crew.bed(t,i)).is(Blocks.CYAN_BED);
            assert map.get(Crew.approach(t,i)).isAir();
        }
        for(int i=0;i<8;i++){
            var feet=t.stance(i);
            assert map.get(feet).isAir()&&map.get(feet.above()).isAir()&&!map.get(feet.below()).isAir();
            for(int shelf=0;shelf<4;shelf++)for(int half=0;half<2;half++){
                var pos=t.chest(i,shelf).relative(t.rotation().rotate(Direction.SOUTH),half);
                assert storage.add(pos)&&map.get(pos).isAir();
                assert map.get(pos.relative(t.inward(i).getOpposite())).is(RACK.get());
            }
        }
        assert storage.size()==64;
        // Ascending nodes also check the higher step's headroom at the
        // previous position. A two-block slot stalls the worker halfway.
        for(int x=4;x<=5;x++)for(int z=3;z<=7;z++){
            var step=t.at(x,z-3,z);
            assert map.get(step).is(Blocks.SPRUCE_STAIRS);
            for(int y=1;y<=3;y++)assert map.get(step.above(y)).isAir();
        }
        var guard=new HallProtection();guard.index(t,false);
        var saved=HallProtection.load(guard.save(new net.minecraft.nbt.CompoundTag(),null),null);
        assert saved.matches(t.at(0,7,2),map.get(t.at(0,7,2)));
    }
    static void checkKit(){
        var recipe=java.util.List.of(new ConstructionKit.Material("Logs",Items.OAK_LOG,5,
            s->s.is(Items.OAK_LOG)||s.is(Items.BIRCH_LOG)));
        var kit=new ConstructionKit(recipe);
        var oak=new ItemStack(Items.OAK_LOG,2);
        oak.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Mine"));
        var birch=new ItemStack(Items.BIRCH_LOG,9);
        assert kit.deposit(0,new ItemStack(Items.STONE),false)==0;
        assert kit.deposit(0,oak,true)==1&&oak.getCount()==1;
        assert kit.deposit(0,oak,false)==1&&oak.isEmpty();
        var lookup=net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var loaded=new ConstructionKit(recipe);
        loaded.load(kit.save(lookup),lookup);
        assert loaded.count(0)==2&&!loaded.complete();
        assert loaded.deposit(0,birch,false)==3&&birch.getCount()==6&&loaded.complete();
        assert loaded.deposit(0,birch,true)==0;
        var inv=new Inventory(null);
        for(int i=0;i<36;i++)inv.setItem(i,new ItemStack(Items.STONE,64));
        loaded.collect(inv);
        assert loaded.complete();
        inv.setItem(0,new ItemStack(Items.BIRCH_LOG,63));
        loaded.collect(inv);
        assert loaded.count(0)==4&&inv.getItem(0).getCount()==64;
        kit.load(loaded.save(lookup),lookup);
        inv.setItem(1,ItemStack.EMPTY);
        inv.setItem(2,ItemStack.EMPTY);
        kit.collect(inv);
        kit.collect(inv);
        assert kit.empty()&&inv.getItem(1).getCount()==2&&inv.getItem(1).getHoverName().getString().equals("Mine");
        assert inv.getItem(2).is(Items.BIRCH_LOG)&&inv.getItem(2).getCount()==2;
        assert kit.deposit(0,birch,true)==1;
        var drops=new java.util.ArrayList<ItemStack>();
        kit.drain(drops::add);
        kit.drain(drops::add);
        assert drops.size()==1&&drops.getFirst().getCount()==1&&kit.empty();
        System.out.println("Kit deposits, persistence, refunds and drops passed");
    }
}
