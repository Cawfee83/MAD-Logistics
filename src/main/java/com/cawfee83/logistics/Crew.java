package com.cawfee83.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;
import static com.cawfee83.logistics.Logistics.*;

final class Crew {
    final Courier[] workers=new Courier[4];
    final int[] status=new int[4];
    final SupplyBook orders=new SupplyBook();
    final ChestVisits visits=new ChestVisits();
    final Cargo[] cargo={new Cargo(),new Cargo(),new Cargo(),new Cargo()};
    final long[] noSpace=new long[4];
    boolean loaded(){for(var bag:cargo)if(!bag.pack.isEmpty())return true;return false;}
    private int carried,recalled,sleepers;
    static BlockPos hook(Hall h,int i){return h.tower()?h.at(i<2?0:10,-3,i%2==0?3:6):h.at(i<2?2:11,-3,i%2==0?5:10);}
    static BlockPos approach(Hall h,int i){return h.tower()?h.at(i<2?1:9,-4,i%2==0?3:6):h.at(i<2?3:10,-4,i%2==0?5:10);}
    static BlockPos bed(Hall h,int i){return h.tower()?h.at(i<2?1:9,-4,i%2==0?2:7):h.at(i<2?3:10,-4,i%2==0?4:11);}
    static net.minecraft.core.Direction bedOut(Hall h,int i){
        return h.rotation().rotate(i<2?net.minecraft.core.Direction.EAST:net.minecraft.core.Direction.WEST);
    }
    static int station(Hall h,BlockPos pos){
        for(int i=0;i<4;i++)if(hook(h,i).equals(pos))return i;
        return -1;
    }
    boolean away(int i){return (carried&Shift.bit(i))!=0;}
    void save(CompoundTag tag,net.minecraft.core.HolderLookup.Provider provider){
        orders.save(tag);
        for(int i=0;i<4;i++)cargo[i].save(tag,i,provider);
        tag.putInt("SleepingCrew",sleepers);
        tag.putInt("WornPacks",carried);
        tag.putInt("Recalled",recalled);
    }
    void load(CompoundTag tag,net.minecraft.core.HolderLookup.Provider provider){
        orders.load(tag);
        for(int i=0;i<4;i++)cargo[i].load(tag,i,provider);
        orders.restoreSlots(cargo);
        sleepers=tag.getInt("SleepingCrew")&15;
        carried=tag.getInt("WornPacks")&15;
        recalled=tag.getInt("Recalled")&15;
    }
    void recall(Warehouse.Record home,int i){
        recalled|=Shift.bit(i);
        home.setChanged();
    }
    void resume(Warehouse.Record home,int i){
        recalled&=~Shift.bit(i);
        home.setChanged();
    }
    void reset(Warehouse.Record home,int i){
        recalled&=~Shift.bit(i);
        orders.retire(i);
        retire(i);
        home.setChanged();
    }
    private void retire(int i){
        if(workers[i]!=null&&!workers[i].isRemoved())workers[i].retire();
        workers[i]=null;
        status[i]=0;
    }
    void clear(){for(int i=0;i<4;i++)retire(i);}
    boolean prepareRemoval(Warehouse.Record home){
        if(carried!=0){
            recalled|=carried;
            home.setChanged();
            return false;
        }
        for(var c:workers)if(c!=null&&c.isSleeping())c.stopSleeping();
        return true;
    }
    void tick(Warehouse.Record home,ServerLevel level){
        var hall=home.hall();
        var directory=MailDirectory.get(level);
        var sites=directory.workplaces(home.getBlockPos());
        var centers=directory.patrolCenters(level,home.getBlockPos());
        int[] searches={2};
        orders.prune(home,level);
        boolean powered=level.getBlockState(home.getBlockPos().below()).is(Blocks.REDSTONE_BLOCK);
        for(int i=0;i<4;i++){
            var pos=hook(hall,i);
            var feet=approach(hall,i);
            var pillow=bed(hall,i);
            if(!level.hasChunkAt(pos)||!level.hasChunkAt(feet)||!level.hasChunkAt(pillow)){
                status[i]=8;
                continue;
            }
            // Bodies are recreated after loading. Only clear a bed claimed by this
            // station, and never wake a player or another resident using it.
            if((sleepers&Shift.bit(i))!=0&&(workers[i]==null||!workers[i].isAlive()||!workers[i].isSleeping())){
                var state=level.getBlockState(pillow);
                if(state.is(Blocks.CYAN_BED)&&state.getValue(BedBlock.OCCUPIED)
                    &&level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                        new net.minecraft.world.phys.AABB(pillow).inflate(2),
                        entity->entity.isSleeping()&&entity.getSleepingPos().filter(pillow::equals).isPresent()).isEmpty())
                    level.setBlockAndUpdate(pillow,state.setValue(BedBlock.OCCUPIED,false));
                sleepers&=~Shift.bit(i);
                home.setChanged();
            }
            var hookState=level.getBlockState(pos);
            // Missing hooks must not permanently strand a checked-out backpack.
            if(hookState.isAir()&&away(i)&&cargo[i].pack.isEmpty()){
                if(i!=0)Block.popResource(level,pos,new net.minecraft.world.item.ItemStack(PACK.get()));
                carried&=~Shift.bit(i);
                reset(home,i);
                continue;
            }
            if(!hookState.is(STAND.get())&&cargo[i].pack.isEmpty()){status[i]=Shift.NO_HOOK;continue;}
            boolean hanging=hookState.is(STAND.get())&&hookState.getValue(Hook.PACKED);
            int action=Shift.next(level.getDayTime(),powered,(recalled&Shift.bit(i))!=0,hanging,away(i));
            // Finish a loaded route at dusk. Power-off and explicit recalls win.
            if(action==4&&powered&&(recalled&Shift.bit(i))==0&&orders.finishingLoad(i))action=3;
            if(action==0){retire(i);continue;}
            if(hanging&&away(i)){status[i]=Shift.PACK_CONFLICT;continue;}
            Courier c=workers[i];
            if(c==null||!c.isAlive()){
                c=COURIER.get().create(level);
                if(c==null){status[i]=Shift.CREATE_FAILED;continue;}
                c.assign(home,i);
                c.setPos(Vec3.atBottomCenterOf(feet));
                if(!level.noCollision(c)||!level.addFreshEntity(c)){status[i]=Shift.SPAWN_BLOCKED;continue;}
                workers[i]=c;
            }
            if(action!=3)c.endIdle();
            if(action!=5)c.stand();
            if(c.isSleeping()&&action!=9)c.stopSleeping();
            // Vanilla may stand the courier on the mattress. Use the station's
            // adjacent floor as a stand-up spot before allowing pack pickup.
            if(!c.isSleeping()&&!c.leaveBed(pillow,feet)){
                status[i]=Shift.BED_EXIT;
                continue;
            }
            status[i]=action==1&&!powered?Shift.NO_POWER:action;
            int supply=orders.tick(home,level,i,c,action,sites,directory.reports,searches);
            if(supply!=0){
                for(var post:sites)c.patrol.report(c,post,directory.reports);
                status[i]=supply;continue;
            }
            if(!cargo[i].pack.isEmpty()){
                for(var post:sites)c.patrol.report(c,post,directory.reports);
                if(c.patrol.recall(c,hall,i,directory.reports,searches))status[i]=18;
                else status[i]=cargo[i].deliver(home,level,c);
                continue;
            }
            if(action==4&&c.patrol.endShift(c,hall,i,directory.reports,searches))continue;
            if(action==2||action==4){
                if(!c.walk(feet,action==2?1.0:com.cawfee83.mad_core.worker.TownWalk.PACE))continue;
                boolean puttingOn=action==2;
                if(!level.setBlockAndUpdate(pos,hookState.setValue(Hook.PACKED,!puttingOn)))continue;
                carried=puttingOn?carried|Shift.bit(i):carried&~Shift.bit(i);
                c.wear(puttingOn);
                home.setChanged();
            }else if(action==3){
                status[i]=c.patrol.work(home,c,hall,i,sites,centers,workers,directory.reports,searches);
                if(level.getGameTime()<noSpace[i]&&cargo[i].pack.isEmpty()&&status[i]!=12&&status[i]!=13)status[i]=17;
            }
            else if(action==9){
                if(c.isSleeping()){status[i]=6;continue;}
                if(!c.walk(feet,com.cawfee83.mad_core.worker.TownWalk.PACE))continue;
                var state=level.getBlockState(pillow);
                if(state.is(Blocks.CYAN_BED)&&state.getValue(BedBlock.PART)==BedPart.HEAD&&!state.getValue(BedBlock.OCCUPIED)){
                    c.startSleeping(pillow);
                    sleepers|=Shift.bit(i);
                    home.setChanged();
                    status[i]=6;
                }else status[i]=Shift.BED_UNAVAILABLE;
            }else if(action==5)c.relax(pillow,bedOut(hall,i));
            else c.walk(feet,com.cawfee83.mad_core.worker.TownWalk.PACE);
        }
    }
}
