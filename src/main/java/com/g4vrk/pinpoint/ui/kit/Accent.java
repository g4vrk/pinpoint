package com.g4vrk.pinpoint.ui.kit;

/**
 * Product colours on top of a neutral theme.
 *
 * @param color  buttons, active marks
 * @param ink    the same hue readable as text
 * @param base   opaque window surface
 * @param raised opaque popover surface
 */
public record Accent(int color, int ink, int base, int raised) {

    /**
     * Quiet fill of selected or user owned surfaces.
     */
    public int soft() {

        return Shade.fade(color, .2f);

    }

}
