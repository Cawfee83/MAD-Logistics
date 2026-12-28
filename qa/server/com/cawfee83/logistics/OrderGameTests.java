package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("mad_logistics")
@PrefixGameTestTemplate(false)
public class OrderGameTests {
    private static void require(boolean ok,String message){
        if(!ok)throw new IllegalStateException(message);
    }

    @GameTest(template="order_lab",timeoutTicks=200)
    public static void envelopeSnow(GameTestHelper helper){
        var level=helper.getLevel();
        var post=helper.absolutePos(new BlockPos(5,1,5));
        for(var side:Direction.Plane.HORIZONTAL){
            level.setBlock(post,Logistics.MAIL.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,side),2);
            var front=post.relative(side);
            level.setBlock(front.below(),Blocks.STONE.defaultBlockState(),2);
            for(int layers=1;layers<=8;layers++){
                var snow=Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS,layers);
                level.setBlock(front,snow,2);
                var shape=snow.getCollisionShape(level,front);
                double height=shape.isEmpty()?0:shape.max(Direction.Axis.Y);
                var access=com.cawfee83.mad_core.navigation.MailboxAccess.front(level,post);
                require(access!=null&&access.getX()==front.getX()&&access.getZ()==front.getZ()
                    &&Math.abs(access.getY()-front.getY()-height)<=.55,"Snow stance "+side+" layers="+layers);
                level.setBlock(front.above(),Blocks.STONE.defaultBlockState(),2);
                require(com.cawfee83.mad_core.navigation.MailboxAccess.front(level,post)==null,"blocked headroom");
                level.setBlock(front.above(),Blocks.AIR.defaultBlockState(),2);
            }
            level.setBlock(front,Blocks.WATER.defaultBlockState(),2);
            require(com.cawfee83.mad_core.navigation.MailboxAccess.front(level,post)==null,"flooded stance");
        }
        System.out.println("MAD_QA_MAILBOX_SNOW_PASSED");
        helper.succeed();
    }

    @GameTest(template="order_lab",timeoutTicks=200)
    public static void mixedSupplier(GameTestHelper helper){
        runClaims(helper,true);
    }

    private static void partialCycle(Warehouse.Record hall,Mailbox.Post box,net.minecraft.server.level.ServerLevel level){
        var book=hall.crew.orders;
        book.retire(0);book.retire(1);
        var note=box.notes[0];
        var meat=note.lines.getFirst();
        // Inject a completed partial drop. No NPC travel is simulated.
        for(var item:List.of(Items.BEEF,Items.CHICKEN)){
            var stack=new ItemStack(item,16);
            note.apply(stack,16);
            box.in.setItem(item==Items.BEEF?0:1,stack);
        }
        box.delivered(note,level.getGameTime());
        require(meat.remaining==32,"mixed partial credit");
        for(int used:new int[]{0,16,32}){
            if(used>0)box.in.setItem(used/16-1,ItemStack.EMPTY);
            var follow=new WorkerMail.Papers(box,"guardian_food");
            follow.allocate(new OrderNote("guardian_food",64,meat.options,meat.value,meat.keep),
                new OrderReview(box.in.getItems()),false,true);
            if(used<32)require(!follow.submit(true),"premature repeat order");
            else require(follow.submit(true)&&box.notes[1].remaining==32,"expected separate half stack");
        }
        require(book.collect(hall,box,1),"missing repeat pickup");
        require(meat.remaining==32,"remote growth before signing");
        book.recordPapers(level,1);
        require(meat.remaining==64&&box.notes[1]==null,"follow-up failed to merge");
        require(note.lines.get(1).remaining==64&&note.lines.get(2).remaining==1,"unrelated demand changed");
        System.out.println("MAD_QA_MIXED_PARTIAL_PASSED");
    }

    @GameTest(template="order_lab",timeoutTicks=200)
    public static void parallelClaims(GameTestHelper helper){
        runClaims(helper,false);
    }
    private static void runClaims(GameTestHelper helper,boolean mixed){
        var level=helper.getLevel();
        var root=helper.absolutePos(new BlockPos(5,1,2));
        var dest=root.offset(2,0,1);
        level.setBlock(root,Logistics.CONTROL.get().defaultBlockState(),2);
        level.setBlock(dest,Logistics.MAIL.get().defaultBlockState(),2);
        var hall=(Warehouse.Record)level.getBlockEntity(root);
        var mailbox=(Mailbox.Post)level.getBlockEntity(dest);
        require(hall!=null&&mailbox!=null,"test block entities missing");
        var a=hall.hall().at(1,0,Hall.bay(0));
        var chest=Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.EAST);
        for(int z=0;z<2;z++){
            var pos=a.south(z);
            level.setBlock(pos.west(),Logistics.RACK.get().defaultBlockState(),2);
            level.setBlock(pos,chest.setValue(ChestBlock.TYPE,z==0?ChestType.LEFT:ChestType.RIGHT),2);
        }
        var rack=(ChestBlockEntity)level.getBlockEntity(a);
        rack.setItem(0,new ItemStack(Items.BEEF,32));
        rack.setItem(1,new ItemStack(Items.CHICKEN,32));
        rack.setItem(2,new ItemStack(Items.COD,64));
        rack.setItem(3,new ItemStack(Items.BUCKET));
        require(Cargo.racks(level,hall.hall()).size()==2,"double chest not recognized");
        var coopPos=dest.south(2);
        level.setBlock(coopPos,Logistics.MAIL.get().defaultBlockState(),2);
        var coop=(Mailbox.Post)level.getBlockEntity(coopPos);
        if(mixed){
            rack.setItem(0,new ItemStack(Items.BEEF,16));
            rack.setItem(1,ItemStack.EMPTY);
            coop.seeds.advertise(coopPos.west(),Map.of(Items.CHICKEN,16),level.getGameTime());
        }
        var papers=new WorkerMail.Papers(mailbox,"guardian_food");
        var inbox=new OrderReview(mailbox.in.getItems());
        for(var row:List.of(List.of(Items.BEEF,Items.CHICKEN),List.of(Items.COD,Items.SALMON),List.of(Items.BUCKET))){
            var values=new int[row.size()];
            Arrays.fill(values,1);
            papers.allocate(new OrderNote("guardian_food",row.size()==1?1:64,
                row.stream().map(ItemStack::new).toList(),values,new int[row.size()]),inbox,false,true);
        }
        require(papers.submit(true),"could not post list");
        var book=hall.crew.orders;
        require(book.collect(hall,mailbox,0),"no paper collected");
        book.recordPapers(level,0);
        var note=mailbox.notes[0];
        var now=level.getGameTime();
        var sites=List.of(mailbox,coop);
        require(level.isPositionEntityTicking(dest),"mailbox chunk must tick");
        var first=book.claim(hall,level,0,sites,now,false);
        var second=book.claim(hall,level,1,sites,now,false);
        require(first!=null&&second!=null,"two different lines must dispatch");
        require(first.id.equals(note.lines.get(0).claim)&&second.id.equals(note.lines.get(1).claim),"unexpected line owners");
        require(first.paper.equals(second.paper)&&first.runner==0&&second.runner==1,"shared paper lost");
        if(mixed){
            require(coop.seeds.owns(first.id,now)&&first.expected==16,"coop share missing");
            require(Cargo.count(first.held,new ItemStack(Items.BEEF))==16,"rack share missing");
            partialCycle(hall,mailbox,level);
            helper.succeed();
            return;
        }
        require(book.claim(hall,level,0,sites,now,true)!=null,"missing bucket");
        require(book.claim(hall,level,1,sites,now,true)==null,"duplicate line claimed");
        require(mailbox.notes[1]==null&&note.lines.size()==3,"split used a mailbox slot");
        require(note.remaining==64&&note.lines.get(1).remaining==64,"claim credited undelivered goods");
        book.retire(0);
        require(second.runner==1,"retirement released sibling");
        var replacement=book.claim(hall,level,0,sites,now+100,false);
        require(replacement!=null&&replacement.id.equals(first.id),"released line not recovered");
        System.out.println("MAD_QA_PARALLEL_CLAIMS_PASSED");
        helper.succeed();
    }
}
