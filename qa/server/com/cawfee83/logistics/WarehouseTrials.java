package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.*;
import net.neoforged.neoforge.gametest.*;

/** Disposable server only. Actual prefabs, entity ticks and stock transfers.
 * Inject signed requests and assigned destinations to isolate fulfillment. */
@GameTestHolder("mad_logistics")
@PrefixGameTestTemplate(false)
public class WarehouseTrials {
    @GameTest(template="order_lab",batch="warehouse_trials",timeoutTicks=190000)
    public static void compare(GameTestHelper helper){new Trials(helper).begin();}
    private static Object access(Object o,String name,Object... set){
        try{
            var f=o.getClass().getDeclaredField(name);
            f.setAccessible(true);
            if(set.length>0)f.set(o,set[0]);
            return f.get(o);
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    static final class Trials {
        final GameTestHelper h;
        final ServerLevel world;
        final MailDirectory directory;
        final int cx,cz;
        final Item[] items={Items.COBBLESTONE,Items.CARROT,Items.BEEF,Items.WHEAT,Items.COD,Items.CHICKEN,Items.OAK_LOG,Items.APPLE};
        final Mailbox.Post[] boxes=new Mailbox.Post[8];
        final int[] received=new int[8];
        final boolean[] stuck=new boolean[4];
        int run,crew,age,queued,idle,stalls,work,failed;
        long start;
        Hall hall;
        Warehouse.Record home,peer;
        boolean interrupted,visited,locked;
        @SuppressWarnings("unchecked")
        Trials(GameTestHelper helper){
            h=helper;world=h.getLevel();directory=MailDirectory.get(world);
            var origin=h.absolutePos(BlockPos.ZERO);
            cx=(origin.getX()>>4)+20;cz=(origin.getZ()>>4)+20;
        }
        void force(boolean on){
            for(int a=-1;a<=(run==29?16:run>=24?2:1);a++)for(int b=-2;b<=1;b++)
                world.setChunkForced(cx+run*4+a,cz+b,on);
        }
        void begin(){
            if(run==30){
                access(directory,"next",0L);
                if(failed!=0)throw new IllegalStateException("MAD_BENCH failed trials "+failed);
                System.out.println("MAD_WAREHOUSE_TRIALS_PASSED");
                h.succeed();return;
            }
            if(run==29)world.noSave=false;
            force(true);
            crew=run>=24?4:1+(run/2)%4;
            var root=new BlockPos((cx+run*4)*16+8,80,cz*16+8);
            hall=new Hall(root,Rotation.NONE).layout(((run+run/8)&1)!=0);
            h.runAfterDelay(10,this::prepare);
        }
        void expectSources(int n){
            if(HallProtection.get(world).sources(world,home).size()!=n)throw new IllegalStateException("network membership "+n);
        }
        void setupPeer(){
            reverse=interrupted=visited=locked=false;
            var other=new Hall(hall.root().east(run==29?240:19),Rotation.NONE).layout(run>=26);
            other.plan().forEach((p,s)->world.setBlock(p,s,2));
            var hook=Crew.hook(other,0);
            if(run!=28)world.setBlock(hook,world.getBlockState(hook).setValue(Logistics.Hook.PACKED,false),2);
            else for(int i=1;i<4;i++){
                var station=Crew.hook(other,i);
                world.setBlock(station,world.getBlockState(station).setValue(Logistics.Hook.PACKED,true),2);
            }
            peer=(Warehouse.Record)world.getBlockEntity(other.controller());
            peer.built=peer.raisedController=peer.raisedStairs=peer.rearRail=true;
            peer.tower=other.tower();
            HallProtection.get(world).index(other,false);
            home.owner=peer.owner=UUID.randomUUID();
            world.setBlock(other.power(),Blocks.REDSTONE_BLOCK.defaultBlockState(),2);
            expectSources(1);
            home.networked=true;expectSources(1);
            peer.networked=true;expectSources(2);
            peer.owner=UUID.randomUUID();expectSources(1);
            peer.owner=home.owner;
            world.setBlock(other.power(),Blocks.AIR.defaultBlockState(),2);expectSources(1);
            world.setBlock(other.power(),Blocks.REDSTONE_BLOCK.defaultBlockState(),2);expectSources(2);
            for(int i=0;i<8;i++){
                var face=other.inward(i);
                var left=face==Direction.EAST?ChestType.LEFT:ChestType.RIGHT;
                var state=Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,face);
                var a=other.chest(i,0);
                world.setBlock(a,state.setValue(ChestBlock.TYPE,left),2);
                world.setBlock(a.south(),state.setValue(ChestBlock.TYPE,left.getOpposite()),2);
                for(int slot=0;slot<(run==28&&i>=4?1:3);slot++)
                    ((ChestBlockEntity)world.getBlockEntity(a)).setItem(slot,new ItemStack(items[i],64));
            }
            peer.setChanged();
        }
        void prepare(){
            var root=hall.root();
            for(int dx=-1;dx<=(run==29?16:run>=24?2:1);dx++)for(int dz=-2;dz<=1;dz++)
                if(!world.isPositionEntityTicking(root.offset(dx*16,0,dz*16))){h.runAfterDelay(5,this::prepare);return;}
            if(world.getGameTime()%10!=1){h.runAfterDelay(1,this::prepare);return;}
            world.setDayTime(500);
            for(int x=-12;x<=(run==29?254:run>=24?32:14);x++)for(int z=-26;z<=17;z++)
                world.setBlock(root.offset(x,-1,z),Blocks.STONE.defaultBlockState(),2);
            hall.plan().forEach((pos,state)->world.setBlock(pos,state,2));
            world.setBlock(hall.power(),Blocks.REDSTONE_BLOCK.defaultBlockState(),2);
            home=(Warehouse.Record)world.getBlockEntity(hall.controller());
            home.raisedController=true;home.raisedStairs=true;home.rearRail=true;
            home.tower=hall.tower();home.built=true;home.setChanged();
            if(run>=24)setupPeer();
            var saved=home.saveWithFullMetadata(world.registryAccess());
            var copy=new Warehouse.Record(hall.controller(),home.getBlockState());
            copy.loadWithComponents(saved,world.registryAccess());
            if(copy.networked!=home.networked||!copy.hall().equals(hall))throw new IllegalStateException("warehouse layout changed across save");
            copy.built=false;copy.planned=hall;
            var preview=copy.saveWithFullMetadata(world.registryAccess());
            copy.planned=null;
            copy.loadWithComponents(preview,world.registryAccess());
            if(!hall.equals(copy.planned))throw new IllegalStateException("preview layout changed across save");
            HallProtection.get(world).index(hall,false);
            for(int i=0;i<4;i++){
                var hook=Crew.hook(hall,i);
                var state=world.getBlockState(hook);
                if(state.getValue(Logistics.Hook.PACKED)!=(i==0))throw new IllegalStateException("starter pack");
                if(i>0&&i<crew)world.setBlock(hook,state.setValue(Logistics.Hook.PACKED,true),2);
            }
            // Disable periodic zone discovery in this isolated batch. The test
            // models an already signed board, not a remote worker population.
            access(directory,"next",Long.MAX_VALUE);
            for(int i=0;i<8;i++){
                var facing=hall.inward(i);
                for(int shelf=0;shelf<4;shelf++){
                    var a=hall.chest(i,shelf);
                    var left=facing==Direction.EAST?ChestType.LEFT:ChestType.RIGHT;
                    var chest=Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,facing);
                    world.setBlock(a,chest.setValue(ChestBlock.TYPE,left),2);
                    world.setBlock(a.south(),chest.setValue(ChestBlock.TYPE,left.getOpposite()),2);
                    if(peer==null||shelf==0||run==28&&i>=4&&shelf<3)((ChestBlockEntity)world.getBlockEntity(a)).setItem(0,new ItemStack(items[i],64));
                }
                var pos=root.offset(-8+7*(i%4),0,-12-10*(i/4));
                var lower=Logistics.MAIL.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.SOUTH);
                world.setBlock(pos,lower,2);
                world.setBlock(pos.above(),lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,DoubleBlockHalf.UPPER),2);
                var box=boxes[i]=(Mailbox.Post)world.getBlockEntity(pos);
                var item=new ItemStack(items[i]);
                box.write(0,new OrderNote("worker_"+i,256,List.of(item),new int[]{1},new int[1]));
                var lead=run==28&&i>=4?peer:home;
                var other=lead==home?peer:home;
                if(!lead.crew.orders.collect(lead,box,0))throw new IllegalStateException("order intake");
                if(other!=null&&other.crew.orders.collect(other,box,0))throw new IllegalStateException("second board stole paper");
            }
            // onLoad joins posts on the next server tick. Seed the live map
            // after that initial assignment pass, before the 10-tick crew loop.
            h.runAfterDelay(3,this::assign);
            home.crew.orders.recordPapers(world,0);
            if(run==28)peer.crew.orders.recordPapers(world,0);
            if(hall.scan(world,new int[8])!=32||Cargo.racks(world,hall).size()!=64)throw new IllegalStateException("storage mismatch");
            Arrays.fill(received,0);Arrays.fill(stuck,false);
            age=idle=queued=work=stalls=0;
            start=System.nanoTime();
            h.runAfterDelay(1,this::sample);
        }
        @SuppressWarnings("unchecked")
        void assign(){
            var assignments=(Map<Long,Long>)access(directory,"claims");
            for(var box:boxes){
                directory.join(box);
                long key=box.getBlockPos().asLong();
                assignments.put(key,key);
            }
            access(directory,"next",Long.MAX_VALUE);
            if(directory.workplaces(home.getBlockPos()).size()!=8)throw new IllegalStateException("assignment fixture");
        }
        @SuppressWarnings("unchecked")
        void checkReservation(){
            var live=(List<SupplyBook.Order>)access(home.crew.orders,"orders");
            for(var order:live){
                var pick=order.pick;
                if(pick==null||!pick.source().equals(peer.getBlockPos()))continue;
                var rival=new SupplyBook.Order(UUID.randomUUID(),order.box,0,0);
                var row=new Sharing.Stock(peer,Cargo.stock(world,peer.hall()));
                int before=row.free(world,order,pick.stack());
                int after=row.free(world,rival,pick.stack());
                if(before-after!=pick.stack().getCount())throw new IllegalStateException("contested stock");
                locked=true;return;
            }
        }
        boolean reverse,absent,restored;
        int dropped=-1;
        boolean unloaded,reloaded;
        void onUnload(net.neoforged.neoforge.event.level.ChunkEvent.Unload e){
            if(peer!=null&&e.getLevel()==world&&e.getChunk().getPos().equals(new net.minecraft.world.level.ChunkPos(peer.getBlockPos())))unloaded=true;
        }
        void onReload(net.neoforged.neoforge.event.level.ChunkEvent.Load e){
            if(unloaded&&peer!=null&&e.getLevel()==world&&e.getChunk().getPos().equals(new net.minecraft.world.level.ChunkPos(peer.getBlockPos())))reloaded=true;
        }
        void cyclePeer(){
            if(!locked||restored)return;
            var pos=peer.getBlockPos();
            if(dropped<0){
                world.noSave=false;
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(this::onUnload);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(this::onReload);
                dropped=age;
                for(int dx=16;dx>=2;dx--)for(int dz=-2;dz<=1;dz++)
                    world.setChunkForced(cx+run*4+dx,cz+dz,false);
                return;
            }
            int ticks=age-dropped;
            if(!absent){
                if(ticks%20==0)world.getChunkSource().tick(()->true,false);
                if(ticks%200==0){
                    world.getChunkSource().save(true);
                    System.out.println("MAD_DROP "+ticks+" "+world.hasChunkAt(pos)+" "+peer.isRemoved()+" "+unloaded+" "+world.getChunkSource().getChunkDebugData(new net.minecraft.world.level.ChunkPos(pos)));
                }
                if(!world.hasChunkAt(pos)&&unloaded){
                    absent=true;dropped=age;
                    expectSources(1);
                    System.out.println("MAD_PEER_UNLOADED "+ticks);
                }
            }else if(ticks<100){
                if(world.hasChunkAt(pos))throw new IllegalStateException("pickup loaded missing warehouse");
            }else{
                if(!world.isPositionEntityTicking(pos)){force(true);return;}
                var fresh=(Warehouse.Record)world.getBlockEntity(pos);
                if(!reloaded||fresh==peer||fresh==null||!fresh.networked)throw new IllegalStateException("missing reloaded warehouse same="+(fresh==peer)+" fresh="+fresh+" enabled="+(fresh!=null&&fresh.networked));
                peer=fresh;restored=true;expectSources(2);
                System.out.println("MAD_PEER_RESTORED "+ticks);
            }
        }
        void sample(){
            age++;
            if(peer!=null&&!locked)checkReservation();
            access(directory,"next",Long.MAX_VALUE);
            if(run==29)cyclePeer();
            if(run==28&&Arrays.stream(peer.crew.workers).anyMatch(c->c!=null&&hall.containsFloor(c.blockPosition())))reverse=true;
            if(age==20&&directory.workplaces(home.getBlockPos()).size()!=8)throw new IllegalStateException("lost assignments");
            int done=0;
            for(int i=0;i<8;i++){
                int count=0;
                for(var stack:boxes[i].in.getItems())if(!stack.isEmpty()){
                    if(!stack.is(items[i]))throw new IllegalStateException("misdelivery");
                    count+=stack.getCount();
                }
                if(count>256)throw new IllegalStateException("duplicate cargo");
                if(count==256){
                    if(received[i]==0)received[i]=age;
                    done++;
                }
            }
            for(int i=0;i<crew;i++){
                var worker=home.crew.workers[i];
                if(worker==null)continue;
                if(peer!=null&&worker.getX()>hall.root().getX()+11){
                    visited=true;
                    if(run==27&&!interrupted){
                        interrupted=true;
                        world.setBlock(peer.hall().power(),Blocks.AIR.defaultBlockState(),2);
                        h.runAfterDelay(120,()->world.setBlock(peer.hall().power(),Blocks.REDSTONE_BLOCK.defaultBlockState(),2));
                    }
                }
                work++;
                if(home.crew.status[i]==3)idle++;
                if(access(worker.patrol,"waitingFor")!=null)queued++;
                boolean now=worker.getNavigation().isStuck();
                if(now&&!stuck[i])stalls++;
                stuck[i]=now;
            }
            if(age%800==0){
                System.out.println("WARE_TRACE "+run+" "+age+" "+done+" "+Arrays.toString(boxes[0].phases)+" "+Arrays.toString(home.crew.status)+" "+
                    Arrays.stream(home.crew.workers).filter(Objects::nonNull).map(w->w.blockPosition().subtract(hall.root()).toShortString()).toList());
            }
            if(done<8&&age<(run==29?18000:5400)){h.runAfterDelay(1,this::sample);return;}
            if(done<8||home.crew.loaded()||Cargo.racks(world,hall).stream().anyMatch(r->!r.chest().isEmpty()))failed++;
            System.out.println("MAD_BENCH "+(hall.tower()?"tower":"hall")+" "+crew+" "+(run/8+1)+" "+done+" "+age+" "+
                Arrays.stream(received).sum()+" "+idle+" "+queued+" "+work+" "+stalls+" "+((System.nanoTime()-start)/1000)+" "+Arrays.toString(received));
            if(peer!=null){
                if(run==28&&(!reverse||peer.crew.loaded())||run==29&&!restored||!locked||!visited||run==27&&!interrupted||!Cargo.stock(world,peer.hall()).isEmpty())failed++;
                System.out.println("MAD_NETWORK "+hall.title()+" from "+peer.hall().title()+" done="+done+" visited="+visited+" reverse="+reverse+" restored="+restored+" locked="+locked+" powerCut="+interrupted);
                peer.crew.clear();peer.built=false;
                HallProtection.get(world).remove(peer.getBlockPos());
                peer=null;
            }
            home.crew.clear();home.built=false;
            HallProtection.get(world).remove(hall.controller());
            for(var b:boxes)directory.release(b.getBlockPos());
            force(false);run++;
            h.runAfterDelay(3,this::begin);
        }
    }
}
