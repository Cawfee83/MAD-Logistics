package com.cawfee83.logistics;

import java.util.List;
import com.cawfee83.mad_core.construction.*;
import com.cawfee83.mad_core.construction.ConstructionKit.Material;
import com.cawfee83.mad_core.construction.ConstructionMenu.Status;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

final class HallConstruction extends ConstructionMenu {
    // The design owns its costs. Each future layout can supply a different recipe.
    static final List<Material> HALL = List.of(
        new Material("Any logs", Items.OAK_LOG, 48, s -> s.is(ItemTags.LOGS)),
        new Material("Any planks", Items.SPRUCE_PLANKS, 96, s -> s.is(ItemTags.PLANKS)),
        new Material("Cobblestone", Items.COBBLESTONE, 64),
        new Material("Glass", Items.GLASS, 16),
        new Material("Iron ingots", Items.IRON_INGOT, 8),
        new Material("Any wool", Items.CYAN_WOOL, 12, s -> s.is(ItemTags.WOOL)));

    HallConstruction(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, (Site)null);
    }
    private HallConstruction(int id, Inventory inv, Site site) {
        super(Logistics.CONSTRUCTION.get(), id, inv, HALL, site);
    }
    static void open(ServerPlayer player, Warehouse.Record data) {
        var site = new Project(player, data);
        if (site.valid(player)) player.openMenu(new SimpleMenuProvider(
            (id, inv, user) -> new HallConstruction(id, inv, site), Component.literal("Distribution Hall • Construction")));
    }
    private static final class Project implements Site {
        final ServerPlayer player;
        final Warehouse.Record data;
        final int revision;
        long next;
        Status cached = Status.CHECKING;
        Project(ServerPlayer player, Warehouse.Record data) {
            this.player = player;
            this.data = data;
            revision = data.revision;
        }
        public boolean valid(Player p) {
            var l = player.serverLevel();
            var pos = data.getBlockPos();
            return p == player && p.isAlive() && p.mayBuild() && !p.isSpectator() && !data.isRemoved() && data.getLevel() == l
                && l.hasChunkAt(pos) && l.getBlockEntity(pos) == data && l.mayInteract(p, pos)
                && p.distanceToSqr(Vec3.atCenterOf(pos)) <= 4096 && !data.built && revision == data.revision
                && data.allowed(p) && (data.planned != null || data.refund);
        }
        public ConstructionKit kit() { return data.kit; }
        public void changed() { data.setChanged(); }
        public Status status() {
            if (data.refund) return Status.REFUND;
            if (!valid(player)) return Status.CHECKING;
            long now = player.serverLevel().getGameTime();
            if (now >= next) {
                next = now + 20;
                var initial = Hall.find(player.serverLevel(), data.getBlockPos());
                cached = initial == null ? Status.FOUNDATION :
                    Warehouse.change(player, data, data.planned, initial, true) == null ? Status.CLEAR : Status.BLOCKED;
            }
            return cached;
        }
        public void action(int button) {
            if (!valid(player)) return;
            if (button == CANCEL) {
                data.planned = null;
                data.kit.collect(player.getInventory());
                data.refund = !data.kit.empty();
                if (!data.refund) {
                    data.owner = null;
                    data.revision++;
                    player.closeContainer();
                }
                data.sync();
                return;
            }
            if (data.refund) return;
            var initial = Hall.find(player.serverLevel(), data.getBlockPos());
            if (initial == null) return;
            if (button == MOVE) {
                player.closeContainer();
                Placement.open(player, data);
            } else if (button == BUILD && data.kit.complete()) {
                String message = Warehouse.change(player, data, data.planned, initial, false);
                if (data.built || data.isRemoved()) player.closeContainer();
                else next = 0;
                player.displayClientMessage(Component.literal(message), true);
            }
        }
    }
}
