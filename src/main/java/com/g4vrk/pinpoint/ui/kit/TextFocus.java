package com.g4vrk.pinpoint.ui.kit;

import com.mojang.blaze3d.platform.TextInputManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.sdl.SDLKeyboard;

/**
 * Turns typed characters on for fields the game does not know about. The window sends key presses
 * always, but characters only while a focused field asks for them, and only vanilla fields do that.
 */
public final class TextFocus {

    private boolean held;

    /**
     * True while some field takes typed characters, so a single letter must not work as a shortcut.
     */
    public static boolean active(final @NotNull Minecraft client) {

        return SDLKeyboard.SDL_TextInputActive(client.getWindow().handle());

    }

    /**
     * Call every tick with whether an own field has the focus.
     */
    public void update(final @NotNull Minecraft client, final boolean wanted) {

        final TextInputManager input = client.textInputManager();
        if (wanted) {
            if (!held || !active(client)) {
                input.startTextInput(this);
                held = true;
            }
        } else if (held) {
            held = false;
            input.stopTextInput(this);
            restore(client);
        }

    }

    /**
     * Gives the input back to a vanilla field that kept the focus under the overlay.
     */
    private static void restore(final @NotNull Minecraft client) {

        GuiEventListener leaf = client.gui.screen();
        while (leaf instanceof ContainerEventHandler parent && parent.getFocused() != null) {
            leaf = parent.getFocused();
        }
        if (leaf instanceof EditBox || leaf instanceof MultiLineEditBox) {
            leaf.setFocused(true);
        }

    }

}
