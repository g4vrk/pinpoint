package com.g4vrk.pinpoint.target;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Keeps the original hit for reports and optional live tracking for the editor.
 * Tracking data stays out of the exported details.
 */
public record Target(
        @NotNull String kind,
        @NotNull String label,
        int x,
        int y,
        int width,
        int height,
        @NotNull Map<String, String> details,
        @Nullable Vec3 world,
        @NotNull String dimension,
        @Nullable AABB volume,
        @Nullable WorldAnchor tracking
) {

    public Target(
            final @NotNull String kind,
            final @NotNull String label,
            final int x,
            final int y,
            final int width,
            final int height,
            final @NotNull Map<String, String> details,
            final @Nullable Vec3 world,
            final @NotNull String dimension,
            final @Nullable AABB volume
    ) {

        this(kind, label, x, y, width, height, details, world, dimension, volume, null);

    }

    public Target(
            final @NotNull String kind,
            final @NotNull String label,
            final int x,
            final int y,
            final int width,
            final int height,
            final @NotNull Map<String, String> details,
            final @Nullable Vec3 world,
            final @NotNull String dimension
    ) {

        this(kind, label, x, y, width, height, details, world, dimension, null);

    }

    public Target {

        details = Map.copyOf(details);

    }

}
