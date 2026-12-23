package com.g4vrk.pinpoint.target.mixin;

import com.g4vrk.pinpoint.ui.Workshop;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Opening a screen releases gameplay keys. Keep vanilla's own list rendering and
 * eligibility checks while annotating a list that was open when the editor started.
 */
@Mixin(Hud.class)
abstract class PlayerListMixin {

    @ModifyExpressionValue(
            method = "extractTabList",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z"),
            require = 1
    )
    private boolean pinpointPlayerList(final boolean held) {

        return held || Minecraft.getInstance().gui.screen() instanceof Workshop workshop && workshop.playerList();

    }

}
