package com.cawfee83.logistics;

import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
    static final DeferredRegister<EntityType<?>> MOBS=DeferredRegister.create(Registries.ENTITY_TYPE,ID);
    static final DeferredHolder<EntityType<?>,EntityType<Courier>> COURIER=MOBS.register("courier",
        ()->EntityType.Builder.<Courier>of(Courier::new,MobCategory.CREATURE).sized(.6f,1.85f)
            .clientTrackingRange(8).noSave().noSummon().build(ID+":courier"));
    static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,ID);
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,ID);
    static final DeferredRegister<BlockEntityType<?>> ENTITIES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ID);
    static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,ID);
    static final DeferredHolder<Block,Mailbox> MAIL=BLOCKS.register("mailbox",Mailbox::new);
    static final DeferredHolder<Item,BlockItem> MAIL_ITEM=ITEMS.register("mailbox",()->new BlockItem(MAIL.get(),new Item.Properties()));
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<Mailbox.Post>> MAIL_DATA=ENTITIES.register("mailbox",
        ()->BlockEntityType.Builder.of(Mailbox.Post::new,MAIL.get()).build(null));
    static final DeferredHolder<Block,Warehouse> CONTROL=BLOCKS.register("warehouse_controller",Warehouse::new);
    static final DeferredHolder<Block,RequestBoard> BOARD=BLOCKS.register("request_board",RequestBoard::new);
    static final DeferredHolder<Block,Panel> RACK=BLOCKS.register("rack",Panel::new);
    static final DeferredHolder<Block,Hook> STAND=BLOCKS.register("station",Hook::new);
    static final DeferredHolder<Item,Item> PACK=ITEMS.register("courier_backpack",()->new Item(new Item.Properties().stacksTo(1)));
    static final DeferredHolder<Item,BlockItem> KIT=ITEMS.register("warehouse_controller",()->new BlockItem(CONTROL.get(),new Item.Properties()));
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<Warehouse.Record>> DATA=ENTITIES.register("warehouse_controller",
        ()->BlockEntityType.Builder.of(Warehouse.Record::new,CONTROL.get()).build(null));
    static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(Registries.MENU,ID);
    static final DeferredHolder<MenuType<?>,MenuType<PackMenu>> PACK_MENU=MENUS.register("courier_pack",
        ()->IMenuTypeExtension.create(PackMenu::new));
    static final DeferredHolder<MenuType<?>,MenuType<MailMenu>> MAIL_MENU=MENUS.register("mailbox",
        ()->IMenuTypeExtension.create(MailMenu::new));
    static final DeferredHolder<MenuType<?>,MenuType<HallConstruction>> CONSTRUCTION=MENUS.register("hall_construction",
        ()->IMenuTypeExtension.create(HallConstruction::new));
    static final DeferredHolder<MenuType<?>,MenuType<RequestMenu>> REQUEST_MENU=MENUS.register("request_board",
        ()->IMenuTypeExtension.create(RequestMenu::new));
    static final DeferredHolder<MenuType<?>,MenuType<WarehouseMenu>> MENU=MENUS.register("warehouse_controller",
        ()->IMenuTypeExtension.create(WarehouseMenu::new));
    static {
        TABS.register(ID,()->CreativeModeTab.builder().title(Component.literal("MAD: Logistics"))
            .icon(()->new ItemStack(KIT.get())).displayItems((p,o)->{o.accept(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mad_core","corner_foundation")));
                o.accept(KIT.get());o.accept(PACK.get());o.accept(MAIL_ITEM.get());}).build());
    }
    public Logistics(IEventBus bus) {
        HallConstruction.registerSites();
        com.cawfee83.mad_core.logistics.WorkerOrders.install(WorkerMail::review);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ItemHints::append);
        bus.addListener(Placement::register);
        MOBS.register(bus);
        bus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e)->
            e.put(COURIER.get(),Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED,.27)
                .add(Attributes.FOLLOW_RANGE,40).add(Attributes.MAX_HEALTH,20).build()));
        HallProtection.register();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MailDirectory::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Logistics::protectController);
        BLOCKS.register(bus);ITEMS.register(bus);ENTITIES.register(bus);TABS.register(bus);MENUS.register(bus);
    }

    private static void protectController(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event){
        if(event.getState().is(CONTROL.get())&&event.getLevel().getBlockEntity(event.getPos()) instanceof Warehouse.Record data
            &&(data.built||data.refund||!data.allowed(event.getPlayer()))){
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(Component.literal(data.built?"Dismantle the hall first":
                data.refund?"Collect the refund first":"Only the builder can cancel this plan"),true);
        }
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
            if(l instanceof net.minecraft.server.level.ServerLevel level&&p.mayBuild()&&l.mayInteract(p,pos)&&!s.getValue(PACKED)){
                var home=HallProtection.get(level).owner(level,pos);
                if(home==null)return ItemInteractionResult.FAIL;
                int i=Crew.station(home.hall(),pos);
                if(i<0||home.crew.away(i)){
                    p.displayClientMessage(Component.literal("This station already has a backpack"),true);
                }else if(l.setBlockAndUpdate(pos,s.setValue(PACKED,true))){
                    home.crew.reset(home,i);
                    stack.consume(1,p);
                }
            }
            return ItemInteractionResult.SUCCESS;
        }
        @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
            if(l instanceof net.minecraft.server.level.ServerLevel level&&p.mayBuild()&&l.mayInteract(p,pos)&&p.getMainHandItem().isEmpty()){
                var home=HallProtection.get(level).owner(level,pos);
                if(home==null)return InteractionResult.FAIL;
                int i=Crew.station(home.hall(),pos);
                if(i<0)return InteractionResult.FAIL;
                String message=null;
                if(home.crew.away(i)){
                    home.crew.recall(home,i);
                    message=Shift.NAMES[i]+" recalled • wait for the backpack";
                }else if(i==0){
                    home.crew.resume(home,i);
                    message="Starter station active • backpack stays with the hall";
                }else if(s.getValue(PACKED)&&l.setBlockAndUpdate(pos,s.setValue(PACKED,false))){
                    home.crew.reset(home,i);
                    var pack=new ItemStack(PACK.get());
                    if(!p.addItem(pack))p.drop(pack,false);
                }else message="Equip a Courier’s Backpack to recruit "+Shift.NAMES[i];
                if(message!=null)p.displayClientMessage(Component.literal(message),true);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
