package com.g4vrk.pinpoint.target.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/**
 * Maps a rendered wrap fragment to its original message without matching text or sender names.
 */
@Mixin(ChatComponent.class)
public interface ChatLinesAccessor {

    @Accessor("trimmedMessages")
    @NotNull List<GuiMessage.Line> pinpointLines();

}
