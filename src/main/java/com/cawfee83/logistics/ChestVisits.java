package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Both halves share one visual visit. Never modify the vanilla player opener count. */
final class ChestVisits {
    record Pair(BlockPos a,BlockPos b){}
    private final Map<Pair,Long> open=new HashMap<>();

    void touch(ServerLevel level,Pair pair){
        boolean first=open.put(pair,level.getGameTime()+15)==null;
        if(first)signal(level,pair,true,true);
    }
    void tick(ServerLevel level,boolean ending){
        var it=open.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();
            boolean keep=!ending&&level.getGameTime()<entry.getValue();
            signal(level,entry.getKey(),keep,!keep);
            if(!keep)it.remove();
        }
    }
    private static void signal(ServerLevel level,Pair pair,boolean opening,boolean sound){
        boolean player=false,exists=false;
        for(var pos:List.of(pair.a(),pair.b())){
            if(!level.hasChunkAt(pos)||!level.getBlockState(pos).is(Blocks.CHEST))continue;
            exists=true;
            int viewers=ChestBlockEntity.getOpenCount(level,pos);
            if(viewers>0){player=true;continue;}
            level.blockEvent(pos,Blocks.CHEST,1,opening?1:0);
        }
        if(sound&&exists&&!player){
            level.playSound(null,pair.a(),opening?SoundEvents.CHEST_OPEN:SoundEvents.CHEST_CLOSE,
                SoundSource.BLOCKS,.5f,.9f+level.random.nextFloat()*.1f);
        }
    }
}
