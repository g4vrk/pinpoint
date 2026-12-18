package com.g4vrk.pinpoint.target.mixin;

import com.g4vrk.pinpoint.target.WorldView;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Captures the adjusted world projection unavailable on the extraction context.
 */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin implements WorldView.Effects {

    @Shadow
    protected abstract void bobHurt(final @NotNull CameraRenderState camera, final @NotNull PoseStack pose);

    @Shadow
    protected abstract void bobView(final @NotNull CameraRenderState camera, final @NotNull PoseStack pose);

    @Override
    public void pinpointEffects(
            final @NotNull CameraRenderState camera,
            final @NotNull PoseStack pose,
            final boolean bob
    ) {

        bobHurt(camera, pose);
        if (bob) {
            bobView(camera, pose);
        }

    }

    @ModifyArg(
            method = "renderLevel",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"),
            index = 0,
            require = 0
    )
    private @NotNull Matrix4f pinpointProjection(final @NotNull Matrix4f matrix) {

        WorldView.perspective(matrix);
        return matrix;

    }

}
