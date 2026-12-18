package com.g4vrk.pinpoint.target.mixin;

import com.g4vrk.pinpoint.target.GuiCapture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * Observes vanilla tooltip layout without re-running a custom positioner or changing its arguments.
 */
@Mixin(GuiGraphicsExtractor.class)
abstract class TooltipMixin {

    @Inject(method = "<init>(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/renderer/state/gui/GuiRenderState;II)V", at = @At("RETURN"), require = 0)
    private void pinpointFrame(final @NotNull CallbackInfo callback) {

        GuiCapture.beginFrame();

    }

    @ModifyArgs(
            method = "tooltip",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/TooltipRenderUtil;extractTooltipBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIILnet/minecraft/resources/Identifier;)V"),
            require = 0
    )
    private void pinpointBounds(final @NotNull Args args) {

        GuiCapture.beginTooltip(args.get(1), args.get(2), args.get(3), args.get(4));

    }

    @Inject(method = "tooltip", at = @At("RETURN"), require = 0)
    private void pinpointEnd(final @NotNull CallbackInfo callback) {

        GuiCapture.endTooltip();

    }

}
