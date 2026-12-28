package com.cawfee83.logistics;

import com.cawfee83.mad_core.audio.WorkerAudio;
import com.cawfee83.mad_core.worker.WorkerStyle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import java.util.Optional;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;

// The controller owns the persistent station and pack. The mobile body is transient.
public final class Courier extends PathfinderMob {
    private static final EntityDataAccessor<Integer> LOOK=SynchedEntityData.defineId(Courier.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PACK=SynchedEntityData.defineId(Courier.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<BlockPos>> SEAT=SynchedEntityData.defineId(Courier.class,EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Direction> OUT=SynchedEntityData.defineId(Courier.class,EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Boolean> BREAD=SynchedEntityData.defineId(Courier.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> WRITING=SynchedEntityData.defineId(Courier.class,EntityDataSerializers.BOOLEAN);
    boolean writing(){return entityData.get(WRITING);}
    void writing(boolean value){entityData.set(WRITING,value);}
    final Patrol patrol=new Patrol();
    private Warehouse.Record home;
    private int station;
    private BlockPos idleGoal,lookAtRack;
    private long idleUntil,walkDeadline;
    private long nextWalk;
    private BlockPos target;

    public Courier(EntityType<? extends Courier> type,Level world){
        super(type,world);
        moveControl=new net.minecraft.world.entity.ai.control.MoveControl(this){
            @Override public void tick(){
                // Like the miner, walk uphill using collision step-up instead of
                // jumping at a path node above the next half tread.
                if(operation==Operation.MOVE_TO&&wantedY>=mob.getY()&&mob.onGround()){
                    double dx=wantedX-mob.getX(),dz=wantedZ-mob.getZ();
                    double length=Math.hypot(dx,dz);
                    if(length>.01&&uphillStair(dx/length,dz/length)){
                        operation=Operation.WAIT;
                        float yaw=(float)(net.minecraft.util.Mth.atan2(dz,dx)*180/Math.PI)-90;
                        mob.setYRot(rotlerp(mob.getYRot(),yaw,90));
                        mob.setSpeed((float)(speedModifier*mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)));
                        mob.setJumping(false);
                        return;
                    }
                }
                super.tick();
            }
        };

        if(getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation ground){
            ground.setCanOpenDoors(true);
            goalSelector.addGoal(1,new net.minecraft.world.entity.ai.goal.OpenDoorGoal(this,true));
        }
        setPersistenceRequired();
        setInvulnerable(true);
    }
    private boolean uphillStair(double dx,double dz){
        for(int i=0;i<=3;i++){
            double ahead=i*.4;
            var p=BlockPos.containing(getX()+ahead*dx,getY()+.01,getZ()+ahead*dz);
            var s=level().getBlockState(p);
            if(s.getBlock() instanceof net.minecraft.world.level.block.StairBlock){
                if(s.getValue(net.minecraft.world.level.block.StairBlock.HALF)!=net.minecraft.world.level.block.state.properties.Half.BOTTOM)return false;
                var facing=s.getValue(net.minecraft.world.level.block.StairBlock.FACING);
                return dx*facing.getStepX()+dz*facing.getStepZ()>.5;
            }
            if(!s.getCollisionShape(level(),p).isEmpty())return false;
        }
        return false;
    }
    private Vec3 lastFooting, stepOff;
    private int perched, stepTicks;

    private static boolean barrier(BlockState s){
        return s.getBlock() instanceof net.minecraft.world.level.block.FenceBlock
            ||s.getBlock() instanceof net.minecraft.world.level.block.WallBlock
            ||s.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock;
    }

    private BlockPos fenceSupport(ServerLevel l){
        var feet=getBoundingBox();
        for(var p:BlockPos.betweenClosed(BlockPos.containing(feet.minX,getY()-1.5,feet.minZ),
                                          BlockPos.containing(feet.maxX,getY()-1.5,feet.maxZ))){
            var state=l.getBlockState(p);
            if(!barrier(state))continue;
            for(var box:state.getCollisionShape(l,p).toAabbs()){
                if(Math.abs(box.maxY-1.5)<.001&&box.move(p).intersects(feet.move(0,-.01,0)))return p.immutable();
            }
        }
        return null;
    }

    private Vec3 findStepOff(ServerLevel l,BlockPos post){
        Vec3 best=null;
        double score=Double.MAX_VALUE;
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var p=post.offset(x,0,z);
            if(!l.hasChunkAt(p)||!l.getBlockState(p.below()).isFaceSturdy(l,p.below(),Direction.UP)
                ||!l.getFluidState(p.below()).isEmpty()||!l.getFluidState(p).isEmpty()
                ||!l.getFluidState(p.above()).isEmpty()||!l.getBlockState(p).isAir()
                ||!l.getBlockState(p.above()).isAir()||farmObstacle(l.getBlockState(p.below()))
                ||rackBay(p,l::getBlockState))continue;
            var base=l.getBlockState(p.below());
            if(base.is(Blocks.MAGMA_BLOCK)||base.is(Blocks.CAMPFIRE)||base.is(Blocks.SOUL_CAMPFIRE)
                ||base.is(Blocks.CACTUS)||base.is(Blocks.POWDER_SNOW))continue;
            Vec3 end=Vec3.atBottomCenterOf(p);
            double dx=end.x-getX(),dz=end.z-getZ();
            if(dx*dx+dz*dz>2.01)continue;
            var box=getBoundingBox();
            if(!l.noCollision(this,box.expandTowards(dx,0,dz))
                ||!l.noCollision(this,box.move(dx,0,dz).expandTowards(0,-1.5,0)))continue;
            double cost=dx*dx+dz*dz;
            if(lastFooting!=null&&lastFooting.distanceToSqr(position())<16)
                cost+=end.distanceToSqr(lastFooting);
            if(cost<score){score=cost;best=end;}
        }
        return best;
    }

    private void checkPerch(ServerLevel l){
        if(isSleeping()||seat()!=null||isPassenger()||!onGround()){
            perched=0;
            return;
        }
        if(Math.abs(getY()-Math.floor(getY())-.5)>.001){
            if((tickCount&3)==0)lastFooting=position();
            perched=0;
            return;
        }
        if(++perched%20!=0||stepOff!=null)return;
        var post=fenceSupport(l);
        if(post==null)return;
        stepOff=findStepOff(l,post);
        if(stepOff!=null){
            stepTicks=18;
            getNavigation().stop();
        }
    }

    private static Vec3 stepVelocity(Vec3 offset,double vertical){
        double scale=Math.min(1,.12/Math.max(.001,Math.hypot(offset.x,offset.z)));
        return new Vec3(offset.x*scale,Math.min(0,vertical),offset.z*scale);
    }

    private boolean unsafeDrop(Level level,double dx,double dz,int maxDrop){
        double x=getX()+dx,z=getZ()+dz,y=getY();
        var probe=new net.minecraft.world.phys.AABB(x-.08,y-maxDrop-.125,z-.08,x+.08,y+.01,z+.08);
        return level.noCollision(this,probe);
    }

    @Override public int getMaxFallDistance(){return 1;}

    // The rack model projects one block from its panel into a replaceable chest bay.
    private static boolean rackBay(BlockPos pos,java.util.function.Function<BlockPos,BlockState> read){
        for(var side:Direction.Plane.HORIZONTAL){
            var panel=read.apply(pos.relative(side));
            if(panel.is(Logistics.RACK.get())&&panel.getValue(Logistics.Panel.FACE)==side.getOpposite())return true;
        }
        return false;
    }
    static boolean stackedSupply(BlockState floor){
        return floor.is(Blocks.HAY_BLOCK)||floor.is(Blocks.BARREL);
    }
    private boolean entersObstacle(double dx,double dz){
        var end=BlockPos.containing(getX()+dx,getY(),getZ()+dz);
        if(end.equals(blockPosition()))return false;
        return feeder(level().getBlockState(end))||feeder(level().getBlockState(end.below()))
            ||booth(level().getBlockState(end))&&!booth(level().getBlockState(blockPosition()))
            ||rackBay(end,level()::getBlockState)&&!rackBay(blockPosition(),level()::getBlockState);
    }

    // Path smoothing can cut across an unsupported corner even on a safe path.
    @Override public void move(MoverType type,Vec3 delta){
        if(type==MoverType.SELF&&stepOff!=null){
            var offset=stepOff.subtract(position());
            if(--stepTicks<=0||isSleeping()||isPassenger()||seat()!=null
                ||offset.lengthSqr()>5||offset.y>0.01||offset.lengthSqr()<.0025
                ||!level().getBlockState(BlockPos.containing(stepOff).below()).isFaceSturdy(
                    level(),BlockPos.containing(stepOff).below(),Direction.UP)
                ||!level().getFluidState(BlockPos.containing(stepOff)).isEmpty()){
                stepOff=null;
            }else{
                delta=stepVelocity(offset,delta.y);
                setDeltaMovement(0,delta.y,0);
            }
        }
        if(stepOff==null&&type==MoverType.SELF&&!level().isClientSide&&onGround()&&delta.y<=0
            &&delta.horizontalDistanceSqr()>0.00001&&unsafeDrop(level(),delta.x,delta.z,getMaxFallDistance())){
            double x=delta.x,z=delta.z;
            if(x!=0&&!unsafeDrop(level(),x,0,getMaxFallDistance()))z=0;
            else if(z!=0&&!unsafeDrop(level(),0,z,getMaxFallDistance()))x=0;
            else x=z=0;
            delta=new Vec3(x,delta.y,z);
            var v=getDeltaMovement();
            setDeltaMovement(x==0?0:v.x,v.y,z==0?0:v.z);
        }
        // Also guard direct steering and corner cuts. Let a courier already inside exit.
        if(type==MoverType.SELF&&!level().isClientSide&&entersObstacle(delta.x,delta.z)){
            if(!entersObstacle(delta.x,0))delta=new Vec3(delta.x,delta.y,0);
            else if(!entersObstacle(0,delta.z))delta=new Vec3(0,delta.y,delta.z);
            else delta=new Vec3(0,delta.y,0);
        }
        super.move(type,delta);
    }
    // Optional Farming integration. No class from Farming is linked here.
    private static final net.minecraft.resources.ResourceLocation BOOTH_ID=
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mad_farming","drip_your_ewe");
    private static boolean booth(BlockState state){
        return !state.isAir()&&BOOTH_ID.equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }
    private static boolean farmObstacle(BlockState state){return feeder(state)||booth(state);}
    private static boolean feeder(BlockState state){
        if(state.isAir())return false;
        var id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id!=null&&id.getNamespace().equals("mad_farming")
            &&(id.getPath().equals("poultry_feeder")||id.getPath().equals("feeding_trough"));
    }
    static boolean nearBooth(ServerLevel l,BlockPos p,int radius){
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            var q=p.offset(dx,0,dz);
            if(l.hasChunkAt(q)&&(booth(l.getBlockState(q))||booth(l.getBlockState(q.below()))))return true;
        }
        return false;
    }
    // Navigation can advance to the next node before the courier's shoulders
    // clear a corner. Finish the turn on the last open tile first.
    private void guideFarmCorner(ServerLevel l,double speed){
        if(!onGround()||isSleeping())return;
        var path=getNavigation().getPath();
        if(path==null||path.isDone())return;
        int i=path.getNextNodeIndex();
        if(i<1)return;
        BlockPos turn=path.getNodePos(i-1),next=path.getNodePos(i);
        if(!blockPosition().equals(turn)||turn.getY()!=next.getY())return;
        Vec3 center=Vec3.atBottomCenterOf(turn);
        double dx=center.x-getX(),dz=center.z-getZ();
        int sx=next.getX()-turn.getX(),sz=next.getZ()-turn.getZ();
        if(Math.abs(sx)+Math.abs(sz)!=1||Math.abs(dx*sz-dz*sx)<.12)return;
        // Only correct a turn when the inside corner belongs to the machine.
        var corner=next.offset(sz==0?0:dx>0?-1:1,0,sx==0?0:dz>0?-1:1);
        if(!l.hasChunkAt(corner)||!farmObstacle(l.getBlockState(corner)))return;
        if(l.getBlockCollisions(this,getBoundingBox().expandTowards(dx,0,dz)).iterator().hasNext())return;
        getMoveControl().setWantedPosition(center.x,center.y,center.z,Math.min(speed,.8));
    }
    // Snow can be at the path node or directly beneath it, depending on depth.
    private static int snowDepth(Level world,BlockPos node){
        if(!world.hasChunkAt(node))return 0;
        var state=world.getBlockState(node);
        if(!state.is(Blocks.SNOW))state=world.getBlockState(node.below());
        return state.is(Blocks.SNOW)?state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS):0;
    }
    private static double snowFloor(Level world,BlockPos node,int layers){
        return node.getY()+(world.getBlockState(node).is(Blocks.SNOW)?0:-1)+(layers-1)/8.0;
    }
    private void guideSnowRise(ServerLevel world,double speed){
        if(!onGround()||isSleeping()||isPassenger())return;
        var path=getNavigation().getPath();
        if(path==null||path.isDone())return;
        var next=path.getNextNodePos();
        var here=blockPosition();
        int dx=next.getX()-here.getX(),dz=next.getZ()-here.getZ();
        if(Math.abs(dx)+Math.abs(dz)!=1||next.getY()<getY()+.45||!world.hasChunkAt(next))return;
        int layers=snowDepth(world,next);
        if(layers==0&&snowDepth(world,here)==0)return;
        double landing=layers==0?next.getY():snowFloor(world,next,layers);
        if(landing-getY()<.55)return;
        // Align on the lower tile before the jump so shoulders miss the inside corner.
        double x=here.getX()+.5,z=here.getZ()+.5;
        double offset=dx==0?x-getX():z-getZ();
        if(Math.abs(offset)>.12){
            getMoveControl().setWantedPosition(x,getY(),z,Math.min(.75,speed));
        }else{
            getMoveControl().setWantedPosition(x+dx,landing,z+dz,speed);
        }
    }
    private BlockPos avoidNode;
    private long avoidUntil;
    // Change the next search only after actual failure. Never exclude the
    // current tile or the interaction tile, even in a one-wide aisle.
    void avoidStalledStep(BlockPos destination,long now){
        var path=getNavigation().getPath();
        if(path==null||path.isDone())return;
        for(int k=path.getNextNodeIndex();k<path.getNodeCount();k++){
            var node=path.getNodePos(k);
            if(node.equals(blockPosition()))continue;
            if(!node.equals(destination)&&node.distSqr(blockPosition())<=5){
                avoidNode=node;avoidUntil=now+60;
            }
            break;
        }
    }
    @Override protected PathNavigation createNavigation(Level world){
        return new GroundPathNavigation(this,world){
            @Override protected net.minecraft.world.level.pathfinder.PathFinder createPathFinder(int maxNodes){
                nodeEvaluator=new WalkNodeEvaluator(){
                    // Filter edges, not nodes. A stranded courier can descend the same stack.
                    @Override public int getNeighbors(net.minecraft.world.level.pathfinder.Node[] out,
                                                      net.minecraft.world.level.pathfinder.Node from){
                        int count=super.getNeighbors(out,from), kept=0;
                        for(int i=0;i<count;i++){
                            var next=out[i];
                            if(next.y>from.y){
                                var floor=new BlockPos(next.x,next.y-1,next.z);
                                if(!world.hasChunkAt(floor))continue;
                                var a=new BlockPos(from.x,from.y,from.z);
                                var b=floor.above();
                                int bottom=snowDepth(world,a),top=snowDepth(world,b);
                                if(top!=0||bottom!=0){
                                    if(next.x!=from.x&&next.z!=from.z)continue;
                                    double rise=(top==0?next.y:snowFloor(world,b,top))
                                        -(bottom==0?from.y:snowFloor(world,a,bottom));
                                    if(rise>1.2)continue;
                                }
                                if(!Stroll.canStep(from.y,next.y,
                                    stackedSupply(world.getBlockState(floor))))continue;
                            }
                            out[kept++]=next;
                        }
                        return kept;
                    }
                    @Override public PathType getPathType(PathfindingContext context,int x,int y,int z){
                        var pos=new BlockPos(x,y,z);
                        if(pos.equals(avoidNode)&&Courier.this.level().getGameTime()<avoidUntil
                            &&!pos.equals(Courier.this.blockPosition()))return PathType.BLOCKED;
                        if(barrier(context.getBlockState(pos.below())))return PathType.BLOCKED;
                        if(rackBay(pos,context::getBlockState))return PathType.BLOCKED;
                        // Keep feet off feed bins and the entire dye machine.
                        // A courier loaded inside still needs a route back out.
                        if((booth(context.getBlockState(pos))||booth(context.getBlockState(pos.below())))
                            &&!booth(context.getBlockState(Courier.this.blockPosition()))
                            &&!booth(context.getBlockState(Courier.this.blockPosition().below())))return PathType.BLOCKED;
                        if((feeder(context.getBlockState(pos))||feeder(context.getBlockState(pos.below())))
                            &&(pos.getX()!=Courier.this.blockPosition().getX()||pos.getZ()!=Courier.this.blockPosition().getZ()))
                            return PathType.BLOCKED;
                        return super.getPathType(context,x,y,z);
                    }
                };
                nodeEvaluator.setCanPassDoors(true);
                return new net.minecraft.world.level.pathfinder.PathFinder(nodeEvaluator,maxNodes);
            }
            @Override public void tick(){
                super.tick();
                if(world instanceof ServerLevel server){guideSnowRise(server,speedModifier);guideFarmCorner(server,speedModifier);guideDoor(server,speedModifier);}
            }
        };
    }
    private void guideDoor(ServerLevel level,double speed){
        if(isSleeping()||!onGround())return;
        var path=getNavigation().getPath();
        if(path==null||path.isDone())return;
        // Keep guiding after the navigation target advances past the door.
        int next=path.getNextNodeIndex();
        for(int i=Math.max(1,next-1);i<Math.min(path.getNodeCount()-1,next+2);i++){
            var pos=path.getNodePos(i);
            if(!level.hasChunkAt(pos)||distanceToSqr(Vec3.atBottomCenterOf(pos))>3)continue;
            var state=level.getBlockState(pos);
            if(!(state.getBlock() instanceof DoorBlock)||!state.getValue(DoorBlock.OPEN))continue;
            if(state.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER)pos=pos.below();
            if(Math.abs(getY()-pos.getY())>.6)continue;
            var base=level.getBlockState(pos);
            var upper=level.getBlockState(pos.above());
            if(!base.is(state.getBlock())||!upper.is(state.getBlock())||!base.getValue(DoorBlock.OPEN)
                ||base.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER||upper.getValue(DoorBlock.HALF)!=DoubleBlockHalf.UPPER)continue;
            var shape=base.getCollisionShape(level,pos);
            if(shape.isEmpty())continue;
            var panel=shape.bounds();
            boolean alongX=base.getValue(DoorBlock.FACING).getAxis()==Direction.Axis.X;
            var before=path.getNodePos(i-1).subtract(pos);
            var after=path.getNodePos(i+1).subtract(pos);
            var aim=DoorLane.aim(alongX,alongX?before.getX():before.getZ(),alongX?after.getX():after.getZ(),
                getX()-pos.getX(),getZ()-pos.getZ(),alongX?panel.minZ:panel.minX,alongX?panel.maxZ:panel.maxX);
            if(aim==null)continue;
            getMoveControl().setWantedPosition(pos.getX()+aim.x(),pos.getY(),pos.getZ()+aim.z(),Math.min(speed,.9));
            return;
        }
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);
        builder.define(PACK,false);
        builder.define(LOOK,0);
        builder.define(SEAT,Optional.empty());
        builder.define(OUT,Direction.NORTH);
        builder.define(BREAD,false);
        builder.define(WRITING,false);
    }
    void assign(Warehouse.Record controller,int index){
        home=controller;
        station=index;
        entityData.set(LOOK,index|(WorkerStyle.alternate(home,index)?4:0));
        setCustomName(Component.literal(Shift.NAMES[index]+" • Courier"));
        setCustomNameVisible(false);
        wear(home.crew.away(index));
    }
    boolean onRoster(){return isAlive()&&home!=null&&!home.isRemoved()&&home.crew.workers[station]==this;}
    double workSpeed(double normal){return normal*Warehouse.travel(home==null?0:home.upgrades);}
    int workTicks(int ticks){return (int)Math.ceil(ticks/Warehouse.rate(home==null?0:home.upgrades));}
    Hall warehouseHall(){return home==null?null:home.hall();}
    // Snapshot openings once per departure. Pathfinding still decides whether
    // a candidate is reachable. Do not load chunks just to inspect a landing.
    java.util.List<BlockPos> exitLandings(BlockPos destination){
        var choices=new java.util.ArrayList<BlockPos>();
        var world=level();
        warehouseHall().perimeter((wall,out)->{
            if(!world.hasChunkAt(wall)||!world.hasChunkAt(out))return;
            var state=world.getBlockState(wall);
            if(state.getBlock() instanceof DoorBlock door){
                if(!state.getValue(DoorBlock.OPEN)&&!door.type().canOpenByHand())return;
            }else if(!clearExit(wall)||!clearExit(wall.above())||rackBay(wall,world::getBlockState))return;
            if(!clearExit(out)||!clearExit(out.above()))return;
            var p=clearExit(out.below())?out.below():out;
            var floor=world.getBlockState(p.below());
            if(!floor.getFluidState().isEmpty()||floor.getCollisionShape(world,p.below()).isEmpty()
                ||barrier(floor)||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CACTUS))return;
            choices.add(p);
        });
        var from=blockPosition();
        choices.sort(java.util.Comparator.comparingDouble(p->
            Math.sqrt(from.distSqr(p))+Math.sqrt(destination.distSqr(p))));
        return choices;
    }
    private boolean clearExit(BlockPos p){
        var state=level().getBlockState(p);
        return state.getFluidState().isEmpty()&&state.getCollisionShape(level(),p).isEmpty();
    }
    int cargoCapacity(){return Cargo.capacity(home.upgrades);}
    Cargo cargo(){return home.crew.cargo[station];}
    int activity(){return home.crew.status[station];}
    private final WorkerAudio.Reply reply=new WorkerAudio.Reply();
    private void acknowledge(){
        reply.play(this,switch(station){
            case 0 -> WorkerAudio.Role.PIP;
            case 1 -> WorkerAudio.Role.HAZEL;
            case 2 -> WorkerAudio.Role.JASPER;
            default -> WorkerAudio.Role.CLOVER;
        },alternateStyle());
    }
    @Override protected net.minecraft.world.InteractionResult mobInteract(net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand){
        if(hand==net.minecraft.world.InteractionHand.MAIN_HAND&&WorkerStyle.brushing(player)){
            boolean before=alternateStyle();
            if(player instanceof net.minecraft.server.level.ServerPlayer&&onRoster()&&home.allowed(player))
                entityData.set(LOOK,station|(WorkerStyle.change(player,home,station)?4:0));
            if(before!=alternateStyle())acknowledge();
            return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
        }
        var previousMenu=player.containerMenu;
        if(player instanceof net.minecraft.server.level.ServerPlayer server&&onRoster())
            server.openMenu(new net.minecraft.world.SimpleMenuProvider((id,inv,p)->new PackMenu(id,this),
                Component.literal(Shift.NAMES[station]+" • Backpack")));
        if(player.containerMenu!=previousMenu)acknowledge();
        return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
    }
    boolean alternateStyle(){return (entityData.get(LOOK)&4)!=0;}
    int lookIndex(){return entityData.get(LOOK)&3;}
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
        if(level() instanceof ServerLevel server)checkPerch(server);
        if(writing()&&home!=null){
            float facing=home.hall().boardFace().getOpposite().toYRot();
            setYRot(facing);setYBodyRot(facing);setYHeadRot(facing);setXRot(-8);
        }
        if(seat()!=null&&!isSleeping()){
            float facing=outward().toYRot();
            setYRot(facing);
            setYBodyRot(facing);
            setYHeadRot(facing);
            setXRot(0);
            if(!level().isClientSide)entityData.set(BREAD,Shift.snack(tickCount,getId()));
        }
    }
    BlockPos seat(){return entityData.get(SEAT).orElse(null);}
    Direction outward(){return entityData.get(OUT);}
    boolean snacking(){return entityData.get(BREAD);}
    void stand(){
        if(seat()==null)return;
        entityData.set(SEAT,Optional.empty());
        entityData.set(BREAD,false);
    }
    void relax(BlockPos pillow,Direction out){
        var foot=pillow.relative(out);
        var landing=foot.relative(out);
        if(!level().hasChunkAt(foot)||!level().hasChunkAt(landing)){stand();return;}
        var head=level().getBlockState(pillow);
        var end=level().getBlockState(foot);
        if(!head.is(Blocks.CYAN_BED)||!end.is(Blocks.CYAN_BED)
            ||head.getValue(BedBlock.PART)!=BedPart.HEAD||end.getValue(BedBlock.PART)!=BedPart.FOOT
            ||head.getValue(BedBlock.FACING)!=out.getOpposite()||end.getValue(BedBlock.FACING)!=out.getOpposite()
            ||head.getValue(BedBlock.OCCUPIED)||!level().getBlockState(foot.above()).isAir()
            ||!walk(landing,.8)){
            stand();
            return;
        }
        // Sit on the short end with boots over the floor, facing away from the pillow.
        entityData.set(OUT,out);
        entityData.set(SEAT,Optional.of(foot));
    }
    void retire(){
        if(isSleeping())stopSleeping();
        discard();
    }
    boolean leaveBed(BlockPos pillow,BlockPos feet){
        var floor=Vec3.atBottomCenterOf(feet);
        if(!Shift.onMattress(getX()-floor.x,getY()-floor.y,getZ()-floor.z))return true;
        var bed=level().getBlockState(pillow);
        if(!bed.is(net.minecraft.world.level.block.Blocks.CYAN_BED))return true;
        var foot=pillow.relative(bed.getValue(net.minecraft.world.level.block.BedBlock.FACING).getOpposite());
        // Test the footprint too, since the center can already be over the edge.
        var box=getBoundingBox();
        if(!box.intersects(new net.minecraft.world.phys.AABB(pillow))&&
           !box.intersects(new net.minecraft.world.phys.AABB(foot)))return true;
        var landing=box.move(floor.x-getX(),floor.y-getY(),floor.z-getZ());
        if(!level().getBlockState(feet.below()).isFaceSturdy(level(),feet.below(),net.minecraft.core.Direction.UP)
            ||!level().getFluidState(feet).isEmpty()||!level().noCollision(this,landing)
            ||!level().getEntities(this,landing,e->e instanceof LivingEntity&&!e.isSpectator()).isEmpty())return false;
        getNavigation().stop();
        target=null;
        setPos(floor);
        setDeltaMovement(Vec3.ZERO);
        return true;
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
    void endIdle(){
        if(idleGoal!=null)getNavigation().stop();
        idleGoal=lookAtRack=null;
        idleUntil=0;
    }
    private boolean freeAisle(BlockPos pos){
        if(!level().hasChunkAt(pos)||!level().getBlockState(pos.below()).isFaceSturdy(level(),pos.below(),net.minecraft.core.Direction.UP)
            ||!level().getFluidState(pos).isEmpty())return false;
        var box=getBoundingBox().move(pos.getX()+.5-getX(),pos.getY()-getY(),pos.getZ()+.5-getZ());
        if(!level().noCollision(this,box))return false;
        for(var other:home.crew.workers){
            if(other==null||other==this||!other.isAlive())continue;
            if(other.idleGoal!=null&&other.idleGoal.distSqr(pos)<4)return false;
            if(other.distanceToSqr(Vec3.atBottomCenterOf(pos))<4)return false;
        }
        return true;
    }
    void idle(Hall hall){
        long now=level().getGameTime();
        if(now<idleUntil){
            if(lookAtRack!=null)getLookControl().setLookAt(lookAtRack.getX()+.5,lookAtRack.getY()+.5,lookAtRack.getZ()+.5);
            return;
        }
        if(idleGoal!=null){
            if(distanceToSqr(Vec3.atBottomCenterOf(idleGoal))<.81){
                getNavigation().stop();
                idleGoal=null;
                idleUntil=now+Shift.pauseTicks(random.nextInt(15));
                return;
            }
            if(!getNavigation().isDone()&&now<walkDeadline)return;
            endIdle();
        }
        lookAtRack=null;
        // Sample independent destinations. Favor short walks without fixing a route.
        var nav=getNavigation();
        for(int attempt=0;attempt<6;attempt++){
            var spot=hall.aisle(random.nextInt(Shift.SPOTS));
            var pos=spot.feet();
            double distance=distanceToSqr(Vec3.atBottomCenterOf(pos));
            if(distance<4||(attempt<3&&distance>49)||!freeAisle(pos))continue;
            if(!level().hasChunkAt(spot.rack())||!level().getBlockState(spot.rack()).is(Logistics.RACK.get()))continue;
            var path=nav.createPath(pos,0);
            if(path==null||!path.canReach()||!nav.moveTo(path,.65+random.nextDouble()*.2))continue;
            idleGoal=pos;
            lookAtRack=spot.rack();
            walkDeadline=now+400;
            return;
        }
        idleUntil=now+40+random.nextInt(61);
    }
}
