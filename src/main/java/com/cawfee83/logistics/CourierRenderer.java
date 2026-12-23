package com.cawfee83.logistics;

import com.cawfee83.mad_core.client.WorkerPortrait;
import com.cawfee83.mad_core.client.WorkerPortrait.Look;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid=Logistics.ID,value=Dist.CLIENT)
public final class CourierRenderer extends MobRenderer<Courier,CourierRenderer.ResidentModel> {
    private static ResourceLocation skin(String name){
        return ResourceLocation.fromNamespaceAndPath(Logistics.ID,"textures/entity/"+name+".png");
    }
    private static final ResourceLocation[] SKINS={skin("pip"),skin("hazel"),skin("jasper"),skin("clover")};
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(Logistics.COURIER.get(),CourierRenderer::new);
    }
    CourierRenderer(EntityRendererProvider.Context context){
        super(context,new ResidentModel(),.45f);
        addLayer(new Gear(this));
    }
    @Override public ResourceLocation getTextureLocation(Courier c){return SKINS[c.lookIndex()];}
    @Override protected void scale(Courier c,PoseStack pose,float partial){pose.scale(.89f,.89f,.89f);}
    @Override public Vec3 getRenderOffset(Courier c,float partial){
        var seat=c.seat();
        if(seat==null||c.isSleeping())return super.getRenderOffset(c,partial);
        var dir=c.outward();
        return Vec3.atBottomCenterOf(seat).add(.32*dir.getStepX(),9.0/16-.75*.89,.32*dir.getStepZ())
            .subtract(c.getPosition(partial));
    }

    static final class ResidentModel extends HierarchicalModel<Courier>{
        private final ModelPart root,torso,head,cap,harness,right,left,near,far;
        private final ModelPart[] faces=new ModelPart[3];
        private static CubeListBuilder box(int u,int v,float x,float y,float z,int w,int h,int d){
            return CubeListBuilder.create().texOffs(u,v).addBox(x,y,z,w,h,d);
        }
        ResidentModel(){
            var mesh=new MeshDefinition();
            var base=mesh.getRoot();
            // Rotate about the belt. The pack and straps ride on the shoulders while feet stay planted.
            var body=base.addOrReplaceChild("body",box(0,32,-4,-12,-3,8,12,6),PartPose.offset(0,12,0));
            var neck=body.addOrReplaceChild("head",CubeListBuilder.create(),PartPose.offset(0,-12.3f,-.4f));
            for(int i=0;i<3;i++)
                neck.addOrReplaceChild("face"+i,box(i*32,0,-4,-9,-4,8,9,8),PartPose.ZERO);
            neck.addOrReplaceChild("cap",box(0,18,-4.5f,-10,-4.5f,9,3,9)
                .texOffs(38,18).addBox(-4.5f,-8,-4.5f,9,2,9,new CubeDeformation(.16f)),PartPose.ZERO);
            body.addOrReplaceChild("scarf",box(0,52,-4.5f,-12.4f,-3.5f,9,2,7)
                .texOffs(40,52).addBox(-1.4f,-11,-3.9f,3,4,1),PartPose.ZERO);
            var straps=body.addOrReplaceChild("straps",CubeListBuilder.create(),PartPose.ZERO);
            for(int side:new int[]{-1,1}){
                String name=side<0?"right":"left";
                straps.addOrReplaceChild(name,box(30,32,-1,-12.6f,-3.6f,2,9,7),PartPose.offset(side*2.85f,0,0));
                var arm=body.addOrReplaceChild(name,CubeListBuilder.create().texOffs(50,32).addBox(-2,-1,-2,4,6,4,new CubeDeformation(.12f)),PartPose.offset(side*6,-10,0));
                arm.addOrReplaceChild("forearm",box(68,32,-2,0,-2,4,5,4),PartPose.offset(0,5,0));
                var leg=base.addOrReplaceChild(name,box(86,32,-2,0,-2,4,6,4),PartPose.offset(side*2,12,0));
                leg.addOrReplaceChild("boot",box(104,32,-2,0,-2,4,6,4),PartPose.offset(0,6,0));
            }
            root=LayerDefinition.create(mesh,128,64).bakeRoot();
            torso=root.getChild("body");
            head=torso.getChild("head");
            cap=head.getChild("cap");
            harness=torso.getChild("straps");
            right=torso.getChild("right");left=torso.getChild("left");
            near=root.getChild("right");far=root.getChild("left");
            for(int i=0;i<3;i++)faces[i]=head.getChild("face"+i);
        }
        @Override public ModelPart root(){return root;}
        @Override public void setupAnim(Courier c,float limb,float amount,float age,float yaw,float pitch){
            root.getAllParts().forEach(ModelPart::resetPose);
            boolean asleep=c.isSleeping(),sit=!asleep&&c.seat()!=null;
            boolean loaded=c.wearing()&&!sit&&!asleep;
            int face=asleep?2:loaded?0:1;
            for(int i=0;i<3;i++)faces[i].visible=!c.alternateStyle()&&i==face;
            harness.visible=loaded;
            cap.visible=!asleep;
            cap.zRot=(c.lookIndex()%2==0?1:-1)*.065f;
            if(asleep)return;
            float phase=age*.115f+c.lookIndex()*1.7f;
            float breath=(float)Math.sin(phase);
            float stride=sit?0:(float)Math.cos(limb*.6662f)*Math.min(1,amount);
            torso.xRot=(loaded?.255f:sit?.09f:.035f)+breath*.018f;
            torso.zRot=stride*.04f+(loaded?.025f:0);
            head.xRot=pitch*.0174533f-torso.xRot*.76f+.025f*breath;
            head.yRot=yaw*.0174533f;
            near.xRot=sit?-1.57f:stride*1.2f;
            far.xRot=sit?-1.57f:-stride*1.2f;
            near.getChild("boot").xRot=sit?1.52f:Math.max(0,-stride)*.30f;
            far.getChild("boot").xRot=sit?1.52f:Math.max(0,stride)*.30f;
            right.xRot=sit?-.48f:-.08f-stride*.67f;
            left.xRot=sit?-.48f:-.08f+stride*.67f;
            right.zRot=.065f;left.zRot=-.065f;
            var hand=right.getChild("forearm");
            hand.xRot=left.getChild("forearm").xRot=sit?-.83f:loaded?-.52f:-.24f;
            if(loaded){
                // One gloved hand braces the strap. The free arm swings.
                right.xRot=-.66f+breath*.04f;
                right.yRot=-.40f;
                hand.xRot=-1.93f;
                if(c.writing()){
                    float stroke=(float)Math.sin(age*1.3f);
                    left.xRot=-1.92f+.06f*stroke;
                    left.yRot=.40f+.16f*(float)Math.sin(age*.63f);
                    left.getChild("forearm").xRot=-.56f+.13f*stroke;
                    head.xRot=-.29f+.05f*(float)Math.cos(age*.42f);
                }
            }else if(sit&&c.snacking()){
                right.xRot=-1.16f+.11f*(float)Math.sin(age*.25f);
                right.yRot=-.64f;
                hand.xRot=-1.12f;
                head.xRot=.13f+.06f*(float)Math.sin(age*.25f);
            }
        }
    }
    private static final class Gear extends RenderLayer<Courier,ResidentModel>{
        private final ItemStack bread=new ItemStack(Items.BREAD);
        private final ItemStack pack=new ItemStack(Logistics.PACK.get());
        private static final Look[] LOOKS={Look.PIP,Look.HAZEL,Look.JASPER,Look.CLOVER};
        private final WorkerPortrait portrait=new WorkerPortrait(LOOKS);
        Gear(CourierRenderer renderer){super(renderer);}
        @Override public void render(PoseStack pose,MultiBufferSource out,int light,Courier c,float limb,float amount,
                                      float partial,float age,float yaw,float pitch){
            if(c.isInvisible())return;
            var model=getParentModel();
            if(c.alternateStyle()){
                pose.pushPose();model.torso.translateAndRotate(pose);model.head.translateAndRotate(pose);
                portrait.draw(LOOKS[c.lookIndex()],c.isSleeping()?2:model.harness.visible?0:1,pose,out,light);
                pose.popPose();
            }
            if(c.isSleeping())return;
            boolean eating=c.seat()!=null&&c.snacking();
            if(!eating&&!model.harness.visible)return;
            pose.pushPose();
            model.torso.translateAndRotate(pose);
            if(eating){
                model.right.translateAndRotate(pose);
                model.right.getChild("forearm").translateAndRotate(pose);
                pose.translate(0,.37,-.04);
                pose.scale(.34f,-.34f,-.34f);
            }else{
                pose.translate(0,-.37,.425);
                pose.scale(.88f,-.88f,-.88f);
            }
            Minecraft.getInstance().getItemRenderer().renderStatic(eating?bread:pack,ItemDisplayContext.NONE,light,
                OverlayTexture.NO_OVERLAY,pose,out,c.level(),c.getId());
            pose.popPose();
        }
    }
}
