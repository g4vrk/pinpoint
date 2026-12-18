package com.g4vrk.pinpoint.target.mixin;

import com.g4vrk.pinpoint.target.GuiCapture;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Associates the rendered glyph sequence with vanilla's clipped text bounds.
 */
@Mixin(GuiTextRenderState.class)
abstract class GuiTextMixin {

    @Shadow
    @Final
    @Mutable
    private FormattedCharSequence text;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void pinpointText(final @NotNull CallbackInfo callback) {

        text = GuiCapture.sanitized(text);
        GuiCapture.text((GuiTextRenderState) (Object) this, text);

    }

}
