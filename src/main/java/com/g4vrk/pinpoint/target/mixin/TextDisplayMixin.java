package com.g4vrk.pinpoint.target.mixin;

import com.g4vrk.pinpoint.target.GuiCapture;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.TextDisplayEntityRenderState;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A world text display bypasses GUI glyph filtering. Omit the whole display from
 * protected frames if any part would be masked, including across wrapped lines.
 */
@Mixin(DisplayRenderer.TextDisplayRenderer.class)
abstract class TextDisplayMixin {

    @Inject(
            method = "submitInner(Lnet/minecraft/client/renderer/entity/state/TextDisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IF)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 1
    )
    private void pinpointHidePrivateText(
            final @NotNull TextDisplayEntityRenderState state,
            final @NotNull PoseStack pose,
            final @NotNull SubmitNodeCollector collector,
            final int light,
            final float progress,
            final @NotNull CallbackInfo callback
    ) {

        if (GuiCapture.capturing() && state.textRenderState != null && GuiCapture.sensitive(state.textRenderState.text())) {
            callback.cancel();
        }

    }

}
