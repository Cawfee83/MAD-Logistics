package com.cawfee83.logistics;

import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.*;

/** Optional Farming 0.7.23 API. Resolve public methods once so Logistics can run alone. */
final class FarmSites {
    private static final String ROOT="com.cawfee83.refinedagriculture.";
    private record Api(Method settings,Method area,Method node,Method pen) {}
    private static Api find(){
        try{
            Class<?> zones=Class.forName(ROOT+"ZoneAccess");
            return new Api(zones.getMethod("zoneSettings",BlockEntity.class,int.class),
                zones.getMethod("area",BlockPos.class,int.class,int[].class),
                Class.forName(ROOT+"HusbandryBlockEntity").getMethod("getNode"),
                Class.forName(ROOT+"HusbandryNode").getMethod("containsWork",Vec3.class));
        }catch(ReflectiveOperationException missing){return null;}
    }
    private static final Api API=find();
    private static final String MINE="com.cawfee83.mad_mining.MiningControllerEntity";
    private static final Map<String,Integer> TYPES=Map.of(
        ROOT+"FarmsteadEntity",1, ROOT+"ForestryLodgeEntity",2, ROOT+"FishingLodgeEntity",3,
        ROOT+"HusbandryBlockEntity",0, ROOT+"CottageControllerBlock$Controller",5);
    private static final String KEEPER="com.cawfee83.guardians.CaretakerBlock$Node";
    static boolean controller(BlockEntity be){return KEEPER.equals(be.getClass().getName())||MINE.equals(be.getClass().getName())||API!=null&&TYPES.containsKey(be.getClass().getName());}
    record Site(BlockPos pos,AABB home,AABB work,Object pen,String label){
        boolean covers(BlockPos post){
            Vec3 center=Vec3.atCenterOf(post);
            if(home.contains(center))return true;
            if(pen==null)return work.contains(center);
            try{return (boolean)API.pen.invoke(pen,center);}
            catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        }
    }
    private static AABB bounds(BlockEntity be,int kind,int zone)throws ReflectiveOperationException{
        int[] v=(int[])API.settings.invoke(null,be,zone);
        return (AABB)API.area.invoke(null,be.getBlockPos(),kind,v);
    }
    static Site read(BlockEntity be)throws ReflectiveOperationException{
        if(KEEPER.equals(be.getClass().getName())){
            var tag=be.getPersistentData().getCompound("GuardianCottage");
            if(!tag.getBoolean("Built")||!tag.contains("Center"))return null;
            var center=BlockPos.of(tag.getLong("Center"));
            var turn=net.minecraft.world.level.block.Rotation.values()[tag.getInt("Rotation")&3];
            var a=center.offset(new BlockPos(-6,-1,-8).rotate(turn));
            var b=center.offset(new BlockPos(6,3,7).rotate(turn));
            var home=new AABB(a).minmax(new AABB(b));
            return new Site(be.getBlockPos(),home,home.inflate(4,1,4),null,"Caretaker Cottage");
        }
        if(MINE.equals(be.getClass().getName())){
            if(!(be instanceof com.cawfee83.mad_core.inventory.InventoryHome mine))return null;
            var home=mine.inventoryHome();
            // The prefab home ends at its exterior walls. Allow a yard post, including the lower landing of a raised entrance.
            var posts=be.getPersistentData().getBoolean("mad_mining:Headframe")?home.inflate(4,1,4).expandTowards(0,-2,0):home;
            return new Site(be.getBlockPos(),home,posts,null,"Mining Lodge");
        }
        int kind=TYPES.get(be.getClass().getName());
        var data=be.getPersistentData();
        if(kind==5&&!data.contains("CottageV1"))return null;
        String name=data.getString("RAWorkerName").strip();
        String type=switch(kind){
            case 1->"Farmstead";case 2->"Forestry Lodge";case 3->"Fishing Lodge";case 5->"Composter";
            default->be.getBlockState().getBlock().getName().getString().replace(" Controller","");
        };
        return new Site(be.getBlockPos(),bounds(be,4,1),bounds(be,kind,0),
            kind==0?API.node.invoke(be):null,type+(name.isEmpty()?"":" ("+name+")"));
    }
}
