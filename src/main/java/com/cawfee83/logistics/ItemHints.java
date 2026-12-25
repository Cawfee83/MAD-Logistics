package com.cawfee83.logistics;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Keep the original name and any player or third-party lore intact. */
final class ItemHints {
    private ItemHints() {}

    static void append(ItemTooltipEvent event) {
        var id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (id == null || !id.getNamespace().equals("mad_logistics")) return;
        var tip = event.getToolTip();
        String purpose = switch (id.getPath()) {
            case "warehouse_controller" -> "Couriers store goods and deliver supplies.";
            case "mailbox" -> "Connects a worker to courier deliveries.";
            case "courier_backpack" -> "Lets a courier carry goods between workers.";
            default -> null;
        };
        if (purpose == null) return;
        tip.add(Component.translatableWithFallback("tooltip.mad_logistics." + id.getPath() + ".purpose",
            purpose).withStyle(ChatFormatting.YELLOW));
        switch (id.getPath()) {
            case "warehouse_controller" -> {
                tip.add(Component.translatableWithFallback("tooltip.mad_logistics.warehouse_controller.action",
                    "5×5 square · Controller + 3 Corner Foundations").withStyle(ChatFormatting.AQUA));
                tip.add(Component.translatableWithFallback("tooltip.mad_logistics.warehouse_controller.detail",
                    "Sneak + right-click with an empty hand to preview.").withStyle(ChatFormatting.GRAY));
            }
            case "mailbox" -> {
                tip.add(Component.translatableWithFallback("tooltip.mad_logistics.mailbox.action",
                    "Place in a worker’s Home zone.").withStyle(ChatFormatting.AQUA));
                tip.add(Component.translatableWithFallback("tooltip.mad_logistics.mailbox.detail",
                    "Right-click to check mail. Blue flame means pickup.").withStyle(ChatFormatting.GRAY));
            }
            case "courier_backpack" -> {
                tip.add(Component.translatableWithFallback("tooltip.mad_logistics.courier_backpack.action",
                    "Right-click a warehouse hook to hang the pack.").withStyle(ChatFormatting.AQUA));
            }
        }
    }
}
