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
    @GameTest(template="order_lab",batch="warehouse_trials",timeoutTicks=155000)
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
        Warehouse.Record home;
        @SuppressWarnings("unchecked")
        Trials(GameTestHelper helper){
            h=helper;world=h.getLevel();directory=MailDirectory.get(world);
            var origin=h.absolutePos(BlockPos.ZERO);
            cx=(origin.getX()>>4)+20;cz=(origin.getZ()>>4)+20;
        }
        void force(boolean on){
            for(int a=-1;a<=1;a++)for(int b=-2;b<=1;b++)
                world.setChunkForced(cx+run*4+a,cz+b,on);
        }
        void begin(){
            if(run==24){
                access(directory,"next",0L);
                if(failed!=0)throw new IllegalStateException("MAD_BENCH failed trials "+failed);
                System.out.println("MAD_WAREHOUSE_TRIALS_PASSED");
                h.succeed();return;
            }
            force(true);
            crew=1+(run/2)%4;
            var root=new BlockPos((cx+run*4)*16+8,80,cz*16+8);
            hall=new Hall(root,Rotation.NONE).layout(((run+run/8)&1)!=0);
            h.runAfterDelay(10,this::prepare);
        }
        void prepare(){
            var root=hall.root();
            for(int dx=-1;dx<=1;dx++)for(int dz=-2;dz<=1;dz++)
                if(!world.isPositionEntityTicking(root.offset(dx*16,0,dz*16))){h.runAfterDelay(5,this::prepare);return;}
            if(world.getGameTime()%10!=1){h.runAfterDelay(1,this::prepare);return;}
            world.setDayTime(500);
            for(int x=-12;x<=14;x++)for(int z=-26;z<=17;z++)
                world.setBlock(root.offset(x,-1,z),Blocks.STONE.defaultBlockState(),2);
            hall.plan().forEach((pos,state)->world.setBlock(pos,state,2));
            world.setBlock(hall.power(),Blocks.REDSTONE_BLOCK.defaultBlockState(),2);
            home=(Warehouse.Record)world.getBlockEntity(hall.controller());
            home.raisedController=true;home.raisedStairs=true;home.rearRail=true;
            home.tower=hall.tower();home.built=true;home.setChanged();
            var saved=home.saveWithFullMetadata(world.registryAccess());
            var copy=new Warehouse.Record(hall.controller(),home.getBlockState());
            copy.loadWithComponents(saved,world.registryAccess());
            if(!copy.hall().equals(hall))throw new IllegalStateException("warehouse layout changed across save");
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
                    ((ChestBlockEntity)world.getBlockEntity(a)).setItem(0,new ItemStack(items[i],64));
                }
                var pos=root.offset(-8+7*(i%4),0,-12-10*(i/4));
                var lower=Logistics.MAIL.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.SOUTH);
                world.setBlock(pos,lower,2);
                world.setBlock(pos.above(),lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,DoubleBlockHalf.UPPER),2);
                var box=boxes[i]=(Mailbox.Post)world.getBlockEntity(pos);
                var item=new ItemStack(items[i]);
                box.write(0,new OrderNote("worker_"+i,256,List.of(item),new int[]{1},new int[1]));
                if(!home.crew.orders.collect(home,box,0))throw new IllegalStateException("order intake");
            }
            // onLoad joins posts on the next server tick. Seed the live map
            // after that initial assignment pass, before the 10-tick crew loop.
            h.runAfterDelay(3,this::assign);
            home.crew.orders.recordPapers(world,0);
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
        void sample(){
            age++;
            access(directory,"next",Long.MAX_VALUE);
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
            if(done<8&&age<5400){h.runAfterDelay(1,this::sample);return;}
            if(done<8||home.crew.loaded()||Cargo.racks(world,hall).stream().anyMatch(r->!r.chest().isEmpty()))failed++;
            System.out.println("MAD_BENCH "+(hall.tower()?"tower":"hall")+" "+crew+" "+(run/8+1)+" "+done+" "+age+" "+
                Arrays.stream(received).sum()+" "+idle+" "+queued+" "+work+" "+stalls+" "+((System.nanoTime()-start)/1000)+" "+Arrays.toString(received));
            home.crew.clear();home.built=false;
            HallProtection.get(world).remove(hall.controller());
            for(var b:boxes)directory.release(b.getBlockPos());
            force(false);run++;
            h.runAfterDelay(3,this::begin);
        }
    }
}
