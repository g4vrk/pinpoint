package com.g4vrk.pinpoint.chat;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Inclusive block coordinates. Only the enclosing box crosses the bridge.
 */
public record Region(@NotNull String dimension, @NotNull List<Integer> min, @NotNull List<Integer> max) {

    private static final GizmoStyle STYLE = GizmoStyle.strokeAndFill(0xff44efd4, 2.5f, 0x2244efd4);

    public Region {

        if (dimension == null || dimension.isBlank()) {
            throw new IllegalArgumentException();
        }
        min = List.copyOf(min);
        max = List.copyOf(max);
        if (min.size() != 3 || max.size() != 3) {
            throw new IllegalArgumentException();
        }
        for (int i = 0; i < 3; i++) {
            final int limit = i == 1 ? 2048 : 30000000;
            if (min.get(i) < -limit || max.get(i) > limit || min.get(i) > max.get(i)) {
                throw new IllegalArgumentException();
            }
        }

    }

    /**
     * Axiom 6.2.1 exposes selection bounds on its internal interface only.
     */
    public static @Nullable Region selection(final @NotNull String dimension) {

        if (!FabricLoader.getInstance().isModLoaded("axiom")) {
            return null;
        }
        try {
            final Class<?> selection = Class.forName("com.moulberry.axiom.clipboard.Selection");
            final Class<?> buffer = Class.forName("com.moulberry.axiom.clipboard.SelectionBuffer");
            final Object current = selection.getMethod("getSelectionBuffer").invoke(null);
            if (current == null || Boolean.TRUE.equals(buffer.getMethod("isEmpty").invoke(current))) {
                return null;
            }
            final BlockPos from = (BlockPos) buffer.getMethod("min").invoke(current);
            final BlockPos to = (BlockPos) buffer.getMethod("max").invoke(current);
            return new Region(dimension, point(from), point(to));
        } catch (final ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            return null;
        }

    }

    private static @NotNull List<Integer> point(final @NotNull BlockPos pos) {

        return List.of(pos.getX(), pos.getY(), pos.getZ());

    }

    public void highlight(final @NotNull Minecraft client) {

        if (client.level == null || !dimension.equals(client.level.dimension().identifier().toString())) {
            return;
        }
        try (final Gizmos.TemporaryCollection ignored = client.collectPerTickGizmos()) {
            final AABB box = new AABB(min.get(0), min.get(1), min.get(2), max.get(0) + 1, max.get(1) + 1, max.get(2) + 1);
            Gizmos.cuboid(box, STYLE).setAlwaysOnTop();
        }

    }

}
