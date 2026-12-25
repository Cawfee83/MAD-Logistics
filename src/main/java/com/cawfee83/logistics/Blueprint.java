package com.cawfee83.logistics;

import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import static org.lwjgl.glfw.GLFW.*;
import static com.cawfee83.logistics.WarehouseStyle.*;

@EventBusSubscriber(modid=Logistics.ID,value=Dist.CLIENT)
public final class Blueprint {
    private static ClientLevel level;
    private static UUID token;
    private static Hall initial,hall;
    private static Map<BlockPos,BlockState> cells=Map.of();
    private static final List<BlockPos> blocked=new ArrayList<>();
    private static int opacity=55,ticks,nextConfirm;
    private static boolean cut;
    private static void close(){token=null;level=null;cells=Map.of();blocked.clear();}
    static void receive(UUID id,BlockPos p,boolean done,Hall saved){
        if(done){if(id.equals(token))close();return;}
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.screen!=null)return;
        var source=Hall.find(mc.level,p);
        if(source==null)return;
        initial=source;level=mc.level;token=id;cut=false;ticks=nextConfirm=0;
        refresh(saved==null?initial:saved);
    }
    private static void refresh(Hall next){
        if(next.root().distSqr(initial.root())>1024)return;
        hall=next;cells=hall.plan();scan();
    }
    private static void scan(){
        blocked.clear();
        var marks=initial.marks();
        for(var p:cells.keySet()){
            if(p.equals(initial.root())||marks.contains(p))continue;
            if(!level.hasChunkAt(p)||level.isOutsideBuildHeight(p)||!level.getWorldBorder().isWithinBounds(p)){
                blocked.add(p);continue;
            }
            var state=level.getBlockState(p);
            if(p.equals(hall.power())&&state.is(Blocks.REDSTONE_BLOCK))continue;
            if(!Warehouse.clear(level,p,state,p.getY()-hall.root().getY())||level.getBlockEntity(p)!=null)blocked.add(p);
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(token==null)return;
        var mc=Minecraft.getInstance();
        if(mc.level!=level||mc.player==null||!mc.player.isAlive()||!mc.player.mayBuild()||mc.player.isSpectator()||++ticks>=12000
            ||mc.player.distanceToSqr(Vec3.atCenterOf(initial.root()))>4096
            ||!level.getBlockState(initial.root()).is(Logistics.CONTROL.get())){close();return;}
        if(ticks%10==0)scan();
    }
    @SubscribeEvent public static void pause(ScreenEvent.Opening event){
        if(token!=null&&event.getNewScreen() instanceof net.minecraft.client.gui.screens.PauseScreen){
            event.setCanceled(true);close();
        }
    }
    @SubscribeEvent public static void input(InputEvent.Key e){
        var mc=Minecraft.getInstance();
        if(token==null||mc.screen!=null||mc.player==null||e.getAction()==GLFW_RELEASE)return;
        boolean shift=(e.getModifiers()&GLFW_MOD_SHIFT)!=0;
        Direction forward=mc.player.getDirection();
        Direction move=switch(e.getKey()){
            case GLFW_KEY_UP->forward;
            case GLFW_KEY_DOWN->forward.getOpposite();
            case GLFW_KEY_RIGHT->forward.getClockWise();
            case GLFW_KEY_LEFT->forward.getCounterClockWise();
            case GLFW_KEY_PAGE_UP,GLFW_KEY_KP_ADD->Direction.UP;
            case GLFW_KEY_PAGE_DOWN,GLFW_KEY_KP_SUBTRACT->Direction.DOWN;
            default->null;
        };
        if(move!=null){refresh(new Hall(hall.root().relative(move,shift?5:1),hall.rotation()));return;}
        if(e.getAction()==GLFW_REPEAT)return;
        switch(e.getKey()){
            case GLFW_KEY_ESCAPE->close();
            case GLFW_KEY_R->refresh(new Hall(hall.root(),Rotation.values()[(hall.rotation().ordinal()+(shift?3:1))%4]));
            case GLFW_KEY_HOME->refresh(new Hall(initial.root(),hall.rotation()));
            case GLFW_KEY_H->cut=!cut;
            case GLFW_KEY_MINUS->opacity=Math.max(15,opacity-10);
            case GLFW_KEY_EQUAL->opacity=Math.min(95,opacity+10);
            case GLFW_KEY_ENTER,GLFW_KEY_KP_ENTER->{
                if(ticks>=nextConfirm){
                    nextConfirm=ticks+12;
                    Placement.confirm(token,hall.root().subtract(initial.root()),hall.rotation());
                }
            }
        }
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(token==null||mc.screen!=null||mc.player==null||mc.options.hideGui)return;
        var g=event.getGuiGraphics();
        String[] lines={"Distribution Hall   "+hall.rotation().rotate(Direction.NORTH).getName(),
            "14×17  •  Basement 5 deep","XYZ  "+hall.root().subtract(initial.root()).toShortString()+"  Home Reset",
            blocked.isEmpty()?"Clear footprint":"Blocked "+blocked.size()+" • "+blocked.getFirst().toShortString(),
            "Arrows  Move  •  ↑ "+mc.player.getDirection().getName(),"Num +/- or PgUp/Dn  Height","Shift  5 blocks",
            "R/Shift+R Turn  H "+(cut?"Roof on":"Roof off"),"- / =  Opacity  "+opacity+"%","Enter  Save plan    Esc  Back"};
        g.pose().pushPose();
        float scale=Math.min(1f,Math.min(g.guiWidth()*.38f/198,g.guiHeight()*.46f/110));
        g.pose().scale(scale,scale,1);
        outline(g,6,6,198,110,8,EDGE,BACK);rounded(g,10,20,190,82,5,PANEL);
        for(int i=0;i<lines.length;i++)g.drawString(mc.font,lines[i],13,11+i*10,
            i==0||i==9?GOLD:i==3?(blocked.isEmpty()?GREEN:RED):i==2?MUTED:TEXT,false);
        g.pose().popPose();
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(token==null||event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();
        if(level!=mc.level)return;
        var pose=event.getPoseStack();var eye=event.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
        var ghost=new Ghost(buffers.getBuffer(type),opacity*255/100);
        MultiBufferSource out=ignored->ghost;
        pose.pushPose();pose.translate(-eye.x,-eye.y,-eye.z);
        for(var e:cells.entrySet()){
            var p=e.getKey();var s=e.getValue();
            if(s.isAir()||cut&&p.getY()>=hall.root().getY()+4||s.getRenderShape()!=RenderShape.MODEL)continue;
            pose.pushPose();pose.translate(p.getX(),p.getY(),p.getZ());
            mc.getBlockRenderer().renderSingleBlock(s,pose,out,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        buffers.endBatch(type);
        var lines=buffers.getBuffer(RenderType.lines());
        for(var p:blocked)LevelRenderer.renderLineBox(pose,lines,new AABB(p).inflate(.015),1,.1f,.1f,1);
        LevelRenderer.renderLineBox(pose,lines,new AABB(hall.controller()).inflate(.02),.1f,.95f,1,1);
        pose.popPose();buffers.endBatch(RenderType.lines());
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
