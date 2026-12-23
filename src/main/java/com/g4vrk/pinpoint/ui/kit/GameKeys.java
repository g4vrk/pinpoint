package com.g4vrk.pinpoint.ui.kit;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Standard editing keys of the game applied to a text area.
 */
public final class GameKeys {

    private GameKeys() {

    }

    /**
     * Applies one key press.
     *
     * @return false when the key does not edit or navigate text
     */
    public static boolean edit(final @NotNull Minecraft client, final @NotNull TextArea area, final @NotNull KeyEvent event) {

        final boolean control = event.hasControlDown();
        final boolean shift = event.hasShiftDown();
        if (event.isSelectAll()) {
            area.selectAll();
        } else if (event.isCopy() || event.isCut()) {
            if (area.selected()) {
                client.keyboardHandler.setClipboard(area.selection());
                if (event.isCut()) {
                    area.delete(-1, false);
                }
            }
        } else if (event.isPaste()) {
            area.insert(client.keyboardHandler.getClipboard());
        } else if (event.isLeft() || event.isRight()) {
            area.move(event.isLeft() ? -1 : 1, control, shift);
        } else if (event.isUp() || event.isDown()) {
            area.vertical(event.isUp() ? -1 : 1, shift);
        } else if (event.key() == InputConstants.KEY_HOME || event.key() == InputConstants.KEY_END) {
            area.edge(event.key() == InputConstants.KEY_END, control, shift);
        } else if (event.key() == InputConstants.KEY_BACKSPACE || event.key() == InputConstants.KEY_DELETE) {
            area.delete(event.key() == InputConstants.KEY_BACKSPACE ? -1 : 1, control);
        } else if (event.key() == InputConstants.KEY_Z && control) {
            area.undo();
        } else {
            return false;
        }
        return true;

    }

}
