package com.cawfee83.logistics;
import com.cawfee83.mad_core.construction.PrefabTerrain;

import java.util.*;
import net.minecraft.world.entity.decoration.ItemFrame;
import com.cawfee83.mad_core.construction.ConstructionKit;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import static com.cawfee83.logistics.Logistics.*;
import static net.minecraft.world.level.block.Blocks.*;

final class Warehouse extends Block implements EntityBlock {
    Warehouse(){
        super(Properties.ofFullCopy(IRON_BLOCK).pushReaction(PushReaction.BLOCK).strength(3.5F,3600000).noLootTable()
            .lightLevel(s->s.getValue(BlockStateProperties.LIT)?7:0));
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.LIT,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(BlockStateProperties.LIT);}
    static BlockState powered(Level l,BlockPos p){
        return powerState(l.getBlockState(p.below()));
    }
    static BlockState powerState(BlockState below){
        return CONTROL.get().defaultBlockState().setValue(BlockStateProperties.LIT,below.is(REDSTONE_BLOCK));
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){return powered(ctx.getLevel(),ctx.getClickedPos());}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> type){
        if(l.isClientSide)return null;
        return (world,p,state,be)->{
            if(world.getGameTime()%5==0){
                if(be instanceof Record home&&home.built&&world instanceof ServerLevel server){
                    if(world.getGameTime()%10==0)home.crew.tick(home,server);
                    home.crew.visits.tick(server,false);
                    if(world.getGameTime()%20==0)RequestBoard.refresh(server,home);
                }
                var desired=powered(world,p);
                if(desired!=state)world.setBlock(p,desired,Block.UPDATE_CLIENTS);
            }
        };
    }
    @Override protected void onRemove(BlockState s,Level level,BlockPos pos,BlockState next,boolean moving){
        if(!next.is(this)&&level instanceof ServerLevel server&&level.getBlockEntity(pos) instanceof Record home){
            for(var cargo:home.crew.cargo)Containers.dropContents(server,pos,cargo.pack);
            if(home.upgrades>0)popResource(server,pos,new ItemStack(speedItem(),home.upgrades));
        }
        super.onRemove(s,level,pos,next,moving);
    }
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Record(p,s);}
    static Item speedItem(){return com.cawfee83.mad_core.MadCore.SPEED_UPGRADE.get();}
    static double rate(int count){return com.cawfee83.mad_core.MadCore.workMultiplier(count);}
    static double travel(int count){return Math.min(1.5,1+(rate(count)-1)*.25);}
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level l,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
        if(!stack.is(speedItem()))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(l instanceof ServerLevel server){
            if(!(server.getBlockEntity(pos) instanceof Record home)||!home.canUpgrade(p))return ItemInteractionResult.FAIL;
            if(home.upgrades<4){
                home.upgrades++;stack.consume(1,p);home.setChanged();
            }
            p.displayClientMessage(Component.literal("MAD Speed Upgrades: "+home.upgrades+"/4"),true);
        }
        return ItemInteractionResult.SUCCESS;
    }
    static final class Record extends BlockEntity {
        int upgrades;
        boolean canUpgrade(Player p){
            return built&&!isRemoved()&&allowed(p)&&p.mayBuild()&&!p.isSpectator()&&p.level()==level
                &&level.getBlockEntity(worldPosition)==this&&level.mayInteract(p,worldPosition);
        }
        void removeUpgrade(Player p){
            if(!canUpgrade(p)||upgrades==0)return;
            upgrades--;setChanged();
            if(!p.getAbilities().instabuild){
                var item=new ItemStack(speedItem());
                if(!p.getInventory().add(item))p.drop(item,false);
            }
        }
        final Crew crew=new Crew();
        @Override public void setRemoved(){
            if(level instanceof ServerLevel server)crew.visits.tick(server,true);
            crew.clear();
            super.setRemoved();
        }
        ConstructionKit kit=new ConstructionKit(HallConstruction.HALL);
        Hall planned;
        boolean refund;
        int revision;
        boolean allowed(Player p){return owner==null||owner.equals(p.getUUID())||p.hasPermissions(2);}
        @Override public void onLoad(){
            super.onLoad();
            if(built&&level instanceof ServerLevel server)HallProtection.get(server).index(hall(),!raisedStairs);
        }
        ListTag original=new ListTag();
        int facing;
        BlockPos origin;
        int initialRotation;
        Hall initial(){return new Hall(origin==null?worldPosition:origin,origin==null?hall().rotation():Rotation.values()[initialRotation]);}
        UUID owner;
        long until;
        final Sharing sharing=new Sharing();
        boolean networked;
        boolean tower,built,raisedStairs,raisedController,rearRail;
        Record(BlockPos p,BlockState s){super(DATA.get(),p,s);}
        Hall hall(){return new Hall(raisedController?worldPosition.below():worldPosition,Rotation.values()[facing],raisedController,rearRail,tower);}
        @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider r){
            super.saveAdditional(tag,r);
            crew.save(tag,r);tag.putInt("SpeedUpgrades",upgrades);
            tag.putBoolean("Networked",networked);tag.put("Ground",original);tag.putInt("Rotation",facing);tag.putBoolean("Built",built);tag.putBoolean("Tower",tower);tag.putBoolean("RaisedStairs",raisedStairs);tag.putBoolean("RaisedController",raisedController);tag.putBoolean("RearRail",rearRail);
            if(built&&origin!=null){tag.putLong("Origin",origin.asLong());tag.putInt("InitialRotation",initialRotation);}
            if(planned!=null){
                tag.putLong("HallSite",planned.root().asLong());
                tag.putBoolean("PlannedTower",planned.tower());
                tag.putInt("HallTurn",planned.rotation().ordinal());
            }
            if(refund)tag.putBoolean("HallRefund",true);
            if(!kit.empty())tag.put("HallKit",kit.save(r));
            if(owner!=null)tag.putUUID("Builder",owner);
        }
        @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider r){
            super.loadAdditional(tag,r);
            crew.load(tag,r);upgrades=Math.clamp(tag.getInt("SpeedUpgrades"),0,4);
            original=tag.getList("Ground",Tag.TAG_COMPOUND);
            networked=tag.getBoolean("Networked");
            facing=tag.getInt("Rotation")&3;built=tag.getBoolean("Built");tower=tag.getBoolean("Tower");raisedStairs=tag.getBoolean("RaisedStairs");raisedController=tag.getBoolean("RaisedController");rearRail=tag.getBoolean("RearRail");until=tag.getLong("Preview");
            origin=tag.contains("Origin")?BlockPos.of(tag.getLong("Origin")):null;
            initialRotation=tag.getInt("InitialRotation")&3;
            planned=!built&&tag.contains("HallSite")?new Hall(BlockPos.of(tag.getLong("HallSite")),Rotation.values()[tag.getInt("HallTurn")&3]).layout(tag.getBoolean("PlannedTower")):null;
            kit.load(tag.getList("HallKit",Tag.TAG_COMPOUND),r);
            refund=!built&&planned==null&&(!kit.empty()||tag.getBoolean("HallRefund"));
            owner=tag.hasUUID("Builder")?tag.getUUID("Builder"):null;
        }
        @Override public CompoundTag getUpdateTag(HolderLookup.Provider r){
            var tag=new CompoundTag();tag.putInt("Rotation",facing);tag.putBoolean("Built",built);tag.putBoolean("Tower",tower);tag.putBoolean("RaisedStairs",raisedStairs);tag.putBoolean("RaisedController",raisedController);tag.putBoolean("RearRail",rearRail);tag.putLong("Preview",until);return tag;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
        void sync(){setChanged();level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);}
    }
    static boolean clear(Level level,BlockPos p,BlockState s,int dy){
        // Dry excavation extends through the cellar. Only the surface can contain water.
        return (dy==-1||s.getFluidState().isEmpty())&&PrefabTerrain.terrain(level,p,s,dy<0)>=0;
    }
    static String dismantleIssue(BlockState current,BlockState expected){
        // Missing parts have nothing to harvest. Still reject replacements and player storage.
        if(current.isAir())return null;
        if(expected.getBlock() instanceof RequestBoard&&RequestBoard.oldPost(current))return null;
        if(current.is(CHEST))return "Remove your chests before dismantling";
        if(expected.is(STAND.get())&&current.is(STAND.get())&&current.getValue(Logistics.Hook.PACKED)&&!expected.getValue(Logistics.Hook.PACKED))
            return "Remove extra backpacks first";
        if(expected.is(STAND.get())&&current.is(STAND.get())&&expected.getValue(Logistics.Hook.PACKED)&&!current.getValue(Logistics.Hook.PACKED))
            return "Return the starter backpack to its hook";
        if(current.is(CYAN_BED)&&current.getValue(BedBlock.OCCUPIED))return "Bed occupied";
        if(current.getBlock()!=expected.getBlock()&&!(expected.isAir()&&(current.isAir()||current.is(SNOW))))
            return "Changed block";
        return null;
    }
    @Override public BlockState playerWillDestroy(Level level,BlockPos pos,BlockState state,Player player){
        if(!level.isClientSide&&level.getBlockEntity(pos) instanceof Record data&&!data.built&&!data.refund&&data.allowed(player)){
            data.kit.drain(stack->popResource(level,pos,stack));
            if(!player.getAbilities().instabuild)popResource(level,pos,new ItemStack(KIT.get()));
        }
        return super.playerWillDestroy(level,pos,state,player);
    }
    static String change(ServerPlayer player,Record data,Hall h,Hall initial,boolean checkOnly){
        if(!data.built&&(data.planned==null||!data.planned.equals(h)||data.refund||!checkOnly&&!player.isCreative()&&!data.kit.complete()))
            return "Finish the construction kit first";
        var l=player.serverLevel();
        // On teardown enumerate only the actual hall, never the remote staging square.
        var plan=data.built?(data.raisedStairs?h.plan():h.legacyPlacement(h)):h.placement(initial);
        var marks=initial.marks();
        var before=new LinkedHashMap<BlockPos,BlockState>();
        var saved=new ListTag();
        boolean undo=data.built;
        if(undo&&data.crew.loaded())return "Wait for cargo to unload or make room in rack chests";
        if(undo&&!data.crew.prepareRemoval(data))return "Couriers recalled • wait for packs, remove extras and retry";
        var protection=undo?HallProtection.get(l):null;
        BlockPos source=data.getBlockPos();
        BlockPos destination=h.controller();
        if(data.isRemoved()||l.getBlockEntity(source)!=data||!plan.containsKey(source)||undo&&!source.equals(destination))
            return "Check the warehouse controller";
        if(!l.mayInteract(player,source))return "No access to controller";
        for(var e:plan.entrySet()){
            var p=e.getKey();
            if(l.isOutsideBuildHeight(p)||!l.getWorldBorder().isWithinBounds(p)||!l.hasChunkAt(p)||!l.mayInteract(player,p))
                return "Unavailable at "+p.toShortString();
            var current=l.getBlockState(p);
            var expected=e.getValue();
            if(p.equals(source)){
                before.put(p,current);
                continue;
            }
            if(p.equals(h.power())&&current.is(REDSTONE_BLOCK)){
                if(!undo&&!checkOnly){
                    var entry=NbtUtils.writeBlockState(current);
                    entry.putLong("At",p.asLong());saved.add(entry);
                }
                plan.put(p,current);
                before.put(p,current);
                continue;
            }
            if(undo){
                if(!current.isAir()&&protection.replaced(source,p))return "Remove your replacement at "+p.toShortString();
                String issue=dismantleIssue(current,expected);
                if(issue!=null)return issue+" at "+p.toShortString();
                if(l.getBlockEntity(p)!=null&&!current.is(CYAN_BED))return "Remove equipment at "+p.toShortString();
            }else{
                if(!marks.contains(p)&&(!clear(l,p,current,p.getY()-h.root().getY())||l.getBlockEntity(p)!=null))
                    return "Obstructed at "+p.toShortString();
                if(!checkOnly&&!current.isAir()&&!PrefabTerrain.fieldCrop(current)){
                    var entry=NbtUtils.writeBlockState(current);
                    entry.putLong("At",p.asLong());saved.add(entry);
                }
            }
            before.put(p,current);
        }

        if(undo){
            if(data.original.size()<3)return "Missing foundation record";
            plan.replaceAll((p,s)->AIR.defaultBlockState());
            for(int i=0;i<data.original.size();i++){
                var t=data.original.getCompound(i);var p=BlockPos.of(t.getLong("At"));
                // Old journals include the three temporary foundations. They are refunded as items.
                if(marks.contains(p))continue;
                if(!plan.containsKey(p))return "Invalid foundation record";
                plan.put(p,NbtUtils.readBlockState(l.registryAccess().lookupOrThrow(Registries.BLOCK),t));
            }
        }
        // Never restore a player power block that was removed after construction.
        if(undo&&plan.get(h.power()).is(REDSTONE_BLOCK)&&!before.get(h.power()).is(REDSTONE_BLOCK))
            plan.put(h.power(),AIR.defaultBlockState());
        if(!undo)plan.put(h.power(),AIR.defaultBlockState());
        if(before.get(h.power()).is(REDSTONE_BLOCK))plan.put(h.power(),before.get(h.power()));
        // Create the replacement before touching the source so rollback preserves its journal.
        if(!undo)plan.put(destination,CONTROL.get().defaultBlockState());
        if(!undo&&source.equals(destination))plan.put(source,before.get(source));
        else {var tail=plan.remove(source);plan.put(source,tail);}
        for(var e:plan.entrySet()){
            if(!checkOnly&&!e.getValue().isAir()&&!before.get(e.getKey()).equals(e.getValue())
                &&!l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,new AABB(e.getKey()),entity->!undo||!Arrays.asList(data.crew.workers).contains(entity)).isEmpty())
                return "Move clear of "+e.getKey().toShortString();
        }
        record Sign(String key,BlockPos pos,Item icon){}
        var signs=List.of(new Sign("ChestFrame",h.at(6,2,-1),Items.CHEST),
                          new Sign("OrderFrame",h.at(7,2,-1),Items.PAPER));
        var originals=new ArrayList<ItemFrame>();
        var added=new ArrayList<ItemFrame>();
        var journal=data.getPersistentData();
        for(var sign:signs){
            var pos=sign.pos();
            if(undo&&!journal.hasUUID(sign.key()))continue;
            if(!l.hasChunkAt(pos)||!l.getWorldBorder().isWithinBounds(pos)||!l.mayInteract(player,pos))
                return "Unavailable at "+pos.toShortString();
            if(!undo){
                if(!l.getBlockState(pos).getCollisionShape(l,pos).isEmpty()
                    ||!l.getEntitiesOfClass(net.minecraft.world.entity.decoration.HangingEntity.class,new AABB(pos)).isEmpty())
                    return "Clear the frame space at "+pos.toShortString();
            }else if(l.getEntity(journal.getUUID(sign.key())) instanceof ItemFrame frame){
                var stack=frame.getItem();
                if(!frame.blockPosition().equals(pos)||!stack.is(sign.icon())||stack.getCount()!=1||!stack.getComponentsPatch().isEmpty())
                    return "Check the original frame at "+pos.toShortString();
                originals.add(frame);
            }
        }
        if(checkOnly)return null;
        var drops=PrefabTerrain.prepare(l,player,before.keySet(),undo);
        var sourceState=data.saveWithoutMetadata(l.registryAccess());
        int upgrades=data.upgrades;
        if(undo){
            data.crew.clear();
            data.upgrades=0; // onRemove must not also drop the refunded upgrades
        }
        // Suppress shape updates until both halves of each bed and door exist.
        int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
        var touched=new ArrayList<BlockPos>();
        Runnable rollback=()->{
            added.forEach(ItemFrame::discard);
            for(var q:touched.reversed())l.setBlock(q,before.get(q),flags);
            if(l.getBlockEntity(source) instanceof Record restored){
                restored.loadWithComponents(sourceState,l.registryAccess());
                restored.sync();
            }
        };
        for(var e:plan.entrySet()){
            var p=e.getKey();
            if(before.get(p).equals(e.getValue()))continue;
            touched.add(p);
            if(!l.setBlock(p,e.getValue(),flags)||!undo&&p.equals(destination)&&!(l.getBlockEntity(p) instanceof Record)){
                rollback.run();
                return "Placement failed at "+p.toShortString();
            }
        }
        if(undo){
            originals.forEach(ItemFrame::discard);
            protection.remove(source);
            data.kit.refundBuilding(player.getInventory(),new ItemStack(KIT.get()));
            if(upgrades>0)player.getInventory().placeItemBackInInventory(new ItemStack(speedItem(),upgrades));
            drops.run();
            return "Hall dismantled • Kit and foundations returned";
        }
        Record result=(Record)l.getBlockEntity(destination);
        for(var sign:signs){
            var frame=new ItemFrame(l,sign.pos(),h.rotation().rotate(Direction.NORTH));
            frame.setInvulnerable(true);
            frame.setItem(new ItemStack(sign.icon()),false);
            if(!frame.survives()||!l.addFreshEntity(frame)){
                rollback.run();
                return "Could not hang frame at "+sign.pos().toShortString();
            }
            added.add(frame);
        }
        for(int i=0;i<signs.size();i++)result.getPersistentData().putUUID(signs.get(i).key(),added.get(i).getUUID());
        result.rearRail=h.rearRail();result.tower=h.tower();
        result.raisedController=h.raisedController();result.raisedStairs=true;result.original=saved;result.built=true;result.until=0;
        result.facing=h.rotation().ordinal();result.origin=initial.root();
        result.initialRotation=initial.rotation().ordinal();
        result.kit=data.kit;
        result.planned=null;
        result.revision++;
        result.refund=false;
        result.owner=player.getUUID();
        HallProtection.get(l).index(h,false);
        result.sync();
        drops.run();
        return h.title()+" • Place double chests facing the aisle";
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
        if(p instanceof ServerPlayer sp&&l.getBlockEntity(pos) instanceof Record data){
            String msg;
            boolean canBuild=p.mayBuild()&&!p.isSpectator()&&p.isAlive()&&l.mayInteract(p,pos);
            if(!data.built&&canBuild&&(data.planned!=null||data.refund)){
                if(data.allowed(p))HallConstruction.interact(sp,data);
                else p.displayClientMessage(Component.literal("Only the builder can manage this plan"),true);
                return InteractionResult.SUCCESS;
            }
            if(!p.isShiftKeyDown()||!canBuild){
                if(!data.built)msg="Place three Corner Foundations in a 5×5 square and sneak + right-click";
                else{
                    sp.openMenu(new SimpleMenuProvider((id,inv,user)->new WarehouseMenu(id,inv,data),
                        Component.literal(data.tower?"Warehouse Tower":"Warehouse Controller")),buf->buf.writeBlockPos(pos));
                    return InteractionResult.SUCCESS;
                }
            }else if(data.built&&data.owner!=null&&!data.owner.equals(p.getUUID())&&!p.hasPermissions(2))msg="Only the builder can dismantle";
            else if(!data.built){
                if(!data.allowed(p))msg="Only the builder can manage this plan";
                else if(Hall.find(l,pos)==null)msg="Use three MAD Corner Foundations in a 5×5 square";
                else{Placement.open(sp,data);return InteractionResult.SUCCESS;}
            }else if(data.until>l.getGameTime()){
                data.until=0;msg=change(sp,data,data.hall(),data.initial(),false);
            }else{
                data.until=l.getGameTime()+300;
                msg="Sneak + right-click again to dismantle";
            }
            p.displayClientMessage(Component.literal(msg),true);
        }
        return InteractionResult.SUCCESS;
    }
}
