package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** One transient route per resident. The hook remains the source of pack ownership. */
final class Patrol {
    private static final int IDLE=3,WALK=10,VISIT=11,RUN=12,INSPECT=13,HOME=14;
    private int state=IDLE;
    private BlockPos goal,last;
    private long until,searchAt,progressAt;
    private double best;
    private final Map<BlockPos,Long> retry=new HashMap<>();

    private void start(Courier c,int phase,BlockPos destination,long now){
        c.endIdle();
        c.getNavigation().stop();
        state=phase;
        goal=destination;
        searchAt=now;
        progressAt=now;
        best=Double.MAX_VALUE;
    }
    private void returnHome(Courier c,Hall hall,int index,long now){
        start(c,HOME,hall.at(6+index%2,0,2),now);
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
        var hit=c.level().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,c));
        return hit.getType()==HitResult.Type.MISS||hit.getBlockPos().equals(lamp);
    }
    private static void look(Courier c,BlockPos p){
        c.getLookControl().setLookAt(p.getX()+.5,p.getY()+1.5,p.getZ()+.5,35,25);
    }
    int work(Courier c,Hall hall,int index,List<Mailbox.Post> sites,Courier[] crew,Sightings board,int[] budget){
        var level=(ServerLevel)c.level();
        long now=level.getGameTime();
        var rng=c.getRandom();
        retry.values().removeIf(t->t<=now);
        Mailbox.Post current=null;
        var available=new ArrayList<Mailbox.Post>();
        for(var post:sites){
            var pos=post.getBlockPos();
            if(!level.isPositionEntityTicking(pos))continue;
            if(pos.equals(goal))current=post;
            if(post.pending()&&sees(c,pos))board.spot(pos.asLong());
            if(!retry.containsKey(pos))available.add(post);
        }
        if(busy()&&(current==null||!current.pending()||!board.claim(goal.asLong(),c.getId(),now))){
            board.defer(goal.asLong(),c.getId(),now+40);
            returnHome(c,hall,index,now);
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
        // Stagger social visits too. A sighting can still redirect any idle courier.
        available.removeIf(post->{
            var pos=post.getBlockPos();
            if(board.reported(pos.asLong()))return true;
            for(var other:crew)if(other!=null&&other!=c&&other.isAlive()&&pos.equals(other.patrol.goal))return true;
            return false;
        });
        if((state==WALK||state==VISIT)&&board.reported(goal.asLong()))returnHome(c,hall,index,now);
        if(state==IDLE){
            if(available.isEmpty()||now<until){c.idle(hall);return IDLE;}
            if(until==0){
                until=now+20+index*30+rng.nextInt(40);
                c.idle(hall);return IDLE;
            }
            if(available.size()>1)available.removeIf(p->p.getBlockPos().equals(last));
            current=available.get(rng.nextInt(available.size()));
            last=current.getBlockPos();
            start(c,WALK,last,now);
        }
        if((state==WALK||state==VISIT)&&current==null)returnHome(c,hall,index,now);
        if(state==HOME&&near(c,goal,1.5)){
            start(c,IDLE,null,now);
            until=now+120+rng.nextInt(201);
            return IDLE;
        }
        if(state==WALK&&near(c,goal,4)&&sees(c,goal)){
            start(c,VISIT,goal,now);
            until=now+70+rng.nextInt(131);
        }
        if(state==VISIT){
            if(now<until){
                if(now%60==0)look(c,goal);
                else if(now%60==30)look(c,goal.offset(rng.nextInt(7)-3,0,rng.nextInt(7)-3));
                return VISIT;
            }
            if(available.size()>1&&rng.nextInt(4)!=0){
                start(c,IDLE,null,now);until=now;
                return IDLE;
            }
            returnHome(c,hall,index,now);
        }
        if(state==RUN&&near(c,goal,2.2)&&sees(c,goal)){
            start(c,INSPECT,goal,now);
            until=now+40;
        }
        if(state==INSPECT){
            look(c,goal);
            if(!near(c,goal,2.2)||!sees(c,goal))start(c,RUN,goal,now);
            else if(now<until)return INSPECT;
            else{
                // Inspection pilot only. Leave the signal and all stacks untouched.
                current.inspected();
                returnHome(c,hall,index,now);
            }
        }
        if(!travel(c,now,budget)&&state!=HOME){
            retry.put(goal,now+600);
            if(busy())board.defer(goal.asLong(),c.getId(),now+200);
            returnHome(c,hall,index,now);
        }
        return state;
    }
    private boolean travel(Courier c,long now,int[] budget){
        var nav=c.getNavigation();
        double distance=c.distanceToSqr(Vec3.atBottomCenterOf(goal));
        if(distance+1<best){best=distance;progressAt=now;}
        if(now-progressAt>240&&state!=HOME)return false;
        if(now<searchAt||budget[0]<=0)return true;
        var path=nav.getPath();
        if(!nav.isDone()&&path!=null&&(path.canReach()||path.getNodeCount()-path.getNextNodeIndex()>6))return true;
        budget[0]--;
        // Ask for a short partial route toward the real destination. Renew before
        // the last nodes, widening for detours if progress has stalled.
        nav.stop();
        int range=now-progressAt>80?40:24;
        var leg=nav.createPath(goal,1,range);
        searchAt=now+20;
        if(leg==null||leg.getNodeCount()<2){searchAt=now+50;return true;}
        for(int i=0;i<leg.getNodeCount();i++){
            if(!((ServerLevel)c.level()).isPositionEntityTicking(leg.getNodePos(i))){
                searchAt=now+60;
                return state==HOME;
            }
        }
        nav.moveTo(leg,state==WALK?.68:1.28);
        return true;
    }
}
