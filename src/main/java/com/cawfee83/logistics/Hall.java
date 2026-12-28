package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.Blocks.*;
import static com.cawfee83.logistics.Logistics.*;

record Hall(BlockPos root,Rotation rotation,boolean raisedController,boolean rearRail,boolean tower) {
    Hall(BlockPos root,Rotation rotation,boolean raised,boolean rearRail){this(root,rotation,raised,rearRail,false);}
    Hall layout(boolean compact){return new Hall(root,rotation,raisedController,rearRail,compact);}
    String title(){return tower?"Warehouse Tower":"Distribution Hall";}
    int width(){return tower?11:WIDTH;}
    int depth(){return tower?10:DEPTH;}
    // Rack numbers retain the eight-column controller UI. Each owns four pairs.
    int rackX(int rack){return rack<4?1:width()-2;}
    int rackZ(int rack){return tower?2+3*(rack%2):bay(rack%4);}
    int deck(int rack){return tower&&(rack&2)!=0?5:0;}
    Direction inward(int rack){return rotation.rotate(rack<4?EAST:WEST);}
    BlockPos chest(int rack,int shelf){return at(rackX(rack),deck(rack)+shelf,rackZ(rack));}
    BlockPos stance(int rack){return chest(rack,0).relative(inward(rack));}
    // Keep the footprint, foundation markers and basement anchored at the original Y.
    Hall(BlockPos root,Rotation rotation){this(root,rotation,true,true);}
    Hall(BlockPos root,Rotation rotation,boolean raised){this(root,rotation,raised,false);}
    BlockPos controller(){return raisedController?root.above():root;}
    Direction boardFace(){return rotation.rotate(Direction.SOUTH);}
    BlockPos writingSpot(){return board().relative(boardFace()).below();}
    BlockPos board(){return at(5,1,0);}
    private static final int WIDTH=14, DEPTH=16;
    // Supply the wall and the adjacent outdoor tile in world coordinates.
    // The exit selector needs no knowledge of door positions or orientation.
    void perimeter(java.util.function.BiConsumer<BlockPos,BlockPos> visit){
        for(int x=0;x<width();x++){
            visit.accept(at(x,0,0),at(x,0,-1));
            visit.accept(at(x,0,depth()-1),at(x,0,depth()));
        }
        for(int z=0;z<depth();z++){
            visit.accept(at(0,0,z),at(-1,0,z));
            visit.accept(at(width()-1,0,z),at(width(),0,z));
        }
    }
    boolean containsFloor(BlockPos p){
        var a=at(0,0,0);
        var b=at(width()-1,0,depth()-1);
        return p.getY()>=root.getY()-4&&p.getY()<root.getY()+(tower?10:5)
            &&p.getX()>=Math.min(a.getX(),b.getX())&&p.getX()<=Math.max(a.getX(),b.getX())
            &&p.getZ()>=Math.min(a.getZ(),b.getZ())&&p.getZ()<=Math.max(a.getZ(),b.getZ());
    }
    BlockPos power(){return controller().below();}
    BlockPos at(int x,int y,int z){return root.offset(new BlockPos(x-4,y,z).rotate(rotation));}
    List<BlockPos> marks(){return List.of(at(8,0,0),at(4,0,4),at(8,0,4));}
    static Hall find(Level l,BlockPos root){
        Hall found=null;
        var id=ResourceLocation.fromNamespaceAndPath("mad_core","corner_foundation");
        for(var r:Rotation.values()){
            var h=new Hall(root,r);
            if(h.marks().stream().allMatch(p->l.hasChunkAt(p)&&BuiltInRegistries.BLOCK.getKey(l.getBlockState(p).getBlock()).equals(id))){
                if(found!=null)return null;
                found=h;
            }
        }
        return found;
    }
    static int bay(int i){return 3+3*i;}
    static BlockState stair(Block b,Direction d){return b.defaultBlockState().setValue(StairBlock.FACING,d);}
    static BlockState lamp(){return LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true);}
    static BlockState beam(){return STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.X);}
    // Placement suppresses neighbor updates, so set both pane arms before rotating.
    private static BlockState pane(boolean side){
        return GLASS_PANE.defaultBlockState()
            .setValue(IronBarsBlock.NORTH,side).setValue(IronBarsBlock.SOUTH,side)
            .setValue(IronBarsBlock.EAST,!side).setValue(IronBarsBlock.WEST,!side);
    }
    static BlockState cell(int x,int y,int z){
        int edge=Math.min(x,13-x);
        boolean center=edge==6, post=z>=2&&z<=14&&(z-2)%3==0;
        if(center&&z>=5&&z<=8&&y<0)
            return y==4-z?stair(SPRUCE_STAIRS,NORTH):y>4-z?AIR.defaultBlockState():STONE_BRICKS.defaultBlockState();
        if(y< -1){
            if(y==-5)return STONE_BRICKS.defaultBlockState();
            if(edge==2||z==2||z==13){
                if(edge==2&&(z==5||z==10)&&y==-3)
                    return STAND.get().defaultBlockState().setValue(Panel.FACE,x<7?EAST:WEST)
                        .setValue(Hook.PACKED,x==2&&z==5);
                return (edge==2&&z%4==3?SPRUCE_LOG:STONE_BRICKS).defaultBlockState();
            }
            if((z==4||z==11)&&y==-4&&(edge==3||edge==4))
                return CYAN_BED.defaultBlockState().setValue(BedBlock.FACING,x<7?WEST:EAST)
                    .setValue(BedBlock.PART,edge==3?BedPart.HEAD:BedPart.FOOT);
            if(edge==3&&(z==3||z==12))return (y==-4?SPRUCE_PLANKS:y==-3?LANTERN:AIR).defaultBlockState();
            if(edge==4&&z==8&&y==-2)return lamp();
            if(z==12&&center&&y==-4)return (x==6?CRAFTING_TABLE:CARTOGRAPHY_TABLE).defaultBlockState();
            return AIR.defaultBlockState();
        }
        if(y==-1)return (edge==0||z==0||z==15?STONE_BRICKS:edge==5?DARK_OAK_PLANKS:SPRUCE_PLANKS).defaultBlockState();
        if(z==-1){
            if(y==3)return (edge==4?SPRUCE_LOG: DARK_OAK_SLAB).defaultBlockState();
            return lamp();
        }
        if(y==5+edge/2){
            if(edge%2==1)return (z==0||z==15?DARK_OAK_PLANKS:SPRUCE_PLANKS).defaultBlockState();
            return (z==0||z==15?DARK_OAK_SLAB:SPRUCE_SLAB).defaultBlockState();
        }
        if(edge==0){
            if(post||z==0||z==15)return SPRUCE_LOG.defaultBlockState();
            if(z>=3&&z<14&&y<4){
                boolean right=(z%3==1)==(x==0);
                return RACK.get().defaultBlockState().setValue(Panel.FACE,x==0?EAST:WEST).setValue(Panel.RIGHT,right);
            }
            return y==4?pane(true):(y==0?STONE_BRICKS:BRICKS).defaultBlockState();
        }
        if(z==0||z==15){
            if(z==0&&x==5&&y==1)return BOARD.get().defaultBlockState().setValue(Panel.FACE,SOUTH);
            if(z==0&&x==4&&y==0)return CONTROL.get().defaultBlockState();
            if(z==0&&center&&y<2)return SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,NORTH)
                .setValue(DoorBlock.HINGE,x==6?DoorHingeSide.LEFT:DoorHingeSide.RIGHT)
                .setValue(DoorBlock.HALF,y==0?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER);
            if(y==4||y==2&&edge>=5)return beam();
            if(edge==5&&y<4)return SPRUCE_LOG.defaultBlockState();
            if(edge>=5&&y>=5&&y<=6||edge>=2&&edge<=3&&y>=1&&y<=2)return pane(false);
            return (y==0?STONE_BRICKS:y<4?BRICKS:STRIPPED_OAK_LOG).defaultBlockState();
        }
        if(y==4&&post)return beam();
        if(y==3&&post&&edge==4)return lamp();
        if(y==0&&edge==5&&z>=5&&z<=9)return SPRUCE_FENCE.defaultBlockState()
            .setValue(FenceBlock.NORTH,z>5).setValue(FenceBlock.SOUTH,z<9);
        if(z==1&&(x==3||x==9||x==10)&&y==0)return (x==9?CRAFTING_TABLE:SPRUCE_PLANKS).defaultBlockState();
        if(z==1&&(x==3||x==10)&&y==1)return LANTERN.defaultBlockState();
        return AIR.defaultBlockState();
    }
    Map<BlockPos,BlockState> plan(){
        if(tower)return Tower.plan(this);
        var out=new LinkedHashMap<BlockPos,BlockState>();
        for(int y=-5;y<=8;y++)for(int z=0;z<depth();z++)for(int x=0;x<width();x++){
            if(y< -1&&(x<2||x>11||z<2||z>13)||y>5+Math.min(x,13-x)/2)continue;
            out.put(at(x,y,z),cell(x,y,z).rotate(rotation));
        }
        for(int x=4;x<=9;x++){
            out.put(at(x,3,-1),cell(x,3,-1).rotate(rotation));
            if(x==4||x==9)out.put(at(x,2,-1),lamp());
        }
        // Close only the far edge. Existing halls retain ownership of any player rails.
        if(rearRail){
            for(int x=5;x<=8;x++){
                var rail=SPRUCE_FENCE.defaultBlockState().setValue(FenceBlock.NORTH,x==5||x==8)
                    .setValue(FenceBlock.EAST,x<8).setValue(FenceBlock.WEST,x>5);
                out.put(at(x,0,9),rail.rotate(rotation));
            }
        }
        if(raisedController){
            out.put(root,AIR.defaultBlockState());
            out.put(controller(),CONTROL.get().defaultBlockState());
        }
        return out;
    }
    // The original kit may be outside the footprint or directly under the new controller.
    Map<BlockPos,BlockState> placement(Hall initial){
        var out=plan();
        out.putIfAbsent(initial.root(),AIR.defaultBlockState());
        for(var marker:initial.marks())out.putIfAbsent(marker,AIR.defaultBlockState());
        return out;
    }
    // Older halls retain their original blocks until the player dismantles them.
    Map<BlockPos,BlockState> legacyPlacement(Hall initial){
        var out=placement(initial);
        out.replaceAll((p,s)->s.is(GLASS_PANE)?GLASS.defaultBlockState():s);
        for(int x=6;x<=7;x++)for(int z=5;z<=8;z++){
            out.put(at(x,4-z,z),AIR.defaultBlockState());
            out.put(at(x,3-z,z),stair(SPRUCE_STAIRS,NORTH).rotate(rotation));
        }
        return out;
    }
    record Aisle(BlockPos feet,BlockPos rack){}
    Aisle aisle(int spot){
        if(tower){
            int rack=spot/6;
            int z=rackZ(rack)+(spot/3)%2;
            return new Aisle(at(rack<4?2:8,deck(rack),z),at(rack<4?0:10,deck(rack)+1,z));
        }
        int z=bay(spot/6%4)+spot/3%2;
        return new Aisle(at(Shift.laneX(spot),0,z),at(spot<Shift.SPOTS/2?0:13,1,z));
    }
    int scan(Level level,int[] rows){return scan(level,rows,null);}
    int scan(Level level,int[] rows,int[] used){
        int n=0;
        for(int rack=0;rack<8;rack++)for(int y=0;y<4;y++){
            var a=chest(rack,y);var b=at(rackX(rack),deck(rack)+y,rackZ(rack)+1);
            if(!level.hasChunkAt(a)||!level.hasChunkAt(b))return -1;
            Direction inward=inward(rack);
            if(pair(level,a,b,inward)&&pair(level,b,a,inward)){
                rows[rack]|=1<<y;n++;
                if(used!=null)for(var pos:java.util.List.of(a,b)){
                    if(!(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest))return -1;
                    if(chest.getLootTable()!=null)return -1;
                    for(int slot=0;slot<chest.getContainerSize();slot++)
                        if(!chest.getItem(slot).isEmpty())used[rack*4+y]++;
                }
            }
        }
        return n;
    }
    static boolean pair(Level l,BlockPos a,BlockPos b,Direction inward){
        var s=l.getBlockState(a);
        return joined(s,a,b,inward)&&l.getBlockState(a.relative(inward.getOpposite())).is(RACK.get());
    }
    static boolean joined(BlockState s,BlockPos a,BlockPos b,Direction inward){
        return s.is(CHEST)&&s.getValue(ChestBlock.FACING)==inward&&s.getValue(ChestBlock.TYPE)!=ChestType.SINGLE
            &&a.relative(ChestBlock.getConnectedDirection(s)).equals(b);
    }
}
