package com.cawfee83.logistics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;

/** Spruce post with an exterior notice board. No item, inventory or extra footprint. */
final class RequestBoard extends Logistics.Panel {
    static final BooleanProperty ACTIVE=BlockStateProperties.LIT;
    RequestBoard(){
        registerDefaultState(defaultBlockState().setValue(FACE,Direction.NORTH).setValue(ACTIVE,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACE,ACTIVE);}
    static boolean oldPost(BlockState s){return s==Blocks.SPRUCE_LOG.defaultBlockState();}
    static void refresh(ServerLevel level,Warehouse.Record home){
        var hall=home.hall();
        var pos=hall.board();
        if(!level.hasChunkAt(pos))return;
        var state=level.getBlockState(pos);
        if(!(state.getBlock() instanceof RequestBoard)&&!oldPost(state))return;
        if(HallProtection.get(level).owner(level,pos)!=home)return;
        boolean active=home.crew.orders.recorded();
        var desired=Logistics.BOARD.get().defaultBlockState()
            .setValue(FACE,hall.rotation().rotate(Direction.NORTH)).setValue(ACTIVE,active);
        if(state!=desired)level.setBlock(pos,desired,Block.UPDATE_CLIENTS|Block.UPDATE_SUPPRESS_DROPS);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level level,BlockPos pos,Player p,BlockHitResult hit){
        if(hit.getDirection()!=s.getValue(FACE))return InteractionResult.PASS;
        if(level instanceof ServerLevel server&&p instanceof ServerPlayer sp){
            var home=HallProtection.get(server).owner(server,pos);
            if(home==null||!home.hall().board().equals(pos)||!server.mayInteract(p,pos))return InteractionResult.FAIL;
            sp.openMenu(new SimpleMenuProvider((id,inv,user)->new WarehouseMenu(id,inv,home,true),
                Component.literal("Warehouse Controller")),buf->{buf.writeBlockPos(home.getBlockPos());buf.writeBoolean(true);});
        }
        return InteractionResult.SUCCESS;
    }
}
