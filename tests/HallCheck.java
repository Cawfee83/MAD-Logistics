package com.cawfee83.logistics;

import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.*;
import static com.cawfee83.logistics.Logistics.*;

// Isolated JVM only. Populate a temporary block registry for the layout checks.
public class HallCheck {
    public static void main(String[] args){
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var blocks=BuiltInRegistries.BLOCK;
        ((MappedRegistry<Block>)blocks).unfreeze();
        Registry.register(blocks,CONTROL.getId(),new Warehouse());
        Registry.register(blocks,RACK.getId(),new Panel());
        Registry.register(blocks,STAND.getId(),new Hook());
        assert Warehouse.powerState(Blocks.REDSTONE_BLOCK.defaultBlockState()).getLightEmission()==7;
        assert Warehouse.powerState(Blocks.STONE.defaultBlockState()).getLightEmission()==0;
        for(var r:Rotation.values()){
            var h=new Hall(BlockPos.ZERO,r);
            var m=h.plan();
            assert m.get(h.root()).is(CONTROL.get());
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
            var old=h.legacyPlacement(h);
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
            assert Warehouse.dismantleIssue(Blocks.AIR.defaultBlockState(),Blocks.STONE.defaultBlockState())!=null;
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
                    assert layout.get(delta).is(CONTROL.get());
                    assert layout.values().stream().filter(s->s.is(CONTROL.get())).count()==1;
                    assert layout.values().stream().filter(s->s.is(RACK.get())).count()==64;
                }
            }
            System.out.println(r+" passed");
        }
    }
}
