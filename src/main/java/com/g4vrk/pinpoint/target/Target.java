package com.g4vrk.pinpoint.target;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Immutable annotation snapshot. GUI bounds start at the top left.
 * World hits retain their position even if the object later disappears.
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
        @NotNull String dimension
) {

    public Target {

        details = Map.copyOf(details);

    }

}
