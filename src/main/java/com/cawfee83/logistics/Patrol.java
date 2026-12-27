package com.cawfee83.logistics;

import com.cawfee83.mad_core.navigation.MailboxAccess;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** One transient route per resident. The hook remains the source of pack ownership. */
final class Patrol {
    private static final int IDLE=3,WALK=10,VISIT=11,RUN=12,INSPECT=13,HOME=14,STROLL_HOME=15,SUPPLY=21;
    private int state=IDLE;
    private BlockPos goal,lastCenter;
    private BlockPos exit;
    private final Deque<BlockPos> exits=new ArrayDeque<>();
    private int stopsLeft;
    private BlockPos lookout;
    private Sightings.Coverage coverage;
    private void finishLookout(Courier c,long now,boolean seen,int delay){
        if(lookout==null)return;
        coverage.finish(lookout.asLong(),c.getId(),now,seen,delay);
        lookout=null;
    }
    private long until,searchAt,progressAt,nextDescent;
    private double best;
    private Vec3 lastMotion;
    private long motionAt;
    private final Map<BlockPos,Long> retry=new HashMap<>();

    private void start(Courier c,int phase,BlockPos destination,long now){
        finishLookout(c,now,false,0);
        c.endIdle();
        c.getNavigation().stop();
        state=phase;
        goal=destination;waitingFor=null;
        exit=null;exits.clear();
        searchAt=now;
        progressAt=now;
        best=Double.MAX_VALUE;
        lastMotion=c.position();motionAt=now;
    }
    private void returnHome(Courier c,Hall hall,int index,long now){
        start(c,HOME,hall.at(6+index%2,0,2),now);
    }
    private void walkHome(Courier c,Hall hall,int index,long now){
        start(c,STROLL_HOME,hall.at(6+index%2,0,2),now);
    }
    private boolean headingHome(){return state==HOME||state==STROLL_HOME;}
    boolean availableForOrder(){return state==IDLE;}
    void abortSupply(Courier c,Hall hall,int index,long now){returnHome(c,hall,index,now);}
    boolean serving(BlockPos pos){return state==SUPPLY&&pos.equals(goal);}
    private BlockPos pickup;
    boolean collecting(){return pickup!=null;}
    void pickupHere(Warehouse.Record home,Courier c,int i,Mailbox.Post post,Sightings board,long now){
        home.crew.orders.collect(home,post,i);
        var bag=home.crew.cargo[i];
        if(post.out.isEmpty()||bag.nextSlot(home.upgrades)<0)return;
        long key=post.getBlockPos().asLong();
        board.spot(key);
        if(!board.claim(key,c.getId(),now))return;
        bag.pickup(home,post,(ServerLevel)c.level(),home.crew.cargo);
        if(post.pending())board.defer(key,c.getId(),now+40);
        else board.clear(key);
    }
    // One reported stop on the return leg only. Paper needs no pack slot.
    void planPickup(Warehouse.Record home,Courier c,int i,List<Mailbox.Post> sites,Sightings board,
                    long now,BlockPos from,BlockPos to){
        boolean room=home.crew.cargo[i].nextSlot(home.upgrades)>=0;
        double direct=Math.sqrt(from.distSqr(to));
        var candidates=new ArrayList<BlockPos>();
        for(var post:sites){
            var pos=post.getBlockPos();
            if(pos.equals(from)||pos.equals(to)||!post.pending()||(!room&&!post.hasMail())
                ||!board.reported(pos.asLong())||!((ServerLevel)c.level()).isPositionEntityTicking(pos))continue;
            double remaining=Math.sqrt(pos.distSqr(to));
            if(remaining<direct&&Math.sqrt(from.distSqr(pos))+remaining<=direct+6)candidates.add(pos);
        }
        candidates.sort(Comparator.comparingDouble(pos->from.distSqr(pos)));
        for(var pos:candidates)if(board.claim(pos.asLong(),c.getId(),now)){
            pickup=pos;break;
        }
    }
    boolean pickupLeg(Warehouse.Record home,Courier c,int i,List<Mailbox.Post> sites,Sightings board,
                      int[] budget,boolean working){
        long now=c.level().getGameTime();
        long key=pickup.asLong();
        if(working
            &&((ServerLevel)c.level()).isPositionEntityTicking(pickup)&&board.claim(key,c.getId(),now)){
            for(var post:sites)if(pickup.equals(post.getBlockPos())&&!post.isRemoved()&&post.pending()&&(post.hasMail()||home.crew.cargo[i].nextSlot(home.upgrades)>=0)){
                int arrived=supply(c,pickup,now,budget);
                if(arrived==0)return true;
                if(arrived>0){
                    pickupHere(home,c,i,post,board,now);
                    if(!post.pending())board.clear(key);
                }
                break;
            }
        }
        board.defer(key,c.getId(),now+40);
        pickup=null;
        return false;
    }
    int supply(Courier c,BlockPos box,long now,int[] budget){
        if(state!=SUPPLY||!box.equals(goal)){start(c,SUPPLY,box,now);until=0;}
        if(waitTurn(c,now,budget)){until=0;return now-waitingSince>140?-1:0;}
        if(atMailbox(c)){
            if(until==0)until=now+c.workTicks(20);
            return now>=until?1:0;
        }
        until=0;
        return travel(c,now,budget)?0:-1;
    }
    private static final int BOARD=23;
    private long writingUntil,approachUntil,boardRetry;
    void stopWriting(Courier c,Hall hall,int index,long now){
        if(state!=BOARD&&approachUntil==0&&!c.writing())return;
        if(state==BOARD)returnHome(c,hall,index,now);
        c.writing(false);writingUntil=approachUntil=0;
    }
    // A courier with several papers signs once. Never hold a delivery hostage
    // to a missing fixture or an obstructed writing spot.
    int record(Courier c,Hall hall,int index,Sightings reports,int[] budget,boolean occupied){
        long now=c.level().getGameTime();
        if(now<boardRetry)return -1;
        var pos=hall.board();
        var feet=hall.writingSpot();
        if(approachUntil==0){
            // Clear the threshold before turning across the inside of the doorpost.
            start(c,BOARD,hall.at(6,0,2),now);
            approachUntil=now+600;
        }
        if(approachUntil<0||now>=approachUntil||now-progressAt>180
            ||(c.level().hasChunkAt(pos)&&!c.level().getBlockState(pos).is(Logistics.BOARD.get()))){
            if(approachUntil>0){stopWriting(c,hall,index,now);approachUntil=-1;}
            if(recall(c,hall,index,reports,budget))return 19;
            // Reaching the recall point is not a completed board visit.
            approachUntil=0;boardRetry=now+100;return -1;
        }
        if(!goal.equals(feet)){
            if(!near(c,goal,.8)){travel(c,now,budget);return 19;}
            start(c,BOARD,feet,now);
        }
        if(writingUntil!=0&&!near(c,feet,.55)){c.writing(false);writingUntil=0;}
        if(!near(c,feet,2.2)){travel(c,now,budget);return 19;}
        progressAt=now;
        if(occupied&&!c.writing()){c.getNavigation().stop();return 19;}
        if(!c.level().hasChunkAt(feet)||!c.level().getBlockState(feet).getCollisionShape(c.level(),feet).isEmpty()
            ||!c.level().getBlockState(feet.above()).getCollisionShape(c.level(),feet.above()).isEmpty()){
            approachUntil=now;return 19;
        }
        if(!near(c,feet,.55)){
            if(!c.walk(feet,1.1))return 19;
            var center=Vec3.atBottomCenterOf(feet);
            c.getMoveControl().setWantedPosition(center.x,center.y,center.z,.65);
            return 19;
        }
        c.getNavigation().stop();
        if(writingUntil==0)writingUntil=now+c.workTicks(30);
        c.writing(true);
        if(now<writingUntil)return BOARD;
        c.writing(false);
        writingUntil=approachUntil=0;
        start(c,IDLE,null,now);
        return 0;
    }
    private boolean busy(){return state==RUN||state==INSPECT;}
    boolean recall(Courier c,Hall hall,int index,Sightings board,int[] budget){
        if(state==IDLE){until=0;return false;}
        long now=c.level().getGameTime();
        if(busy())board.defer(goal.asLong(),c.getId(),now);
        if(state!=HOME)returnHome(c,hall,index,now);
        if(near(c,goal,1.5)){start(c,IDLE,null,now);until=0;return false;}
        travel(c,now,budget);
        return true;
    }
    private static boolean near(Courier c,BlockPos p,double radius){
        return c.distanceToSqr(Vec3.atBottomCenterOf(p))<=radius*radius;
    }
    private static boolean sees(Courier c,BlockPos p){
        var lamp=p.above();
        var eye=c.getEyePosition();
        var end=Vec3.atCenterOf(lamp);
        if(!Sightings.visible(eye.distanceToSqr(end)))return false;
        return clearView(c,eye,end,lamp);
    }
    private static boolean clearView(Courier c,Vec3 eye,Vec3 end,BlockPos lamp){
        var hit=c.level().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,c));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(lamp);
    }
    private static void look(Courier c,BlockPos p){
        c.getLookControl().setLookAt(p.getX()+.5,p.getY()+1.5,p.getZ()+.5,35,25);
    }
    void report(Courier c,Mailbox.Post post,Sightings board){
        var pos=post.getBlockPos();
        if(post.pending()&&sees(c,pos))board.spot(pos.asLong());
    }
    int work(Warehouse.Record home,Courier c,Hall hall,int index,List<Mailbox.Post> sites,List<BlockPos> centers,Courier[] crew,Sightings board,int[] budget){
        var level=(ServerLevel)c.level();
        long now=level.getGameTime();
        var rng=c.getRandom();
        retry.values().removeIf(t->t<=now);
        coverage=board.coverage;
        boolean linked=false;
        Mailbox.Post current=null;
        var available=new ArrayList<Mailbox.Post>();
        for(var post:sites){
            var pos=post.getBlockPos();
            if(!level.isPositionEntityTicking(pos))continue;
            if(pos.equals(goal))current=post;
            if(pos.equals(lookout))linked=true;
            if(!post.pending())continue;
            if(sees(c,pos))board.spot(pos.asLong());
            if(!retry.containsKey(pos))available.add(post);
        }
        if(lookout!=null){
            if(!linked||!coverage.reserve(lookout.asLong(),c.getId(),now)){
                finishLookout(c,now,false,0);
                if(!wander(c,hall,sites,centers,crew,now))walkHome(c,hall,index,now);
            }else if(horizontal(c.blockPosition(),lookout)<=12*12&&sees(c,lookout)){
                look(c,lookout);
                finishLookout(c,now,true,400+rng.nextInt(401));
            }
        }
        if(busy()&&(current==null||!current.pending()||!board.claim(goal.asLong(),c.getId(),now))){
            board.defer(goal.asLong(),c.getId(),now+40);
            walkHome(c,hall,index,now);
        }
        if(state!=HOME&&!busy()){
            available.sort(Comparator.comparingDouble(p->c.distanceToSqr(Vec3.atCenterOf(p.getBlockPos()))));
            for(var post:available){
                var pos=post.getBlockPos();
                if(post.pending()&&board.claim(pos.asLong(),c.getId(),now)){
                    start(c,RUN,pos,now);
                    current=post;
                    break;
                }
            }
        }
        if(state==IDLE){
            if((centers.isEmpty()&&sites.isEmpty())||now<until){c.idle(hall);return IDLE;}
            if(until==0){
                until=now+20+index*50+rng.nextInt(80);
                c.idle(hall);return IDLE;
            }
            stopsLeft=3+rng.nextInt(4);
            if(!wander(c,hall,sites,centers,crew,now)){
                until=now+100+rng.nextInt(120);
                c.idle(hall);return IDLE;
            }
        }
        if(headingHome()&&near(c,goal,1.5)){
            start(c,IDLE,null,now);
            until=now+120+rng.nextInt(201);
            return IDLE;
        }
        if((state==WALK||state==VISIT)&&near(c,goal,1.65)&&Courier.nearBooth((ServerLevel)c.level(),c.blockPosition(),1)){
            walkHome(c,hall,index,now);
        }
        if(state==WALK&&near(c,goal,1.65)){
            finishLookout(c,now,false,240);
            start(c,VISIT,goal,now);
            until=now+70+rng.nextInt(131);
        }
        if(state==VISIT){
            if(now<until){
                if(now%60==0&&lastCenter!=null)look(c,lastCenter);
                else if(now%60==30)look(c,goal.offset(rng.nextInt(7)-3,0,rng.nextInt(7)-3));
                return VISIT;
            }
            if(stopsLeft<=0||!wander(c,hall,sites,centers,crew,now))walkHome(c,hall,index,now);
        }
        if(busy()){
            if(waitTurn(c,now,budget)){
                if(now-waitingSince>140){
                    board.defer(goal.asLong(),c.getId(),now+200);
                    retry.put(goal,now+200);
                    walkHome(c,hall,index,now);
                    return state;
                }
                if(state==INSPECT){state=RUN;until=0;}
                return RUN;
            }
            if(!atMailbox(c)){
                if(state==INSPECT)start(c,RUN,goal,now);
            }else if(state==RUN){
                start(c,INSPECT,goal,now);
                until=now+c.workTicks(40);
                return INSPECT;
            }else if(now<until)return INSPECT;
            else{
                boolean letters=home.crew.orders.collect(home,current,index);
                var from=current.getBlockPos();
                if(current.out.isEmpty()){
                    board.clear(goal.asLong());
                    returnHome(c,hall,index,now);
                }else if(home.crew.cargo[index].pickup(home,current,level,home.crew.cargo)){
                    if(!current.out.isEmpty())board.defer(goal.asLong(),c.getId(),now+80);
                    else board.clear(goal.asLong());
                    home.crew.noSpace[index]=0;
                    returnHome(c,hall,index,now);
                }else{
                    home.crew.noSpace[index]=now+400;
                    board.defer(goal.asLong(),c.getId(),now+600);
                    if(letters)returnHome(c,hall,index,now);else walkHome(c,hall,index,now);
                }
                if(letters||!home.crew.cargo[index].pack.isEmpty())
                    planPickup(home,c,index,sites,board,now,from,home.getBlockPos());
            }
        }
        if(!travel(c,now,budget)&&!headingHome()){
            finishLookout(c,now,false,300);
            retry.put(goal,now+600);
            if(busy())board.defer(goal.asLong(),c.getId(),now+200);
            if(state!=WALK||stopsLeft<=0||!wander(c,hall,sites,centers,crew,now))walkHome(c,hall,index,now);
        }
        return state;
    }
    // Vary the route and the observation point. Never consult mailbox contents here.
    private boolean wander(Courier c,Hall hall,List<Mailbox.Post> sites,List<BlockPos> centers,Courier[] crew,long now){
        var level=(ServerLevel)c.level();
        var rng=c.getRandom();
        BlockPos target=null;
        long best=-1;
        for(var post:sites){
            var pos=post.getBlockPos();
            if(!level.isPositionEntityTicking(pos))continue;
            long score=coverage.priority(pos.asLong(),now,rng.nextInt(401));
            if(score>best){target=pos;best=score;}
        }
        // Sometimes take an ordinary stroll between checks, never skip the first check.
        if(target!=null&&(goal==null||centers.isEmpty()||rng.nextInt(4)!=0)
                &&coverage.reserve(target.asLong(),c.getId(),now)){
            if(sample(c,hall,sites,centers,crew,now,target,16)){
                lookout=target;
                return true;
            }
            coverage.finish(target.asLong(),c.getId(),now,false,240);
            return !centers.isEmpty()&&sample(c,hall,sites,centers,crew,now,null,8);
        }
        return !centers.isEmpty()&&sample(c,hall,sites,centers,crew,now,null,24);
    }
    private boolean sample(Courier c,Hall hall,List<Mailbox.Post> sites,List<BlockPos> centers,Courier[] crew,long now,BlockPos target,int attempts){
        var level=(ServerLevel)c.level();
        var rng=c.getRandom();
        BlockPos chosen=null,anchor=null;
        double bestScore=-1;
        int first=target==null?rng.nextInt(centers.size()):0;
        double angle=rng.nextDouble()*Math.PI*2;
        for(int i=0;i<attempts;i++){
            var center=target!=null?target:centers.get((first+i)%centers.size());
            if(target==null&&i<12&&centers.size()>1&&center.equals(lastCenter))continue;
            double theta=target==null?rng.nextDouble()*Math.PI*2:angle+i*2.399963;
            int radius=target==null?9+rng.nextInt(i%3==0?22:10):4+rng.nextInt(7);
            var column=center.offset((int)Math.round(Math.cos(theta)*radius),0,(int)Math.round(Math.sin(theta)*radius));
            if(!level.isPositionEntityTicking(column)||!level.hasChunkAt(column))continue;
            var p=level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column);
            if(Math.abs(p.getY()-center.getY())>5||retry.containsKey(p))continue;
            var floor=level.getBlockState(p.below());
            if(Courier.stackedSupply(floor))continue;
            boolean road=floor.is(net.minecraft.world.level.block.Blocks.DIRT_PATH);
            if(!road&&!floor.isFaceSturdy(level,p.below(),net.minecraft.core.Direction.UP))continue;
            // The height map also returns rooftops. Keep patrols on supported
            // ground without restricting actual work routes or warehouse stairs.
            if(!road){
                if(p.getY()>center.getY()+1||floor.is(net.minecraft.tags.BlockTags.STAIRS)
                    ||floor.is(net.minecraft.tags.BlockTags.SLABS))continue;
                if(level.getBlockState(p.below(2)).isAir()||level.getBlockState(p.below(3)).isAir())continue;
            }
            if(floor.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                ||floor.is(net.minecraft.world.level.block.Blocks.CACTUS)
                ||floor.is(net.minecraft.tags.BlockTags.LEAVES))continue;
            if(!level.getFluidState(p).isEmpty()||!level.getBlockState(p).isAir()
                ||!level.getBlockState(p.above()).isAir())continue;
            double postGap=Double.MAX_VALUE,crewGap=Double.MAX_VALUE;
            for(var post:sites)postGap=Math.min(postGap,horizontal(p,post.getBlockPos()));
            for(var other:crew)if(other!=null&&other!=c&&other.isAlive()&&other.patrol.goal!=null)
                crewGap=Math.min(crewGap,horizontal(p,other.patrol.goal));
            if(target==null){
                if(!Stroll.space(hall.controller().distSqr(p),horizontal(p,c.blockPosition()),postGap,crewGap))continue;
            }else{
                if(!Sightings.inRange(hall.controller().distSqr(p))||hall.containsFloor(p)
                    ||postGap<9||crewGap<25||horizontal(p,c.blockPosition())<9)continue;
                if(!level.hasChunkAt(new BlockPos(p.getX(),p.getY(),target.getZ()))
                    ||!level.hasChunkAt(new BlockPos(target.getX(),p.getY(),p.getZ())))continue;
                var lamp=target.above();
                if(!clearView(c,Vec3.atBottomCenterOf(p).add(0,c.getEyeHeight(),0),Vec3.atCenterOf(lamp),lamp))continue;
            }
            if(Courier.nearBooth(level,p,2))continue;
            double score=rng.nextDouble()+(road?2:0)+(center.equals(lastCenter)?0:1)
                +(radius<=18?.35:0)-Math.abs(p.getY()-center.getY())*.15;
            if(score>bestScore){bestScore=score;chosen=p;anchor=center;}
        }
        if(chosen==null)return false;
        lastCenter=anchor;
        stopsLeft--;
        start(c,WALK,chosen,now);
        return true;
    }
    private static double horizontal(BlockPos a,BlockPos b){
        double dx=a.getX()-b.getX(),dz=a.getZ()-b.getZ();
        return dx*dx+dz*dz;
    }
    private long waitingSince=-1,stepAt;
    private BlockPos waitingFor;
    private boolean waitTurn(Courier c,long now,int[] budget){
        var level=c.level();
        if(leaving(c,goal))return resume(c,now);
        if(!near(c,goal,4)||!level.hasChunkAt(goal)
            ||!(level.getBlockEntity(goal) instanceof Mailbox.Post post))return resume(c,now);
        var tile=MailboxAccess.front(level,goal);
        if(tile==null)return resume(c,now);
        int rank=post.line.join(c.getId(),now);
        // Give a resident already using the front room to finish. Couriers
        // arriving behind the first wait outside its interaction tile.
        boolean occupied=!level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
            new AABB(tile).inflate(-.12,0,-.12),m->m!=c&&m.isAlive()&&!(m instanceof Courier)).isEmpty();
        if(rank==0&&!occupied)return resume(c,now);
        if(!goal.equals(waitingFor)){
            waitingFor=goal;waitingSince=now;stepAt=now;
            c.getNavigation().stop();
        }
        look(c,goal);
        if(now>=stepAt&&budget[0]>0&&near(c,tile,1.3)){
            var nav=c.getNavigation();
            int dx=tile.getX()-goal.getX(),dz=tile.getZ()-goal.getZ();
            int side=(rank%2==0?1:-1);
            int attempt=(int)((now-waitingSince)/20)%3;
            int lateral=attempt==2?0:side*(attempt==0?1:-1);
            int depth=attempt==2?2:1;
            var spot=tile.offset(dx*depth-dz*lateral,0,dz*depth+dx*lateral);
            stepAt=now+20;
            if(level.hasChunkAt(spot)&&nav.isStableDestination(spot)
                &&level.getFluidState(spot).isEmpty()&&level.getBlockState(spot).isAir()
                &&level.getBlockState(spot.above()).isAir()&&level.noCollision(c,new AABB(spot).expandTowards(0,1,0))){
                budget[0]--;
                var path=nav.createPath(spot,0,6);
                if(path!=null&&path.canReach()&&path.getNodeCount()<=5)nav.moveTo(path,Stroll.speed(false));
            }
        }
        return true;
    }
    private boolean resume(Courier c,long now){
        if(waitingFor!=null){
            waitingFor=null;c.getNavigation().stop();searchAt=progressAt=now;best=Double.MAX_VALUE;
        }
        return false;
    }
    // Keep the post as the claim address. Only navigation targets the envelope side.
    private BlockPos front;
    private boolean aligning;
    private boolean atMailbox(Courier c){
        front=MailboxAccess.front(c.level(),goal);
        if(leaving(c,front)){aligning=false;return false;}
        var step=front==null?MailboxAccess.Step.ROUTE:MailboxAccess.align(c,goal,front,Stroll.speed(true));
        aligning=step==MailboxAccess.Step.ALIGNING;
        return step==MailboxAccess.Step.READY;
    }
    // A partial path to a distant post can end at a rack against the back
    // wall. Finish a short, exact route through a reachable opening first.
    private boolean leaving(Courier c,BlockPos destination){
        if(destination==null)return false;
        Hall hall=c.warehouseHall();
        return hall!=null&&hall.containsFloor(c.blockPosition())&&!hall.containsFloor(destination);
    }
    private boolean raisedDeck(Courier c,BlockPos destination){
        if(!c.onGround()||c.getY()<destination.getY()+1.5)return false;
        var hall=c.warehouseHall();
        if(hall!=null&&hall.containsFloor(c.blockPosition()))return false;
        var floor=c.level().getBlockState(BlockPos.containing(c.getX(),c.getY()-.05,c.getZ()));
        return Courier.stackedSupply(floor)||floor.is(net.minecraft.tags.BlockTags.PLANKS)
            ||floor.is(net.minecraft.tags.BlockTags.SLABS)||floor.is(net.minecraft.tags.BlockTags.STAIRS);
    }

    private boolean descend(Courier c){
        var level=c.level();
        var ground=new java.util.HashSet<BlockPos>();
        for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++){
            var column=c.blockPosition().offset(x,0,z);
            if(!level.hasChunkAt(column))continue;
            var p=level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column);
            if(p.getY()>c.getY()-1.5||p.getY()<c.getY()-6)continue;
            var floor=level.getBlockState(p.below());
            if(!floor.is(net.minecraft.tags.BlockTags.DIRT)&&!floor.is(net.minecraft.world.level.block.Blocks.DIRT_PATH)
                &&!floor.is(net.minecraft.world.level.block.Blocks.GRAVEL)
                &&!floor.is(net.minecraft.world.level.block.Blocks.COBBLESTONE))continue;
            if(level.isEmptyBlock(p)&&level.isEmptyBlock(p.above()))ground.add(p);
        }
        if(ground.isEmpty())return false;
        var nav=c.getNavigation();
        var path=nav.createPath(ground,0);
        if(path==null||!path.canReach()||path.getNodeCount()<2
            ||!ground.contains(path.getNodePos(path.getNodeCount()-1)))return false;
        for(int i=1;i<path.getNodeCount();i++)
            if(path.getNode(i-1).y-path.getNode(i).y>c.getMaxFallDistance())return false;
        return nav.moveTo(path,Stroll.speed(false));
    }

    private boolean travel(Courier c,long now,int[] budget){
        var nav=c.getNavigation();
        boolean mail=state==RUN||state==SUPPLY;
        var destination=mail?front:goal;
        if(destination==null)return false;
        boolean outbound=(mail||state==WALK)&&leaving(c,destination);
        if(outbound){
            if(exit==null){
                if(now<searchAt||budget[0]<=0)return true;
                if(exits.isEmpty())exits.addAll(c.exitLandings(destination));
                if(exits.isEmpty())return false;
                exit=exits.removeFirst();
            }
            destination=exit;
        }else if(exit!=null){
            // Release the short path and start a fresh progress clock. The
            // mailbox and its claim have remained the task goal throughout.
            exit=null;exits.clear();nav.stop();searchAt=progressAt=motionAt=now;
            lastMotion=c.position();best=Double.MAX_VALUE;
        }
        double distance=c.distanceToSqr(Vec3.atBottomCenterOf(destination));
        if(distance+1<best){best=distance;progressAt=now;}
        if(now-progressAt>160&&!headingHome())return false;
        if(mail&&aligning&&!outbound)return true;
        if(lastMotion==null||c.position().distanceToSqr(lastMotion)>.09){
            lastMotion=c.position();motionAt=now;
        }else if(now-motionAt>=20){
            motionAt=now;
            if(!nav.isDone()&&now>=searchAt&&budget[0]>0){
                if(state==WALK&&!outbound){
                    nav.stop();
                    return false;
                }
                if(outbound){
                    nav.stop();exit=null;searchAt=now+10;
                    return true;
                }
                c.avoidStalledStep(destination,now);
                nav.stop();
                searchAt=now;
            }
        }
        if(now<searchAt||budget[0]<=0)return true;
        var path=nav.getPath();
        if(!nav.isDone()&&path!=null&&(path.canReach()||path.getNodeCount()-path.getNextNodeIndex()>6))return true;
        // Limit speculative wandering across warehouses. Delivery, recall
        // and active mail paths keep their warehouse-local priority.
        if(state==WALK&&!com.cawfee83.mad_core.worker.WorkerBudget.patrol((ServerLevel)c.level(),c.getId())){
            progressAt=Math.min(now,progressAt+1);return true;
        }
        budget[0]--;
        // Ask for a short partial route toward the real destination. Renew before
        // the last nodes, widening for detours if progress has stalled.
        nav.stop();
        // Spend this search slot on a safe way down. Keep the real job and its claim.
        if(now>=nextDescent&&now-progressAt>=60&&raisedDeck(c,destination)){
            nextDescent=now+200;
            searchAt=now+10;
            if(descend(c)){
                motionAt=progressAt=now;
                best=Double.MAX_VALUE;
            }
            return true;
        }
        int range=now-progressAt>80?40:24;
        var leg=nav.createPath(destination,outbound||mail||state==BOARD?0:1,outbound?36:range);
        if(outbound&&(leg==null||!leg.canReach()||leg.getNodeCount()<2)){
            // Spend at most one search per budget slot, trying the other
            // lane next. Never walk a partial route into a warehouse corner.
            exit=null;searchAt=now+10;
            return true;
        }
        searchAt=now+20;
        if(leg==null||leg.getNodeCount()<2){
            searchAt=now+50;
            if(state==WALK)return false;
            return true;
        }
        for(int i=0;i<leg.getNodeCount();i++){
            if(!((ServerLevel)c.level()).isPositionEntityTicking(leg.getNodePos(i))){
                searchAt=now+60;
                return headingHome();
            }
        }
        boolean active=state==RUN||state==HOME||state==SUPPLY||state==BOARD;
        nav.moveTo(leg,active?c.workSpeed(Stroll.speed(true)):Stroll.speed(false));
        return true;
    }
}
