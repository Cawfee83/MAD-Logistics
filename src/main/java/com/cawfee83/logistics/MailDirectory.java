package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Per dimension. Keep claims through chunk unloads, never load terrain to find a site. */
final class MailDirectory extends SavedData {
    private static final Factory<MailDirectory> FACTORY=new Factory<>(MailDirectory::new,MailDirectory::load);
    private Map<Long,Long> claims=new HashMap<>();
    // Transient reverse index. Only store positions, never unloaded entities.
    private final Map<Long,Long> byWorker=new HashMap<>();
    private void reindex(){
        byWorker.clear();
        claims.forEach((box,worker)->byWorker.put(worker,box));
    }
    private final Map<Long,Mailbox.Post> active=new LinkedHashMap<>();
    final Sightings reports=new Sightings();
    private List<BlockPos> controllers=List.of();
    List<BlockPos> patrolCenters(ServerLevel level,BlockPos home){
        if(active.isEmpty())return List.of();
        return controllers.stream().filter(pos->Sightings.inRange(home.distSqr(pos))
            &&level.isPositionEntityTicking(pos)).toList();
    }
    List<Mailbox.Post> workplaces(BlockPos home){
        var list=new ArrayList<Mailbox.Post>();
        for(var post:active.values()){
            var pos=post.getBlockPos();
            if(!post.isRemoved()&&claims.containsKey(pos.asLong())&&Sightings.inRange(home.distSqr(pos))
                    &&post.getLevel().hasChunkAt(pos)&&post.getLevel().hasChunkAt(BlockPos.of(claims.get(pos.asLong()))))
                list.add(post);
        }
        return list;
    }
    Mailbox.Post assigned(BlockPos worker){
        var box=byWorker.get(worker.asLong());
        var post=box==null?null:active.get(box);
        return post!=null&&!post.isRemoved()&&post.getLevel().hasChunkAt(post.getBlockPos())
            &&post.getLevel().getBlockEntity(post.getBlockPos())==post?post:null;
    }
    private long next;
    private boolean warned;
    static MailDirectory get(ServerLevel level){
        return level.getDataStorage().computeIfAbsent(FACTORY,"mad_logistics_mail");
    }
    private static MailDirectory load(CompoundTag tag,HolderLookup.Provider provider){
        var d=new MailDirectory();
        long[] rows=tag.getLongArray("Claims");
        Set<Long> used=new HashSet<>();
        for(int i=0;i+1<rows.length;i+=2)if(used.add(rows[i+1]))d.claims.put(rows[i],rows[i+1]);
        d.reindex();return d;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
        long[] rows=new long[claims.size()*2];int i=0;
        for(var pair:claims.entrySet()){rows[i++]=pair.getKey();rows[i++]=pair.getValue();}
        tag.putLongArray("Claims",rows);return tag;
    }
    void join(Mailbox.Post post){active.put(post.getBlockPos().asLong(),post);next=0;}
    void release(BlockPos pos){
        active.remove(pos.asLong());reports.clear(pos.asLong());reports.coverage.forget(pos.asLong());
        var owner=claims.remove(pos.asLong());
        if(owner!=null){byWorker.remove(owner);setDirty();}
        next=0;
    }
    static void tick(LevelTickEvent.Post event){
        if(event.getLevel() instanceof ServerLevel level)get(level).update(level);
    }
    private void update(ServerLevel level){
        long now=level.getGameTime();
        if(active.isEmpty()||now<next)return;
        next=now+40;
        active.values().removeIf(p->p.isRemoved()||!level.hasChunkAt(p.getBlockPos())||level.getBlockEntity(p.getBlockPos())!=p);
        if(active.isEmpty())return;
        var sites=new ArrayList<FarmSites.Site>();
        var visited=new HashSet<Long>();
        try{
            // A 65-wide work zone can start 32 blocks from its controller.
            // Visit each loaded chunk's existing block entity index at most once per pass.
            for(var post:active.values()){
                int cx=post.getBlockPos().getX()>>4,cz=post.getBlockPos().getZ()>>4;
                for(int x=cx-6;x<=cx+6;x++)for(int z=cz-6;z<=cz+6;z++){
                    if(!visited.add(net.minecraft.world.level.ChunkPos.asLong(x,z)))continue;
                    var chunk=level.getChunkSource().getChunkNow(x,z);
                    if(chunk==null)continue;
                    for(var be:List.copyOf(chunk.getBlockEntities().values())){
                        if(be.isRemoved()||!FarmSites.controller(be))continue;
                        var site=FarmSites.read(be);
                        if(site!=null)sites.add(site);
                    }
                }
            }
            controllers=sites.stream().map(FarmSites.Site::pos).toList();
            var choices=new HashMap<Long,List<MailClaims.Option>>();
            for(var entry:active.entrySet()){
                long key=entry.getKey();var post=entry.getValue();
                post.validateOrders(level);
                Long owner=claims.get(key);
                if(owner!=null&&!level.hasChunkAt(BlockPos.of(owner))){
                    post.assignment="Assigned • Controller unloaded";continue;
                }
                var options=new ArrayList<MailClaims.Option>();
                for(var site:sites)if(site.covers(post.getBlockPos()))
                    options.add(new MailClaims.Option(site.pos().asLong(),site.pos().distSqr(post.getBlockPos()),site.label()));
                choices.put(key,options);
            }
            if(claims.keySet().removeIf(key->{
                BlockPos pos=BlockPos.of(key);
                return level.hasChunkAt(pos)&&!(level.getBlockEntity(pos) instanceof Mailbox.Post);
            })){reindex();setDirty();}
            var result=MailClaims.resolve(claims,choices);
            if(!result.equals(claims)){
                result.forEach((box,worker)->{
                    if(!Objects.equals(worker,claims.get(box)))reports.coverage.forget(box);
                });
                claims=result;reindex();setDirty();
            }
            reports.coverage.retain(claims.keySet());
            choices.forEach((key,options)->{
                var post=active.get(key);
                post.bindOrders(claims.get(key));
                post.assignment=options.isEmpty()?"Outside loaded Home and Work Zones":"All nearby controllers have mailboxes";
                for(var option:options)if(Objects.equals(claims.get(key),option.site()))
                    post.assignment="Assigned to • "+option.label();
            });
        }catch(ReflectiveOperationException|RuntimeException ex){
            if(!warned)System.getLogger(Logistics.ID).log(System.Logger.Level.WARNING,"Mailbox zone lookup failed",ex);
            warned=true;
            active.values().forEach(p->p.assignment="Unable to read worker zones");
        }
    }
}
