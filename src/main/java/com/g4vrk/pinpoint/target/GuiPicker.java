package com.g4vrk.pinpoint.target;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Picks front-to-back in scaled GUI coordinates, including nested widget containers.
 */
final class GuiPicker {

    private GuiPicker() {

    }

    static @Nullable Target pick(
            final @NotNull Minecraft client,
            final @Nullable Screen screen,
            final int x,
            final int y,
            final @NotNull Map<String, String> details
    ) {

        final Target tooltip = GuiCapture.tooltip(screen, x, y, details);
        if (tooltip != null) {
            return tooltip;
        }

        if (screen != null) {
            final Target widget = widget(screen, x, y, details);
            if (widget != null) {
                return widget;
            }

            if (screen instanceof AbstractContainerScreen<?> container && screen instanceof ContainerOrigin origin) {
                for (final Slot slot : container.getMenu().slots) {
                    final int left = origin.pinpointLeft() + slot.x;
                    final int top = origin.pinpointTop() + slot.y;
                    if (slot.isActive() && x >= left - 1 && x < left + 17 && y >= top - 1 && y < top + 17) {
                        details.put("slot", Integer.toString(slot.index));
                        details.put("containerSlot", Integer.toString(slot.getContainerSlot()));
                        details.put("container", slot.container.getClass().getName());
                        final String label = ItemDetails.describe(slot.getItem(), details);
                        return new Target("slot", label, left, top, 16, 16, details, null, "");
                    }
                }
            }

            if (!(screen instanceof ChatScreen)) {
                return null;
            }
        }

        if (client.level == null || client.player == null || client.gui.hud.isHidden()) {
            return null;
        }

        final Target line = GuiCapture.hud(x, y, details);
        if (line != null) {
            return line;
        }

        final Window window = client.getWindow();
        final int left = window.getGuiScaledWidth() / 2 - 90;
        final int top = window.getGuiScaledHeight() - 22;
        if (x >= left && x < left + 180 && y >= top && y < top + 22 && !client.player.isSpectator()) {
            final int index = (x - left) / 20;
            final Inventory inventory = client.player.getInventory();
            details.put("slot", Integer.toString(index));
            details.put("selected", Boolean.toString(inventory.getSelectedSlot() == index));
            final String label = ItemDetails.describe(inventory.getItem(index), details);
            return new Target("hotbar", label, left + index * 20, top, 20, 22, details, null, "");
        }

        return null;

    }

    private static @Nullable Target widget(
            final @NotNull ContainerEventHandler parent,
            final int x,
            final int y,
            final @NotNull Map<String, String> details
    ) {

        final List<? extends GuiEventListener> children = parent.children();
        for (final GuiEventListener child : children.reversed()) {
            if (child instanceof AbstractWidget widget && !widget.visible) {
                continue;
            }

            final ScreenRectangle bounds = child.getRectangle();
            if (!bounds.containsPoint(x, y) && !child.isMouseOver(x, y)) {
                continue;
            }

            if (child instanceof ContainerEventHandler nested) {
                final Target inner = widget(nested, x, y, details);
                if (inner != null) {
                    return inner;
                }
            }

            if (child instanceof AbstractWidget widget) {
                final String label = widget.getMessage().getString();
                details.put("widget", widget.getClass().getName());
                details.put("active", Boolean.toString(widget.active));
                details.put("focused", Boolean.toString(widget.isFocused()));
                return new Target("widget", label.isBlank() ? widget.getClass().getSimpleName() : label,
                        bounds.left(), bounds.top(), bounds.width(), bounds.height(), details, null, "");
            }
        }

        return null;

    }

}
