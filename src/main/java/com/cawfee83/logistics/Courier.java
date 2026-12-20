package com.cawfee83.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

// The controller owns the persistent station and pack. The mobile body is transient.
public final class Courier extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> PACK=SynchedEntityData.defineId(Courier.class,EntityDataSerializers.BOOLEAN);
    private Warehouse.Record home;
    private int station,waypoint;
    private long nextWalk;
    private BlockPos target;

    public Courier(EntityType<? extends Courier> type,Level world){
        super(type,world);
        setPersistenceRequired();
        setInvulnerable(true);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);
        builder.define(PACK,false);
    }
    void assign(Warehouse.Record controller,int index){
        home=controller;
        station=index;
        setCustomName(Component.literal(Shift.NAMES[index]+" • Courier"));
        setCustomNameVisible(false);
        wear(home.crew.away(index));
    }
    void wear(boolean value){entityData.set(PACK,value);}
    boolean wearing(){return entityData.get(PACK);}
    @Override public boolean isPushable(){return false;}
    @Override public boolean canUsePortal(boolean allowPassengers){return false;}
    @Override public void tick(){
        if(level() instanceof ServerLevel && (home==null||home.isRemoved()||!home.built||home.crew.workers[station]!=this)){
            retire();
            return;
        }
        super.tick();
    }
    void retire(){
        if(isSleeping())stopSleeping();
        discard();
    }
    boolean walk(BlockPos pos,double speed){
        var center=Vec3.atBottomCenterOf(pos);
        double dx=center.x-getX(),dy=center.y-getY(),dz=center.z-getZ();
        if(Shift.arrived(dx,dy,dz)){
            getNavigation().stop();
            target=null;
            return true;
        }
        long now=level().getGameTime();
        if(!pos.equals(target)||now>=nextWalk){
            // The default overload accepts a neighboring path node. Aim at the
            // actual approach tile so the last node agrees with the reach check.
            getNavigation().moveTo(center.x,center.y,center.z,0,speed);
            target=pos;
            nextWalk=now+40;
        }
        if(getNavigation().isDone()&&Shift.finalStep(dx,dy,dz)&&getNavigation().isStableDestination(pos)){
            getMoveControl().setWantedPosition(center.x,center.y,center.z,speed);
        }
        return false;
    }
    void rounds(Hall hall){
        // Visit the aisles without touching inventories before delivery jobs exist.
        int row=(waypoint+station)%4;
        int x=row<2?3:10;
        int z=row==0||row==3?4:12;
        if(walk(hall.at(x,0,z),1.0)){
            waypoint++;
            nextWalk=0;
        }
    }
}
