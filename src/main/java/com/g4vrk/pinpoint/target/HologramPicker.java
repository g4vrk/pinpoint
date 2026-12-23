package com.g4vrk.pinpoint.target;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Display.BlockDisplay;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Display origins can lie far outside the drawn model. Build a lazy, frame-local
 * set of transformed bounds once for all cursor rays, including lasso probes.
 */
final class HologramPicker {

    private static final List<Bounds> VISIBLE = new ArrayList<>();
    private static boolean ready;

    private HologramPicker() {

    }

    static void beginFrame() {

        VISIBLE.clear();
        ready = false;

    }

    static boolean supports(final @NotNull Entity entity) {

        return entity instanceof Display || entity instanceof ArmorStand stand
                && (stand.isInvisible() || stand.isMarker()) && stand.hasCustomName();

    }

    static @NotNull List<Bounds> visible(final @NotNull ClientLevel level, final WorldView.@NotNull Ray ray) {

        if (!ready) {
            ready = true;
            for (final Entity entity : level.entitiesForRendering()) {
                if (!supports(entity) || entity.isRemoved() || !entity.isAlive()
                        || !entity.shouldRenderAtSqrDistance(entity.distanceToSqr(ray.start()))) {
                    continue;
                }
                final AABB box = bounds(entity, ray.tick());
                if (box != null) {
                    VISIBLE.add(new Bounds(entity.getId(), box));
                }
            }
        }
        return VISIBLE;

    }

    private static @Nullable AABB bounds(final @NotNull Entity entity, final float tick) {

        final Minecraft client = Minecraft.getInstance();
        final Camera camera = client.gameRenderer.mainCamera();
        final Vec3 position = entity.getPosition(tick);
        if (!(entity instanceof Display display)) {
            final Vec3 attachment = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getYRot(tick));
            final Vec3 base = attachment == null ? position.add(0, entity.getBbHeight(), 0) : position.add(attachment);
            final float width = Math.max(0.15f, client.font.width(entity.getName()) * 0.0125f);
            return transformed(base.add(0, 0.5, 0), orientation(camera.yRot() - 180, -camera.xRot()),
                    -width, -0.28f, -0.08f, width, 0.05f, 0.08f);
        }

        final Display.RenderState state = display.renderState();
        if (state == null) {
            return null;
        }
        final float yaw = switch (state.billboardConstraints()) {
            case FIXED, HORIZONTAL -> entity.getYRot(tick);
            case VERTICAL, CENTER -> camera.yRot() - 180;
        };
        final float pitch = switch (state.billboardConstraints()) {
            case FIXED, VERTICAL -> entity.getXRot(tick);
            case HORIZONTAL, CENTER -> -camera.xRot();
        };
        final Matrix4f model = orientation(yaw, pitch)
                .mul(state.transformation().get(display.calculateInterpolationProgress(tick)).getMatrix());
        if (display instanceof TextDisplay text && text.textRenderState() != null) {
            final TextDisplay.CachedInfo lines = text.cacheDisplay(HologramPicker::split);
            final float width = (lines.width() + 2) * 0.0125f;
            return transformed(position, model, -width, 0, -0.04f, width, lines.lines().size() * 0.25f, 0.04f);
        }
        if (display instanceof BlockDisplay block && block.blockRenderState() != null && !block.blockRenderState().blockState().isAir()) {
            return transformed(position, model, 0, 0, 0, 1, 1, 1);
        }
        if (display instanceof ItemDisplay item && item.itemRenderState() != null && !item.itemRenderState().itemStack().isEmpty()) {
            return transformed(position, model, -0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f);
        }
        return null;

    }

    private static @NotNull Matrix4f orientation(final float yaw, final float pitch) {

        return new Matrix4f().rotationYXZ((float) Math.toRadians(-yaw), (float) Math.toRadians(pitch), 0);

    }

    private static @Nullable AABB transformed(
            final @NotNull Vec3 origin,
            final @NotNull Matrix4f model,
            final float x,
            final float y,
            final float z,
            final float endX,
            final float endY,
            final float endZ
    ) {

        final Vector3f min = new Vector3f();
        final Vector3f max = new Vector3f();
        model.transformAab(x, y, z, endX, endY, endZ, min, max);
        if (!min.isFinite() || !max.isFinite()) {
            return null;
        }
        return new AABB(min.x, min.y, min.z, max.x, max.y, max.z).move(origin).inflate(0.025);

    }

    private static TextDisplay.@NotNull CachedInfo split(final @NotNull Component text, final int width) {

        final Font font = Minecraft.getInstance().font;
        final List<TextDisplay.CachedLine> lines = new ArrayList<>();
        int longest = 0;
        for (final FormattedCharSequence line : font.split(text, width)) {
            final int size = font.width(line);
            longest = Math.max(longest, size);
            lines.add(new TextDisplay.CachedLine(line, size));
        }
        return new TextDisplay.CachedInfo(lines, longest);

    }

    static @NotNull String describe(final @NotNull Entity entity, final @Nullable Map<String, String> details) {

        final String label;
        if (entity instanceof TextDisplay text && text.textRenderState() != null) {
            label = text.textRenderState().text().getString(4096);
        } else if (entity instanceof ItemDisplay item && item.itemRenderState() != null) {
            label = details == null ? item.itemRenderState().itemStack().getHoverName().getString(256)
                    : ItemDetails.describe(item.itemRenderState().itemStack(), details);
        } else if (entity instanceof BlockDisplay block && block.blockRenderState() != null) {
            final BlockState state = block.blockRenderState().blockState();
            if (details != null) {
                details.put("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
                details.put("blockstate", state.toString());
            }
            label = state.getBlock().getName().getString(256);
        } else {
            label = entity.getName().getString(4096);
        }
        if (details != null) {
            details.put("text", label);
            if (entity.getCustomName() != null) {
                details.put("customName", entity.getCustomName().getString(4096));
            }
        }
        return label;

    }

    record Bounds(int id, @NotNull AABB box) {

    }

}
