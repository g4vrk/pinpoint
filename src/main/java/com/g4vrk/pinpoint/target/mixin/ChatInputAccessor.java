package com.g4vrk.pinpoint.target.mixin;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Inspect the real chat field even when a suggestion or another widget has focus.
 */
@Mixin(ChatScreen.class)
public interface ChatInputAccessor {

    @Accessor("input")
    @NotNull EditBox pinpointInput();

}
