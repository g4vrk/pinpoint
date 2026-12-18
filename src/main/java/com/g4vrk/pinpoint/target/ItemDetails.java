package com.g4vrk.pinpoint.target;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.StringJoiner;

/**
 * Converts a client-visible stack to strings without retaining mutable game objects.
 */
final class ItemDetails {

    private ItemDetails() {

    }

    static @NotNull String describe(final @NotNull ItemStack stack, final @NotNull Map<String, String> details) {

        if (stack.isEmpty()) {
            details.put("count", "0");
            return "Empty slot";
        }

        final String label = stack.getHoverName().getString();
        details.put("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        details.put("name", label);
        details.put("count", Integer.toString(stack.getCount()));

        final ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            final StringJoiner lines = new StringJoiner("\n");
            for (final Component line : lore.lines()) {
                lines.add(line.getString());
            }
            details.put("lore", lines.toString());
        }

        for (final TypedDataComponent<?> component : stack.getComponents()) {
            final String key = "component." + BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(component.type());
            details.put(key, component.value().toString());
        }
        return label;

    }

}
