package com.cawfee83.logistics;

import static com.cawfee83.mad_core.construction.Survey.PLACEMENT_LIMIT_SQR;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;


public final class Placement {
    private record Session(UUID id,Warehouse.Record barn,int revision,long expires){}
    private static final Map<ServerPlayer,Session> sessions=new WeakHashMap<>();
    static void register(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent e){
        var r=e.registrar("3");
        r.playToClient(Open.TYPE,StreamCodec.ofMember(Open::write,Open::read),Open::handle);
        r.playToServer(Build.TYPE,StreamCodec.ofMember(Build::write,Build::read),Build::handle);
    }
    static void open(ServerPlayer player,Warehouse.Record h){
        var session=new Session(UUID.randomUUID(),h,h.revision,player.serverLevel().getGameTime()+12000);
        sessions.put(player,session);
        PacketDistributor.sendToPlayer(player,new Open(session.id,h.getBlockPos(),false,h.planned));
    }
    public static void confirm(UUID id,BlockPos delta,Rotation rotation,boolean tower){
        PacketDistributor.sendToServer(new Build(id,delta,rotation,tower));
    }
    private record Open(UUID id,BlockPos root,boolean done,Hall saved) implements CustomPacketPayload {
        static final Type<Open> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Logistics.ID,"hall_preview"));
        public Type<Open> type(){return TYPE;}
        void write(FriendlyByteBuf b){b.writeUUID(id);b.writeBlockPos(root);b.writeBoolean(done);b.writeBoolean(saved!=null);
            if(saved!=null){b.writeBlockPos(saved.root());b.writeEnum(saved.rotation());b.writeBoolean(saved.tower());}}
        static Open read(FriendlyByteBuf b){return new Open(b.readUUID(),b.readBlockPos(),b.readBoolean(),b.readBoolean()?new Hall(b.readBlockPos(),b.readEnum(Rotation.class)).layout(b.readBoolean()):null);}
        static void handle(Open p,IPayloadContext ctx){
            ctx.enqueueWork(()->Blueprint.receive(p.id,p.root,p.done,p.saved));
        }
    }
    private record Build(UUID id,BlockPos delta,Rotation rotation,boolean tower) implements CustomPacketPayload {
        static final Type<Build> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Logistics.ID,"hall_build"));
        public Type<Build> type(){return TYPE;}
        void write(FriendlyByteBuf b){b.writeUUID(id);b.writeBlockPos(delta);b.writeEnum(rotation);b.writeBoolean(tower);}
        static Build read(FriendlyByteBuf b){return new Build(b.readUUID(),b.readBlockPos(),b.readEnum(Rotation.class),b.readBoolean());}
        static void handle(Build b,IPayloadContext ctx){
            ctx.enqueueWork(()->{if(ctx.player() instanceof ServerPlayer p)b.place(p);});
        }
        void place(ServerPlayer p){
            var session=sessions.get(p);
            if(session==null||!id.equals(session.id))return;
            var source=session.barn;
            var l=p.serverLevel();
            var root=source.getBlockPos();
            if(source.refund||source.revision!=session.revision||!source.allowed(p)||!p.mayBuild()||source.built||!l.mayInteract(p,root)||!p.isAlive()||p.isSpectator()||source.getLevel()!=l||source.isRemoved()||!l.hasChunkAt(root)
                ||l.getBlockEntity(root)!=source||p.distanceToSqr(Vec3.atCenterOf(root))>64*64
                ||l.getGameTime()>session.expires
                ||delta.distSqr(BlockPos.ZERO)>PLACEMENT_LIMIT_SQR||!p.getMainHandItem().isEmpty()){
                p.displayClientMessage(Component.literal("Check access, empty your hand and reopen the preview."),true);
                return;
            }
            var initial=Hall.find(l,root);
            if(initial==null){
                p.displayClientMessage(Component.literal("Restore three 5×5 corner foundations"),true);
                return;
            }
            sessions.remove(p);
            source.planned=new Hall(root.offset(delta),rotation).layout(tower);
            if(source.owner==null)source.owner=p.getUUID();
            source.revision++;
            source.sync();
            PacketDistributor.sendToPlayer(p,new Open(id,root,true,null));
            HallConstruction.open(p,source);
        }
    }
}
