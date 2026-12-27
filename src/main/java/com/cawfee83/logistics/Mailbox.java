package com.cawfee83.logistics;

import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;
import static net.minecraft.world.level.block.state.properties.DoubleBlockHalf.*;
import static com.cawfee83.logistics.Logistics.*;

final class Mailbox extends Block implements EntityBlock {
    private static final BooleanProperty LETTER=BooleanProperty.create("letter");
    private static final VoxelShape POST=Shapes.or(box(5,0,5,11,2,11),box(6,2,6,10,14,10),box(2,14,2,14,16,14));
    private static final VoxelShape BOX=box(0,0,0,16,13,16);
    Mailbox(){
        super(Properties.ofFullCopy(Blocks.SPRUCE_PLANKS).noOcclusion().pushReaction(PushReaction.BLOCK)
            .lightLevel(s->s.getValue(LIT)?10:0));
        registerDefaultState(defaultBlockState().setValue(DOUBLE_BLOCK_HALF,LOWER).setValue(HORIZONTAL_FACING,Direction.NORTH)
            .setValue(LIT,false).setValue(LETTER,false).setValue(OPEN,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
        b.add(DOUBLE_BLOCK_HALF,HORIZONTAL_FACING,LIT,LETTER,OPEN);
    }
    static boolean top(BlockState s){return s.getValue(DOUBLE_BLOCK_HALF)==UPPER;}
    @Override protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext context){return top(s)?BOX:POST;}
    @Override protected BlockState rotate(BlockState s,Rotation r){return s.setValue(HORIZONTAL_FACING,r.rotate(s.getValue(HORIZONTAL_FACING)));}
    @Override protected BlockState mirror(BlockState s,Mirror m){return rotate(s,m.getRotation(s.getValue(HORIZONTAL_FACING)));}
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
        var pos=ctx.getClickedPos();
        var level=ctx.getLevel();
        if(level.isOutsideBuildHeight(pos.above())||!level.getBlockState(pos.above()).isAir())return null;
        var state=defaultBlockState().setValue(HORIZONTAL_FACING,ctx.getHorizontalDirection().getOpposite());
        return state.canSurvive(level,pos)?state:null;
    }
    @Override public void setPlacedBy(Level l,BlockPos p,BlockState s,LivingEntity user,ItemStack stack){
        l.setBlock(p.above(),s.setValue(DOUBLE_BLOCK_HALF,UPPER),UPDATE_ALL);
    }
    @Override protected boolean canSurvive(BlockState s,LevelReader l,BlockPos p){
        var below=l.getBlockState(p.below());
        return top(s)?below.is(this)&&!top(below):below.isFaceSturdy(l,p.below(),Direction.UP);
    }
    @Override protected BlockState updateShape(BlockState s,Direction dir,BlockState adjacent,LevelAccessor l,BlockPos p,BlockPos from){
        if(dir==(top(s)?Direction.DOWN:Direction.UP)&&(!adjacent.is(this)||top(adjacent)==top(s)))return Blocks.AIR.defaultBlockState();
        if(!top(s)&&dir==Direction.DOWN&&!s.canSurvive(l,p))return Blocks.AIR.defaultBlockState();
        return s;
    }
    @Override public BlockState playerWillDestroy(Level l,BlockPos p,BlockState s,Player player){
        if(!l.isClientSide&&player.isCreative()&&top(s)&&l.getBlockState(p.below()).is(this))
            l.setBlock(p.below(),Blocks.AIR.defaultBlockState(),UPDATE_ALL|UPDATE_SUPPRESS_DROPS);
        return super.playerWillDestroy(l,p,s,player);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState s){return top(s)?null:new Post(pos,s);}
    @Override protected void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moving){
        if(!next.is(this)&&!top(s)&&!l.isClientSide&&l.getBlockEntity(p) instanceof Post post){
            if(l instanceof ServerLevel server)MailDirectory.get(server).release(p);
            Containers.dropContents(l,p,post.out);
            Containers.dropContents(l,p,post.in);
        }
        super.onRemove(s,l,p,next,moving);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player player,BlockHitResult hit){
        var pos=top(s)?p.below():p;
        if(player instanceof ServerPlayer sp&&l.mayInteract(sp,pos)&&!sp.isSpectator()&&l.getBlockEntity(pos) instanceof Post post){
            sp.openMenu(new SimpleMenuProvider((id,inv,u)->new MailMenu(id,inv,post),getName()));
        }
        return InteractionResult.SUCCESS;
    }
    private static Vec3 wick(BlockPos p,BlockState s){
        var side=s.getValue(HORIZONTAL_FACING).getClockWise();
        return Vec3.atBottomCenterOf(p).add(side.getStepX()*.4375,.69,side.getStepZ()*.4375);
    }
    @Override public void animateTick(BlockState s,Level l,BlockPos p,RandomSource rng){
        if(!top(s)||!s.getValue(LIT))return;
        var v=wick(p,s);
        l.addParticle(ParticleTypes.SOUL_FIRE_FLAME,v.x,v.y,v.z,0,0,0);
        if(rng.nextBoolean())l.addParticle(ParticleTypes.SMOKE,v.x,v.y,v.z,0,0,0);
    }
    static final class Post extends BlockEntity {
        final SimpleContainer out=new SimpleContainer(MailMenu.OUT),in=new SimpleContainer(MailSignal.SLOTS);
        // Single-item markers keep the legacy signal and save layout. Never expose them to extraction or drops.
        final SimpleContainer requests=new SimpleContainer(MailSignal.REQUESTS);
        private int readers;
        final SeedRoute seeds=new SeedRoute();
        final MailboxLine line=new MailboxLine();
        final boolean[] drafting=new boolean[MailSignal.REQUESTS];
        // Suppress repeat tiny shopping trips, including across a save/reload.
        private final java.util.Map<String,Long> refillAfter=new java.util.HashMap<>();
        final RefillHistory history=new RefillHistory();
        void delivered(OrderNote note,long now){
            if(!note.key.isBlank())refillAfter.put(note.key,now+BatchPolicy.WAIT);
        }
        boolean defer(OrderNote note){
            return note!=null&&note.smallRefill()&&level!=null
                &&level.getGameTime()<refillAfter.getOrDefault(note.key,0L);
        }
        boolean ready(int i){return !drafting[i]&&tickets[i]==null&&notes[i]!=null;}
        final OrderNote[] notes=new OrderNote[MailSignal.REQUESTS];
        final java.util.UUID[] tickets=new java.util.UUID[MailSignal.REQUESTS];
        final BlockPos[] owner=new BlockPos[MailSignal.REQUESTS];
        final int[] phases=new int[MailSignal.REQUESTS];
        void phase(int slot,int value){
            if(phases[slot]!=value){phases[slot]=value;setChanged();}
        }
        boolean pending(){
            if(!out.isEmpty()){
                if(level==null||!seeds.claimed(level.getGameTime()))return true;
                for(var s:out.getItems())if(!s.isEmpty()&&!seeds.matches(s))return true;
            }
            return hasMail();
        }
        boolean hasMail(){
            for(int i=0;i<tickets.length;i++)if(ready(i))return true;
            return false;
        }
        void edit(int slot,ItemStack sample){
            write(slot,sample.isEmpty()?null:OrderNote.plain(sample));
        }
        void write(int slot,OrderNote note){
            drafting[slot]=false;notes[slot]=note;
            tickets[slot]=null;owner[slot]=null;phases[slot]=0;
            requests.setItem(slot,note==null?ItemStack.EMPTY:note.options.getFirst().copy());
            setChanged();
        }
        private Long workplace;
        void bindOrders(Long next){
            if(next==null||next.equals(workplace))return;
            if(workplace!=null){
                // Accepted orders belong to the original workplace, not its replacement.
                for(int i=0;i<tickets.length;i++)if(notes[i]!=null&&!notes[i].key.isEmpty())edit(i,ItemStack.EMPTY);
            }
            refillAfter.clear();history.clear();
            workplace=next;
            setChanged();
        }
        void validateOrders(ServerLevel server){
            for(int i=0;i<tickets.length;i++){
                if(tickets[i]==null||!server.hasChunkAt(owner[i]))continue;
                if(!(server.getBlockEntity(owner[i]) instanceof Warehouse.Record hall)
                    ||!hall.built||!hall.crew.orders.contains(tickets[i]))write(i,notes[i]);
            }
        }
        Post(BlockPos p,BlockState s){
            super(MAIL_DATA.get(),p,s);
            for(var box:new SimpleContainer[]{out,in,requests})box.addListener(c->{setChanged();refresh();});
        }
        String assignment="Checking nearby zones…";
        @Override public void onLoad(){
            super.onLoad();refresh();
            if(level instanceof ServerLevel server)MailDirectory.get(server).join(this);
        }
        void open(boolean opening){readers=Math.max(0,readers+(opening?1:-1));if(readers==0)java.util.Arrays.fill(drafting,false);refresh();}
        void refresh(){
            if(!(level instanceof ServerLevel server)||isRemoved()||!server.getBlockState(worldPosition).is(MAIL.get()))return;
            var p=worldPosition.above();
            var s=server.getBlockState(p);
            if(!s.is(MAIL.get())||!top(s))return;
            var next=s.setValue(LIT,pending())
                .setValue(LETTER,MailSignal.letter(!in.isEmpty())).setValue(OPEN,readers>0);
            if(!next.getValue(LIT)){
                MailDirectory.get(server).reports.clear(worldPosition.asLong());
            }
            if(next==s)return;
            server.setBlock(p,next,UPDATE_ALL);
            if(s.getValue(LIT)&&!next.getValue(LIT)){
                var v=wick(p,s);
                server.sendParticles(ParticleTypes.SMOKE,v.x,v.y,v.z,6,.045,.045,.045,.018);
            }
        }
        @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider r){
            super.saveAdditional(tag,r);
            CompoundTag times=new CompoundTag();
            refillAfter.forEach(times::putLong);
            tag.put("SmallRefills",times);
            if(workplace!=null)tag.putLong("OrderSite",workplace);
            for(int i=0;i<tickets.length;i++)if(tickets[i]!=null){
                tag.putUUID("Order"+i,tickets[i]);
                tag.putLong("Warehouse"+i,owner[i].asLong());
                tag.putInt("Phase"+i,phases[i]);
            }
            for(int i=0;i<notes.length;i++)if(notes[i]!=null)tag.put("Note"+i,notes[i].save(r));
            tag.put("Outgoing",ContainerHelper.saveAllItems(new CompoundTag(),out.getItems(),r));
            tag.put("Incoming",ContainerHelper.saveAllItems(new CompoundTag(),in.getItems(),r));
            tag.put("Requests",ContainerHelper.saveAllItems(new CompoundTag(),requests.getItems(),r));
        }
        @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider r){
            super.loadAdditional(tag,r);
            refillAfter.clear();history.clear();
            var times=tag.getCompound("SmallRefills");
            for(String key:times.getAllKeys())refillAfter.put(key,times.getLong(key));
            workplace=tag.contains("OrderSite")?tag.getLong("OrderSite"):null;
            for(int i=0;i<tickets.length;i++){
                tickets[i]=tag.hasUUID("Order"+i)?tag.getUUID("Order"+i):null;
                owner[i]=tickets[i]==null?null:BlockPos.of(tag.getLong("Warehouse"+i));
                phases[i]=tickets[i]==null?0:Math.clamp(tag.getInt("Phase"+i),1,6);
            }
            read(tag,"Outgoing",out,r);read(tag,"Incoming",in,r);read(tag,"Requests",requests,r);
            for(int i=0;i<notes.length;i++){
                var sample=requests.getItem(i);
                notes[i]=OrderNote.load(tag.getCompound("Note"+i),r);
                if(notes[i]==null&&!sample.isEmpty()){
                    // Old papers stored only the still-owed stack, without conversion rates.
                    notes[i]=OrderNote.plain(sample);
                    if(tag.contains("WorkerSlot")&&tag.getInt("WorkerSlot")==i)
                        notes[i]=new OrderNote("legacy",sample.getCount(),java.util.List.of(sample),new int[]{1},new int[]{0});
                }
                if(notes[i]==null){tickets[i]=null;owner[i]=null;phases[i]=0;}
                else requests.getItems().set(i,notes[i].options.getFirst().copy());
            }
        }
        private static void read(CompoundTag tag,String key,SimpleContainer box,HolderLookup.Provider r){
            box.getItems().clear();
            ContainerHelper.loadAllItems(tag.getCompound(key),box.getItems(),r);
        }
    }
}
