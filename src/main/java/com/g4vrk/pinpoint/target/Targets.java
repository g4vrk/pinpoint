package com.g4vrk.pinpoint.target;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;

/**
 * Client-thread entry points for picking and projecting annotations.
 */
public final class Targets {

    private static boolean initialized;

    private Targets() {

    }

    /**
     * Registers the world camera and vanilla HUD extraction listeners once.
     */
    public static void init() {

        if (initialized) {
            return;
        }

        WorldView.init();
        GuiCapture.init();
        initialized = true;

    }

    /**
     * Picks the foremost target in GUI coordinates, preserving the original screen context.
     */
    public static @NotNull Target pick(final @Nullable Screen original, final int x, final int y) {

        return pick(original, x, y, true);

    }

    public static @NotNull Target pick(final @Nullable Screen original, final int x, final int y, final boolean snapshot) {

        final Minecraft client = Minecraft.getInstance();
        final LinkedHashMap<String, String> details = new LinkedHashMap<>();
        if (original != null) {
            details.put("screen", original.getClass().getName());
            details.put("title", original.getTitle().getString());
        }

        final Target gui = GuiPicker.pick(client, original, x, y, details);
        if (gui != null) {
            return gui;
        }

        if (original == null && client.level != null && client.player != null) {
            final Target hit = WorldPicker.pick(client, x, y, snapshot);
            if (hit != null) {
                return hit;
            }
        }

        final String title = details.getOrDefault("title", "");
        return new Target("point", title.isBlank() ? Component.translatable("pinpoint.area").getString() : title, x, y, 1, 1, details, null, "");

    }

    /**
     * Projects a fixed world pin without testing depth. Returns null outside the view or dimension.
     */
    public static @Nullable Point project(final @NotNull Target target) {

        return WorldView.project(Minecraft.getInstance(), target);

    }

}
