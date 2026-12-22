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
        switch (id.getPath()) {
            case "warehouse_controller" -> {
                tip.add(Component.translatableWithFallback("tooltip.mad_logistics.warehouse_controller.line1",
                    "5×5 square · Controller + 3 Corner Foundations").withStyle(ChatFormatting.AQUA));
                tip.add(Component.translatableWithFallback("tooltip.mad_logistics.warehouse_controller.line2",
                    "Sneak + right-click empty-handed to preview.").withStyle(ChatFormatting.GRAY));
                tip.add(Component.translatableWithFallback("tooltip.mad_logistics.warehouse_controller.line3",
                    "Creative only. Confirm the plan to continue.").withStyle(ChatFormatting.GRAY));
            }
            case "mailbox" -> {
                tip.add(Component.translatableWithFallback("tooltip.mad_logistics.mailbox.line1",
                    "Place in a worker’s Home zone.").withStyle(ChatFormatting.AQUA));
                tip.add(Component.translatableWithFallback("tooltip.mad_logistics.mailbox.line2",
                    "Right-click to check mail. Blue flame means pickup.").withStyle(ChatFormatting.GRAY));
            }
            case "courier_backpack" -> {
                tip.add(Component.translatableWithFallback("tooltip.mad_logistics.courier_backpack.line1",
                    "Right-click a warehouse hook to hang the pack.").withStyle(ChatFormatting.AQUA));
            }
        }
    }
}
