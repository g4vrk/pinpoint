package com.g4vrk.pinpoint.target;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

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
     * Captures the vanilla crosshair independently of the cursor used to place pins.
     */
    public static @NotNull Map<String, String> crosshair(final @NotNull Minecraft client) {

        final Map<String, String> details = new LinkedHashMap<>();
        if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && client.level != null) {
            details.put("kind", "block");
            details.put("block", BuiltInRegistries.BLOCK.getKey(client.level.getBlockState(hit.getBlockPos()).getBlock()).toString());
            details.put("position", hit.getBlockPos().toShortString());
        } else if (client.hitResult instanceof EntityHitResult hit) {
            final Entity entity = hit.getEntity();
            details.put("kind", "entity");
            EntityIdentity.describe(entity, details);
            details.put("position", entity.blockPosition().toShortString());
            if (entity instanceof ItemEntity item) {
                details.put("item", BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).toString());
            }
        }
        return details;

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
