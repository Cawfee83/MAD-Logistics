package com.cawfee83.logistics;

import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid=Logistics.ID,value=Dist.CLIENT)
public final class Blueprint implements BlockEntityRenderer<Warehouse.Record> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerBlockEntityRenderer(Logistics.DATA.get(),ctx->new Blueprint());
    }
    private Hall cached;
    private Map<BlockPos,BlockState> cells;
    @Override public AABB getRenderBoundingBox(Warehouse.Record t){return new AABB(t.getBlockPos()).inflate(18);}
    @Override public void render(Warehouse.Record t,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var level=t.getLevel();
        if(level==null||t.built||level.getGameTime()>=t.until)return;
        Hall h=t.hall();
        if(!h.equals(cached)){cached=h;cells=h.plan();}
        var marks=h.marks();
        var ghost=new Ghost(buffers.getBuffer(RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)),120);
        MultiBufferSource out=ignored->ghost;
        var mc=Minecraft.getInstance();
        var blocked=new ArrayList<BlockPos>();
        for(var e:cells.entrySet()){
            var p=e.getKey();var s=e.getValue();
            if(p.equals(h.root()))continue;
            var d=p.subtract(h.root());
            if(!level.hasChunkAt(p)||!marks.contains(p)&&!Warehouse.clear(level.getBlockState(p),d.getY()))blocked.add(d);
            if(s.isAir()||d.getY()<0||s.getRenderShape()!=RenderShape.MODEL)continue;
            pose.pushPose();pose.translate(d.getX(),d.getY(),d.getZ());
            mc.getBlockRenderer().renderSingleBlock(s,pose,out,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        var lines=buffers.getBuffer(RenderType.lines());
        for(var d:blocked)LevelRenderer.renderLineBox(pose,lines,new AABB(d).inflate(.015),1,.1f,.1f,1);
    }
    private record Ghost(VertexConsumer out,int alpha) implements VertexConsumer {
        public VertexConsumer addVertex(float x,float y,float z){out.addVertex(x,y,z);return this;}
        public VertexConsumer setColor(int r,int g,int b,int a){out.setColor(r,g,b,a*alpha/255);return this;}
        public VertexConsumer setUv(float u,float v){out.setUv(u,v);return this;}
        public VertexConsumer setUv1(int u,int v){out.setUv1(u,v);return this;}
        public VertexConsumer setUv2(int u,int v){out.setUv2(u,v);return this;}
        public VertexConsumer setNormal(float x,float y,float z){out.setNormal(x,y,z);return this;}
    }
}
