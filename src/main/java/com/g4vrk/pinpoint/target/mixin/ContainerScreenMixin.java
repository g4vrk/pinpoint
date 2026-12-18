package com.g4vrk.pinpoint.target.mixin;

import com.g4vrk.pinpoint.target.ContainerOrigin;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Exposes the actual layout origin without guessing the dimensions of modded menus.
 */
@Mixin(AbstractContainerScreen.class)
abstract class ContainerScreenMixin implements ContainerOrigin {

    @Shadow
    protected int leftPos;

    @Shadow
    protected int topPos;

    @Override
    public int pinpointLeft() {

        return leftPos;

    }

    @Override
    public int pinpointTop() {

        return topPos;

    }

}
