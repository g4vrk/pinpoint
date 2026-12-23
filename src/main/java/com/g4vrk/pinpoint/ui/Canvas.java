package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.ui.kit.Accent;
import com.g4vrk.pinpoint.ui.kit.Painter;
import com.g4vrk.pinpoint.ui.kit.Pointer;
import com.g4vrk.pinpoint.ui.kit.Shade;
import com.g4vrk.pinpoint.ui.kit.Theme;
import com.g4vrk.pinpoint.ui.kit.Typeface;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

/**
 * One frame of the editor. Marks take GUI coordinates because targets are picked in them,
 * panels take kit units.
 *
 * @param unit    kit units in one GUI pixel
 * @param covered whether a panel of the last frame is under the mouse
 */
record Canvas(
        @NotNull Painter painter,
        @NotNull Pointer pointer,
        @NotNull Theme theme,
        float unit,
        int mx,
        int my,
        boolean covered
) {

    static final int MINT = 0xff5eddb0;
    static final int INK = 0xff10231c;
    static final int WHITE = 0xffffffff;
    private static final int EDGE = 0xff171b1c;
    private static final float THIN = 2;
    private static final Theme DARK = Theme.dark(new Accent(MINT, 0xff86ecc8, 0xff1b1f21, 0xff272c2f));
    private static final Theme LIGHT = Theme.light(new Accent(0xff45cf9f, 0xff12805f, 0xfffaf6ee, 0xfffffdf8));

    static @NotNull Theme theme(final boolean light) {

        return light ? LIGHT : DARK;

    }

    static @NotNull String tr(final @NotNull String key) {

        return Component.translatable("pinpoint." + key).getString();

    }

    /**
     * A thin line without a dark edge, for outlines made of many lines.
     */
    void wire(final int x, final int y, final int ex, final int ey, final int color) {

        painter.stroke(x * unit, y * unit, ex * unit, ey * unit, THIN, color);

    }

    void arrow(final int x, final int y, final int ex, final int ey, final int color) {

        final double angle = Math.atan2(ey - y, ex - x);
        final float tipX = ex * unit;
        final float tipY = ey * unit;
        final float[] wings = new float[4];
        for (int i = 0; i < 2; i++) {
            final double wing = angle + (i == 0 ? 2.55 : -2.55);
            wings[i * 2] = tipX + (float) Math.cos(wing) * 16;
            wings[i * 2 + 1] = tipY + (float) Math.sin(wing) * 16;
        }
        for (int pass = 0; pass < 2; pass++) {
            trace(pass, x * unit, y * unit, tipX, tipY, color);
            trace(pass, wings[0], wings[1], tipX, tipY, color);
            trace(pass, wings[2], wings[3], tipX, tipY, color);
        }

    }

    void frame(final int x, final int y, final int ex, final int ey, final int color) {

        final float left = Math.min(x, ex) * unit;
        final float top = Math.min(y, ey) * unit;
        final float right = (Math.max(x, ex) + 1) * unit;
        final float bottom = (Math.max(y, ey) + 1) * unit;
        painter.fill(left, top, right - left, bottom - top, Shade.fade(color, .1f));
        for (int pass = 0; pass < 2; pass++) {
            trace(pass, left, top, right, top, color);
            trace(pass, right, top, right, bottom, color);
            trace(pass, right, bottom, left, bottom, color);
            trace(pass, left, bottom, left, top, color);
        }

    }

    /**
     * One segment of a mark. Pass 0 lays the dark edge that keeps it readable on any background.
     */
    void trace(
            final int pass,
            final float x,
            final float y,
            final float ex,
            final float ey,
            final int color
    ) {

        painter.stroke(x, y, ex, ey, pass == 0 ? 5 : 2.6f, pass == 0 ? EDGE : color);

    }

    void badge(
            final int number,
            final int x,
            final int y,
            final int color,
            final boolean active,
            final long created
    ) {

        final float centerX = x * unit;
        final float centerY = y * unit;
        final float radius = 13 * painter.entrance(created, .2f);
        if (active) {
            final float pulse = 18 + (float) Math.sin(painter.now() * 4e-9) * 2;
            painter.round(centerX - pulse, centerY - pulse, pulse * 2, pulse * 2, pulse, Shade.fade(color, .3f));
        }
        painter.round(centerX - radius - 2, centerY - radius - 2, radius * 2 + 4, radius * 2 + 4, radius + 2, EDGE);
        disc(number, centerX, centerY, radius, color);

    }

    /**
     * The number of a note on its colour, in kit units.
     */
    void disc(final int number, final float x, final float y, final float radius, final int color) {

        painter.round(x - radius, y - radius, radius * 2, radius * 2, radius, color);
        if (radius > 8) {
            final String digits = Integer.toString(number);
            painter.text(Typeface.STRONG, radius, digits, x - Typeface.STRONG.width(digits, radius) / 2, y, INK);
        }

    }

    /**
     * A small floating caption in kit units.
     */
    void caption(final @NotNull String text, final float x, final float middle, final float width) {

        painter.round(x, middle - 13, width, 26, 9, Shade.fade(theme.accent().base(), .96f));
        painter.outline(x, middle - 13, width, 26, 9, theme.line());
        painter.clipped(Typeface.SANS, 13, text, x + 10, middle, width - 20, theme.text());

    }

    static float captionWidth(final @NotNull String text) {

        return Typeface.SANS.width(text, 13) + 22;

    }

}
