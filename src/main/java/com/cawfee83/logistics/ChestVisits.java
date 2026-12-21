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
    private record Visit(long until,Courier courier){}
    private final Map<Pair,Visit> open=new HashMap<>();

    private static boolean nearby(ServerLevel level,Pair pair,Courier c){
        if(c==null||!c.isAlive()||!c.onRoster()||c.level()!=level)return false;
        double dx=c.getX()-pair.a().getX()-.5,dz=c.getZ()-pair.a().getZ()-.5;
        double dy=pair.a().getY()-c.getY();
        return dx*dx+dz*dz<=4&&dy>=-.6&&dy<=3.6;
    }
    void touch(ServerLevel level,Pair pair,Courier c){
        if(!nearby(level,pair,c))return;
        boolean first=open.put(pair,new Visit(level.getGameTime()+15,c))==null;
        if(first)signal(level,pair,true,true);
    }
    void tick(ServerLevel level,boolean ending){
        var it=open.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();
            boolean keep=!ending&&level.getGameTime()<entry.getValue().until();
            signal(level,entry.getKey(),keep,!keep&&!ending&&nearby(level,entry.getKey(),entry.getValue().courier()));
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
