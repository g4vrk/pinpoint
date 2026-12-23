package com.g4vrk.pinpoint.target;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.lang.ref.WeakReference;

/**
 * Copies camera-relative matrices before Minecraft reuses its render state.
 */
public final class WorldView {

    private static WeakReference<ClientLevel> level = new WeakReference<>(null);
    private static final Matrix4f clip = new Matrix4f();
    private static final Matrix4f projection = new Matrix4f();
    private static final PoseStack effects = new PoseStack();
    private static final CameraRevision VIEW = new CameraRevision();
    private static boolean adjusted;
    private static boolean ready;
    private static Vec3 camera = Vec3.ZERO;
    private static float partialTick;
    private static float depth;
    private static boolean firstPerson;

    private WorldView() {

    }

    static void init() {

        LevelExtractionEvents.END_EXTRACTION.register(context -> {

            HologramPicker.beginFrame();
            final CameraRenderState state = context.levelState().cameraRenderState;
            final boolean changedLevel = level.get() != context.level();
            VIEW.update(state, changedLevel);
            if (changedLevel) {
                level = new WeakReference<>(context.level());
                ready = false;
                adjusted = false;
            }

            if (state.initialized && context.gameRenderer() instanceof Effects renderer) {
                prepare(renderer, state, context.gameRenderer().gameRenderState().optionsRenderState, context.levelState().playerRenderState);
            }
            capture(state, context.levelState().worldPartialTicks);
            adjusted = false;

        });

        LevelRenderEvents.BEFORE_RENDER_PASS.register(context -> {

            capture(context.levelState().cameraRenderState, context.levelState().worldPartialTicks);
            adjusted = false;

        });

    }

    /**
     * Identifies the current camera view even while the editor is closed.
     */
    public static long revision() {

        return VIEW.value();

    }

    /**
     * GUI extraction precedes the world pass. Apply the same camera effects to this frame's
     * perspective for GUI pins before the GPU projection becomes available.
     */
    private static void prepare(
            final @NotNull Effects renderer,
            final @NotNull CameraRenderState state,
            final @NotNull OptionsRenderState options,
            final @NotNull PlayerRenderState player
    ) {

        projection.set(state.projectionMatrix);
        effects.setIdentity();
        renderer.pinpointEffects(state, effects, options.bobView);
        projection.mul(effects.last().pose());

        final float intensity = Math.max(player.portalEffectIntensity, player.nauseaEffectIntensity) * options.screenEffectScale * options.screenEffectScale;
        if (intensity > 0.0F) {
            final float scale = 5.0F / (intensity * intensity + 5.0F) - intensity * 0.04F;
            final float angle = player.spinningEffectAngle * Mth.DEG_TO_RAD;
            final float axis = Mth.SQRT_OF_TWO * 0.5F;
            projection.rotate(angle, 0.0F, axis, axis).scale(1.0F / (scale * scale), 1.0F, 1.0F).rotate(-angle, 0.0F, axis, axis);
        }
        adjusted = true;

    }

    /**
     * Receives the final perspective matrix, including hurt, view bobbing and portal effects.
     */
    public static void perspective(final @NotNull Matrix4f matrix) {

        projection.set(matrix);
        adjusted = true;

    }

    private static void capture(final @NotNull CameraRenderState state, final float tick) {

        ready = state.initialized && !state.isPanoramicMode;
        if (!ready) {
            return;
        }

        camera = state.pos;
        depth = state.depthFar;
        firstPerson = state.isFirstPerson;
        partialTick = tick;
        clip.set(adjusted ? projection : state.projectionMatrix).mul(state.viewRotationMatrix);

    }

    static @Nullable Point project(final @NotNull Minecraft client, final @NotNull Target target) {

        final ClientLevel current = client.level;
        if (!available(current) || !target.dimension().equals(current.dimension().identifier().toString())) {
            return null;
        }

        final Vec3 world = target.tracking() == null ? target.world() : target.tracking().resolve(current, partialTick);
        if (world == null || world.distanceToSqr(camera) > depth * depth) {
            return null;
        }
        final Point point = project(world);
        final Entity viewer = client.getCameraEntity();
        if (point == null || viewer == null) {
            return null;
        }
        final BlockHitResult hit = current.clip(new ClipContext(camera, world, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer));
        return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(world) < 1.0E-6 ? point : null;

    }

    /**
     * Projects one corner of a selection outline in the current dimension.
     */
    public static @Nullable Point project(final @NotNull Vec3 world) {

        final Window window = Minecraft.getInstance().getWindow();
        return project(world.subtract(camera), clip, window.getGuiScaledWidth(), window.getGuiScaledHeight());

    }

    static @Nullable Point project(
            final @NotNull Vec3 offset,
            final @NotNull Matrix4f transform,
            final int width,
            final int height
    ) {

        final Vector4f point = transform.transform(new Vector4f((float) offset.x, (float) offset.y, (float) offset.z, 1.0F));
        if (!point.isFinite() || point.w <= 0.0F || Math.abs(point.x) > point.w || Math.abs(point.y) > point.w) {
            return null;
        }

        final int x = (int) ((1.0 + point.x / point.w) * width * 0.5);
        final int y = (int) ((1.0 - point.y / point.w) * height * 0.5);
        return new Point(Math.min(width - 1, x), Math.min(height - 1, y), offset.length());

    }

    static @Nullable Ray ray(final @NotNull Minecraft client, final int x, final int y) {

        if (!available(client.level)) {
            return null;
        }

        final Window window = client.getWindow();
        final float u = 2.0F * (x + 0.5F) / window.getGuiScaledWidth() - 1.0F;
        final float v = 1.0F - 2.0F * (y + 0.5F) / window.getGuiScaledHeight();
        final Matrix4f inverse = new Matrix4f(clip).invert();
        final Vector3f near = inverse.transformProject(new Vector3f(u, v, 1.0F));
        final Vector3f far = inverse.transformProject(new Vector3f(u, v, 0.5F));

        if (!near.isFinite() || !far.isFinite()) {
            return null;
        }

        final Vec3 a = new Vec3(near);
        final Vec3 b = new Vec3(far);
        final Vec3 direction = b.subtract(a).normalize();
        final Vec3 start = camera.add(a);
        return new Ray(start, start.add(direction.scale(depth)), partialTick, firstPerson);

    }

    private static boolean available(final @Nullable ClientLevel current) {

        return ready && current != null && level.get() == current;

    }

    /**
     * A visible segment of the cursor ray in absolute world coordinates.
     */
    record Ray(@NotNull Vec3 start, @NotNull Vec3 end, float tick, boolean firstPerson) {

    }

    /**
     * Bridge to the vanilla camera transformations used during world rendering.
     */
    public interface Effects {

        /**
         * Applies vanilla damage tilt and optional view bobbing.
         */
        void pinpointEffects(final @NotNull CameraRenderState camera, final @NotNull PoseStack pose, final boolean bob);

    }

}
