package com.g4vrk.pinpoint.ui.kit;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

/**
 * The only kit class that talks to the renderer. One surface per independent overlay, all of them
 * share one atlas. Drawing happens in framebuffer pixels, so the GUI scale never blurs anything.
 */
public final class GameSurface {

    private static final float REFERENCE = 960;
    private static final float SMALL = 720;
    private static final float ROOM = 480;

    private static @Nullable DynamicTexture texture;
    private static @Nullable Atlas atlas;

    private final Painter painter = new Painter(shared());

    /**
     * A recorded frame as one element of the vanilla GUI renderer.
     */
    private record Batch(
            @NotNull Painter.Frame frame,
            @NotNull Matrix3x2f pose,
            @NotNull TextureSetup textureSetup,
            @NotNull ScreenRectangle bounds
    ) implements GuiElementRenderState {

        @Override
        public void buildVertices(final @NotNull VertexConsumer consumer) {

            final float[] quads = frame.quads();
            for (int i = 0; i < frame.count(); i++) {
                final int at = i * Painter.Frame.STRIDE;
                final int color = frame.colors()[i];
                consumer.addVertexWith2DPose(pose, quads[at], quads[at + 1]).setUv(quads[at + 8], quads[at + 9]).setColor(color);
                consumer.addVertexWith2DPose(pose, quads[at + 2], quads[at + 3]).setUv(quads[at + 8], quads[at + 11]).setColor(color);
                consumer.addVertexWith2DPose(pose, quads[at + 4], quads[at + 5]).setUv(quads[at + 10], quads[at + 11]).setColor(color);
                consumer.addVertexWith2DPose(pose, quads[at + 6], quads[at + 7]).setUv(quads[at + 10], quads[at + 9]).setColor(color);
            }

        }

        @Override
        public @NotNull RenderPipeline pipeline() {

            return RenderPipelines.GUI_TEXTURED;

        }

        @Override
        public @Nullable ScreenRectangle scissorArea() {

            return null;

        }

    }

    private static @NotNull Atlas shared() {

        if (atlas == null) {
            texture = new DynamicTexture("pinpoint kit", Atlas.SIZE, Atlas.SIZE, true);
            texture.upload();
            atlas = new Atlas(GameSurface::upload);
        }
        return atlas;

    }

    private static void upload(final int x, final int y, final int width, final int height, final int @NotNull [] argb) {

        try (NativeImage image = new NativeImage(width, height, false)) {
            for (int i = 0; i < argb.length; i++) {
                image.setPixel(i % width, i / width, argb[i]);
            }
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture.getTexture(), image, 0, 0, x, y);
        }

    }

    /**
     * Starts recording.
     *
     * @param scale user multiplier on top of the automatic one
     * @param still disables animations
     */
    public @NotNull Painter begin(final @NotNull Minecraft client, final float scale, final boolean still) {

        final int height = client.getWindow().getHeight();
        painter.begin(client.getWindow().getWidth(), height, density(height, scale), System.nanoTime(), still);
        return painter;

    }

    /**
     * Pixels per unit: an eighth above plain size from 810 pixels up, plain size in small windows,
     * and never so large that less than {@link #ROOM} units of height are left.
     */
    static float density(final int height, final float scale) {

        final float automatic = Math.max(Math.clamp(height / SMALL, 1, 1.125f), height / REFERENCE);
        return Math.min(automatic * Math.clamp(scale, .75f, 1.5f), Math.max(.5f, height / ROOM));

    }

    /**
     * Submits everything recorded since begin above the current GUI content.
     */
    public void end(final @NotNull Minecraft client, final @NotNull GuiGraphicsExtractor gui) {

        final Painter.Frame frame = painter.end();
        if (frame.count() == 0) {
            return;
        }
        final TextureSetup setup = TextureSetup.singleTexture(
                texture.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
        final float unit = 1f / client.getWindow().getGuiScale();
        gui.nextStratum();
        gui.guiRenderState.addGuiElement(new Batch(frame, new Matrix3x2f().scaling(unit), setup,
                new ScreenRectangle(0, 0, gui.guiWidth(), gui.guiHeight())));
        gui.nextStratum();

    }

    /**
     * Converts a GUI scaled mouse coordinate to physical pixels.
     */
    public static float pixels(final @NotNull Minecraft client, final double coordinate) {

        return (float) (coordinate * client.getWindow().getGuiScale());

    }

}
