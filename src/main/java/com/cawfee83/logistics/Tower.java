package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.Blocks.*;
import static com.cawfee83.logistics.Logistics.*;

/** Two rack decks over a crew cellar. Both flights rise toward the rear. */
final class Tower {
    static Map<BlockPos,BlockState> plan(Hall h){
        var map=new LinkedHashMap<BlockPos,BlockState>();
        for(int y=-5;y<=14;y++)for(int z=0;z<10;z++)for(int x=0;x<11;x++){
            int edge=Math.min(x,10-x);
            if(y>9+edge)continue;
            map.put(h.at(x,y,z),cell(x,y,z,edge).rotate(h.rotation()));
        }
        return map;
    }
    private static BlockState cell(int x,int y,int z,int edge){
        boolean end=z==0||z==9, side=edge==0;
        boolean stair=x==4||x==5;
        if(y==-5)return STONE_BRICKS.defaultBlockState();
        if(stair&&z>=4&&z<=7&&y<0){
            if(y==z-8)return Hall.stair(SPRUCE_STAIRS,SOUTH);
            return y<z-8?STONE_BRICKS.defaultBlockState():AIR.defaultBlockState();
        }
        if(y==-1)return (side||end?STONE_BRICKS:SPRUCE_PLANKS).defaultBlockState();
        if(y<0){
            if(side&&y==-3&&(z==3||z==6))
                return STAND.get().defaultBlockState().setValue(Panel.FACE,x==0?EAST:WEST)
                    .setValue(Hook.PACKED,x==0&&z==3);
            if(side||end)return (z==4||z==5?STRIPPED_SPRUCE_LOG:STONE_BRICKS).defaultBlockState();
            if((z==2||z==7)&&y==-4&&(edge==1||edge==2))
                return CYAN_BED.defaultBlockState().setValue(BedBlock.FACING,x<5?WEST:EAST)
                    .setValue(BedBlock.PART,edge==1?BedPart.HEAD:BedPart.FOOT);
            if(y==-2&&edge==2&&(z==3||z==6))return Hall.lamp();
            if(y==-4&&z==1&&x==5)return CRAFTING_TABLE.defaultBlockState();
            return AIR.defaultBlockState();
        }
        if(y==9+edge)return edge==5?DARK_OAK_SLAB.defaultBlockState()
            :Hall.stair(DARK_OAK_STAIRS,x<5?EAST:WEST);
        if(y>=9){
            if(end){
                if(y==9||x==5)return y==9?Hall.beam():SPRUCE_LOG.defaultBlockState();
                if(edge==4&&y<=11)return amber();
                return STRIPPED_OAK_LOG.defaultBlockState();
            }
            if(y==9&&edge==1)return DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.TOP);
            if(y==10&&(z==2||z==7)&&edge==2)return Hall.lamp();
            return AIR.defaultBlockState();
        }
        if(z==0){
            if(x==4&&y==0)return AIR.defaultBlockState();
            if(x==4&&y==1)return CONTROL.get().defaultBlockState();
            if(x==5&&y==1)return BOARD.get().defaultBlockState().setValue(Panel.FACE,SOUTH);
            if((x==6||x==7)&&y<2)return SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,NORTH)
                .setValue(DoorBlock.HINGE,x==6?DoorHingeSide.LEFT:DoorHingeSide.RIGHT)
                .setValue(DoorBlock.HALF,y==0?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER);
            if(y==2&&x>=5&&x<=8)return Hall.beam();
        }
        if(side){
            if(z==2||z==3||z==5||z==6){
                if(y==4)return DARK_OAK_PLANKS.defaultBlockState();
                return RACK.get().defaultBlockState().setValue(Panel.FACE,x==0?EAST:WEST)
                    .setValue(Panel.RIGHT,(z==3||z==6)==(x==0));
            }
            if(z==8&&(y==1||y==2||y==6||y==7))return amber();
            return SPRUCE_LOG.defaultBlockState();
        }
        if(end){
            if(y==4||y==8)return Hall.beam();
            if(x==1||x==5||x==8)return STRIPPED_SPRUCE_LOG.defaultBlockState();
            if((y==6||y==7||y==1||y==2)&&(x==2||x==3||x==6||x==7))return GLASS.defaultBlockState();
            return (y==0?STONE_BRICKS:y<4?BRICKS:STRIPPED_OAK_LOG).defaultBlockState();
        }
        if(stair&&z>=3&&z<=7&&y==z-3)return Hall.stair(SPRUCE_STAIRS,SOUTH);
        if(y==4){
            if(stair&&z>=4&&z<=6)return AIR.defaultBlockState();
            if(edge==1)return SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.TOP);
            return (edge==3?DARK_OAK_PLANKS:SPRUCE_PLANKS).defaultBlockState();
        }
        // Guard the drop beside the ascending flight, leaving both landings clear.
        if((x==3||x==6)&&y==0&&z>=4&&z<=7)return SPRUCE_FENCE.defaultBlockState()
            .setValue(FenceBlock.NORTH,z>4).setValue(FenceBlock.SOUTH,z<7);
        if((x==3||x==6)&&y==5&&z>=3&&z<=7)return SPRUCE_FENCE.defaultBlockState()
            .setValue(FenceBlock.NORTH,z>3).setValue(FenceBlock.SOUTH,z<7);
        if(stair&&y==5&&z==3)return SPRUCE_FENCE.defaultBlockState()
            .setValue(FenceBlock.WEST,true).setValue(FenceBlock.EAST,true);
        if(y==3&&edge==2&&(z==1||z==7))return Hall.lamp();
        return AIR.defaultBlockState();
    }
    private static BlockState amber(){return YELLOW_STAINED_GLASS.defaultBlockState();}
}
