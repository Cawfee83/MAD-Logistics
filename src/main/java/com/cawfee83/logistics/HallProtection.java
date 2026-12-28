package com.cawfee83.logistics;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.common.NeoForge;

// Persist layout identities per dimension so an adjacent chunk stays protected
// even while the controller is unloaded. Never claim the whole bounding box.
final class HallProtection extends SavedData {
    private record Part(BlockPos root, Block block) {}
    private record Layout(Hall hall, boolean legacy) {}
    private final Map<BlockPos,Set<BlockPos>> replacements = new HashMap<>();
    private final Map<BlockPos,Layout> halls = new HashMap<>();
    private final Map<BlockPos,Part> parts = new HashMap<>();
    private static final Factory<HallProtection> FACTORY = new Factory<>(HallProtection::new, HallProtection::load);

    static HallProtection get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY,"mad_logistics_halls");
    }
    java.util.List<Warehouse.Record> sources(ServerLevel level,Warehouse.Record home){
        var list=new java.util.ArrayList<Warehouse.Record>();
        list.add(home);
        if(!Sharing.online(level,home))return list;
        var origin=home.getBlockPos();
        for(var root:halls.keySet()){
            if(root.equals(origin)||root.distSqr(origin)>256*256||!level.hasChunkAt(root))continue;
            if(level.getBlockEntity(root) instanceof Warehouse.Record peer&&Sharing.link(level,home,peer))list.add(peer);
        }
        list.subList(1,list.size()).sort(java.util.Comparator
            .comparingDouble((Warehouse.Record r)->r.getBlockPos().distSqr(origin))
            .thenComparing(r->r.getBlockPos()));
        return list;
    }
    BlockPos nearestWarehouse(ServerLevel level,BlockPos pos){
        BlockPos best=null;
        double limit=256.0*256;
        for(var root:halls.keySet()){
            double distance=root.distSqr(pos);
            if(distance>limit||distance==limit&&best!=null&&root.compareTo(best)>=0)continue;
            if(level.hasChunkAt(root)&&(!(level.getBlockEntity(root) instanceof Warehouse.Record hall)||!hall.built))continue;
            best=root;
            limit=distance;
        }
        return best;
    }
    static HallProtection load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new HallProtection();
        var list = tag.getList("Halls", Tag.TAG_COMPOUND);
        for (int i=0; i<list.size(); i++) {
            var row = list.getCompound(i);
            var root = BlockPos.of(row.getLong("Root"));
            boolean raised=row.getBoolean("RaisedController");
            data.index(new Hall(raised?root.below():root,Rotation.values()[row.getInt("Turn")&3],raised,row.getBoolean("RearRail"),row.getBoolean("Tower")),row.getBoolean("Legacy"));
            for (long pos : row.getLongArray("Replacements")) data.recordReplacement(BlockPos.of(pos));
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var list = new ListTag();
        for (var layout : halls.values()) {
            var row = new CompoundTag();
            row.putLong("Root",layout.hall.controller().asLong());
            row.putInt("Turn",layout.hall.rotation().ordinal());
            row.putBoolean("Legacy",layout.legacy);
            row.putBoolean("Tower",layout.hall.tower());
            row.putBoolean("RearRail",layout.hall.rearRail());
            row.putBoolean("RaisedController",layout.hall.raisedController());
            var excluded = replacements.get(layout.hall.controller());
            if (excluded!=null) row.putLongArray("Replacements",excluded.stream().mapToLong(BlockPos::asLong).toArray());
            list.add(row);
        }
        tag.put("Halls",list);
        return tag;
    }
    void index(Hall hall, boolean legacy) {
        var layout = new Layout(hall,legacy);
        if (layout.equals(halls.get(hall.controller()))) return;
        remove(hall.controller());
        halls.put(hall.controller(),layout);
        var plan = legacy ? hall.legacyPlacement(hall) : hall.plan();
        plan.forEach((pos,state) -> {
            if (!state.isAir() && !pos.equals(hall.power()))
                parts.put(pos,new Part(hall.controller(),state.getBlock()));
        });
        setDirty();
    }
    void remove(BlockPos root) {
        if (halls.remove(root)!=null) {
            replacements.remove(root);
            parts.values().removeIf(part -> part.root.equals(root));
            setDirty();
        }
    }
    void recordReplacement(BlockPos pos) {
        var part = parts.get(pos);
        if (part!=null && replacements.computeIfAbsent(part.root,k->new HashSet<>()).add(pos.immutable())) setDirty();
    }
    boolean replaced(BlockPos root, BlockPos pos) {
        return replacements.getOrDefault(root,Set.of()).contains(pos);
    }
    boolean matches(BlockPos pos, BlockState state) {
        var part = parts.get(pos);
        return part!=null && (state.is(part.block) || part.block instanceof RequestBoard && RequestBoard.oldPost(state))
            && !replaced(part.root,pos);
    }
    Warehouse.Record owner(ServerLevel level, BlockPos pos) {
        var part=parts.get(pos);
        if(part==null||!level.hasChunkAt(part.root)||!matches(pos,level.getBlockState(pos)))return null;
        return level.getBlockEntity(part.root) instanceof Warehouse.Record home&&home.built?home:null;
    }
    private boolean protects(ServerLevel level, BlockPos pos) {
        if (!matches(pos,level.getBlockState(pos))) return false;
        var root = parts.get(pos).root;
        if (level.hasChunkAt(root) && (!(level.getBlockEntity(root) instanceof Warehouse.Record data) || !data.built)) {
            remove(root);
            return false;
        }
        return true;
    }
    static void register() {
        NeoForge.EVENT_BUS.addListener(HallProtection::breakPart);
        NeoForge.EVENT_BUS.addListener(HallProtection::placed);
        NeoForge.EVENT_BUS.addListener(HallProtection::tool);
        NeoForge.EVENT_BUS.addListener(HallProtection::explosion);
        NeoForge.EVENT_BUS.addListener(HallProtection::piston);
    }
    private static void placed(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        var data = get(level);
        var changes = e instanceof BlockEvent.EntityMultiPlaceEvent multi ?
            multi.getReplacedBlockSnapshots() : List.of(e.getBlockSnapshot());
        // A slab merger or other in-place replacement must not convert a generated part to loot.
        for (var snapshot : changes) {
            if (data.matches(snapshot.getPos(),snapshot.getState())) {
                e.setCanceled(true);
                return;
            }
        }
        for (var snapshot : changes) data.recordReplacement(snapshot.getPos());
    }
    private static void tool(BlockEvent.BlockToolModificationEvent e) {
        if (e.getLevel() instanceof ServerLevel level && get(level).protects(level,e.getPos())) e.setCanceled(true);
    }
    private static void breakPart(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel level && !e.getPlayer().isCreative()
            && get(level).protects(level,e.getPos())) e.setCanceled(true);
    }
    private static void explosion(ExplosionEvent.Detonate e) {
        if (e.getLevel() instanceof ServerLevel level) {
            var data = get(level);
            e.getAffectedBlocks().removeIf(pos -> data.protects(level,pos));
        }
    }
    private static void piston(PistonEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        var data = get(level);
        if (data.halls.isEmpty()) return;
        var resolver = e.getStructureHelper();
        if (resolver!=null && resolver.resolve() && (resolver.getToPush().stream().anyMatch(p -> data.protects(level,p))
            || resolver.getToDestroy().stream().anyMatch(p -> data.protects(level,p)))) e.setCanceled(true);
    }
}
