package com.g4vrk.pinpoint.target.mixin;

import com.g4vrk.pinpoint.target.GuiCapture;
import net.minecraft.client.renderer.entity.EntityRenderer;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * World-space name tags bypass vanilla GUI text extraction.
 */
@Mixin(EntityRenderer.class)
abstract class NameTagMixin {

    @Inject(method = "submitNameDisplay", at = @At("HEAD"), cancellable = true, require = 1)
    private void pinpointHideName(final @NotNull CallbackInfo callback) {

        if (GuiCapture.capturing()) {
            callback.cancel();
        }

    }

}
