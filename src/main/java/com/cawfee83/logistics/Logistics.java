package com.cawfee83.logistics;

import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.*;

@Mod(Logistics.ID)
public final class Logistics {
    public static final String ID="mad_logistics";
    static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,ID);
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,ID);
    static final DeferredRegister<BlockEntityType<?>> ENTITIES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ID);
    static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,ID);
    static final DeferredHolder<Block,Warehouse> CONTROL=BLOCKS.register("warehouse_controller",Warehouse::new);
    static final DeferredHolder<Block,Panel> RACK=BLOCKS.register("rack",Panel::new);
    static final DeferredHolder<Block,Hook> STAND=BLOCKS.register("station",Hook::new);
    static final DeferredHolder<Item,Item> PACK=ITEMS.register("courier_backpack",()->new Item(new Item.Properties().stacksTo(1)));
    static final DeferredHolder<Item,BlockItem> KIT=ITEMS.register("warehouse_controller",()->new BlockItem(CONTROL.get(),new Item.Properties()));
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<Warehouse.Record>> DATA=ENTITIES.register("warehouse_controller",
        ()->BlockEntityType.Builder.of(Warehouse.Record::new,CONTROL.get()).build(null));
    static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(Registries.MENU,ID);
    static final DeferredHolder<MenuType<?>,MenuType<WarehouseMenu>> MENU=MENUS.register("warehouse_controller",
        ()->IMenuTypeExtension.create(WarehouseMenu::new));
    static {
        TABS.register(ID,()->CreativeModeTab.builder().title(Component.literal("MAD: Logistics"))
            .icon(()->new ItemStack(KIT.get())).displayItems((p,o)->{o.accept(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mad_core","corner_foundation")));
                o.accept(KIT.get());o.accept(PACK.get());}).build());
    }
    public Logistics(IEventBus bus){
        bus.addListener(Placement::register);
        BLOCKS.register(bus);ITEMS.register(bus);ENTITIES.register(bus);TABS.register(bus);MENUS.register(bus);
    }

    static class Panel extends Block {
        static final DirectionProperty FACE=BlockStateProperties.HORIZONTAL_FACING;
        static final BooleanProperty RIGHT=BooleanProperty.create("right");
        Panel(){
            super(Properties.ofFullCopy(Blocks.IRON_BLOCK).pushReaction(PushReaction.BLOCK).strength(-1,3600000).noOcclusion());
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACE,RIGHT);}
        @Override protected BlockState rotate(BlockState s,Rotation r){return s.setValue(FACE,r.rotate(s.getValue(FACE)));}
    }
    static final class Hook extends Panel {
        static final BooleanProperty PACKED=BooleanProperty.create("packed");
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACE,PACKED);}
        @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level l,BlockPos pos,Player p,InteractionHand hand,BlockHitResult hit){
            if(!stack.is(PACK.get()))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if(!l.isClientSide&&p.mayBuild()&&l.mayInteract(p,pos)&&!s.getValue(PACKED)
                &&l.setBlockAndUpdate(pos,s.setValue(PACKED,true)))stack.consume(1,p);
            return ItemInteractionResult.SUCCESS;
        }
        @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
            if(!l.isClientSide&&p.mayBuild()&&l.mayInteract(p,pos)&&p.getMainHandItem().isEmpty()&&s.getValue(PACKED)
                &&l.setBlockAndUpdate(pos,s.setValue(PACKED,false))){
                var pack=new ItemStack(PACK.get());
                if(!p.addItem(pack))p.drop(pack,false);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
