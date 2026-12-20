package com.cawfee83.logistics;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid=Logistics.ID,value=Dist.CLIENT)
public final class CourierRenderer extends MobRenderer<Courier,VillagerModel<Courier>> {
    private static final ResourceLocation SKIN=ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");
    private static final ResourceLocation COAT=ResourceLocation.withDefaultNamespace("textures/entity/villager/type/taiga.png");
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(Logistics.COURIER.get(),CourierRenderer::new);
    }
    CourierRenderer(EntityRendererProvider.Context context){
        super(context,new ResidentModel(),.45f);
        addLayer(new Gear(this));
    }
    @Override public ResourceLocation getTextureLocation(Courier c){return SKIN;}
    @Override protected void scale(Courier c,PoseStack pose,float partial){pose.scale(.89f,.89f,.89f);}

    @Override public Vec3 getRenderOffset(Courier c,float partial){
        var seat=c.seat();
        if(seat==null||c.isSleeping())return super.getRenderOffset(c,partial);
        var dir=c.outward();
        // The villager hip is twelve model pixels above its feet at 0.89 scale.
        return Vec3.atBottomCenterOf(seat).add(.32*dir.getStepX(),9.0/16-.75*.89,.32*dir.getStepZ())
            .subtract(c.getPosition(partial));
    }
    private static final class ResidentModel extends VillagerModel<Courier>{
        ResidentModel(){super(bake());}
        private static net.minecraft.client.model.geom.ModelPart bake(){
            var mesh=VillagerModel.createBodyModel();
            for(String name:new String[]{"right_leg","left_leg"}){
                boolean left=name.equals("left_leg");
                var thigh=mesh.getRoot().getChild(name).addOrReplaceChild("thigh",
                    CubeListBuilder.create().texOffs(0,22).mirror(left).addBox(-2,0,-2,4,6,4),PartPose.ZERO);
                thigh.addOrReplaceChild("shin",CubeListBuilder.create().texOffs(0,28).mirror(left)
                    .addBox(-2,0,-2,4,6,4),PartPose.offset(0,6,0));
            }
            return LayerDefinition.create(mesh,64,64).bakeRoot();
        }
        @Override public void setupAnim(Courier c,float limb,float amount,float age,float yaw,float pitch){
            super.setupAnim(c,limb,amount,age,yaw,pitch);
            boolean sitting=c.seat()!=null&&!c.isSleeping();
            for(String name:new String[]{"right_leg","left_leg"}){
                var leg=root().getChild(name);
                leg.skipDraw=sitting;
                var thigh=leg.getChild("thigh");
                thigh.visible=sitting;
                if(sitting){
                    leg.xRot=-(float)Math.PI/2;
                    thigh.getChild("shin").xRot=1.5f;
                }
            }
            var arms=root().getChild("arms");
            arms.resetPose();
            if(sitting&&c.snacking()){
                arms.xRot-=.28f+.12f*(float)Math.sin(age*.25f);
                getHead().xRot=.14f+.06f*(float)Math.sin(age*.25f);
            }
        }
    }
    private static final class Gear extends RenderLayer<Courier,VillagerModel<Courier>> {
        private final ItemStack bread=new ItemStack(Items.BREAD);
        private final ItemStack pack=new ItemStack(Logistics.PACK.get());
        Gear(CourierRenderer renderer){super(renderer);}
        private void piece(Block block,float x,float y,float z,float w,float h,float d,PoseStack pose,MultiBufferSource out,int light){
            pose.pushPose();
            pose.translate(x/16,y/16,z/16);
            pose.scale(w/16,h/16,d/16);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(),pose,out,light,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        @Override public void render(PoseStack pose,MultiBufferSource out,int light,Courier c,float limb,float amount,
                                      float partial,float age,float yaw,float pitch){
            if(c.isInvisible())return;
            renderColoredCutoutModel(getParentModel(),COAT,pose,out,light,c,0xffe0f9ff);
            if(c.seat()!=null&&c.snacking()&&!c.isSleeping()){
                pose.pushPose();
                double bite=Math.sin(age*.25);
                pose.translate(-.11,.095-.052*bite,-.48+.035*bite);
                pose.scale(.34f,-.34f,-.34f);
                Minecraft.getInstance().getItemRenderer().renderStatic(bread,ItemDisplayContext.NONE,light,
                    OverlayTexture.NO_OVERLAY,pose,out,c.level(),c.getId());
                pose.popPose();
            }
            if(!c.wearing())return;
            for(float x:new float[]{-3.5f,2.25f}){
                piece(Blocks.BROWN_TERRACOTTA,x,-.35f,-3.65f,1.25f,8,7.3f,pose,out,light);
            }
            piece(Blocks.BROWN_TERRACOTTA,-3,2,-3.9f,6,1.2f,.5f,pose,out,light);
            piece(Blocks.GOLD_BLOCK,-1.15f,1.45f,-4.15f,2.3f,2.3f,.6f,pose,out,light);
            piece(Blocks.WARPED_WART_BLOCK,-.75f,1.85f,-4.35f,1.5f,1.5f,.4f,pose,out,light);
            pose.pushPose();
            pose.translate(0,.38,.43);
            pose.scale(.88f,-.88f,-.88f);
            Minecraft.getInstance().getItemRenderer().renderStatic(pack,ItemDisplayContext.NONE,light,
                OverlayTexture.NO_OVERLAY,pose,out,c.level(),c.getId());
            pose.popPose();
        }
    }
}
