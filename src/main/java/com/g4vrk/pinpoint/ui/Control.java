package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.ui.kit.Icon;
import com.g4vrk.pinpoint.ui.kit.Painter;
import com.g4vrk.pinpoint.ui.kit.Shade;
import com.g4vrk.pinpoint.ui.kit.Theme;
import com.g4vrk.pinpoint.ui.kit.Typeface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Buttons, chips and switches of the editor panels. Everything is in kit units.
 */
final class Control {

    static final float HEIGHT = 34;
    static final float CHIP = 28;
    static final float SQUARE = 36;
    private static final float TEXT = 13.5f;
    private static final float SMALL = 13;

    private Control() {

    }

    static void surface(final @NotNull Canvas c, final float x, final float y, final float width, final float height) {

        final Painter painter = c.painter();
        painter.shadow(x, y, width, height, 16, 26, 0x4d000000);
        painter.round(x, y, width, height, 16, Shade.fade(c.theme().accent().base(), .97f));
        painter.outline(x, y, width, height, 16, c.theme().line());
        c.pointer().zone(painter, x, y, width, height, null);

    }

    /**
     * A clickable area with the click sound.
     */
    static boolean zone(
            final @NotNull Canvas c,
            final float x,
            final float y,
            final float width,
            final float height,
            final @NotNull Runnable action
    ) {

        return c.pointer().zone(c.painter(), x, y, width, height, () -> {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.28f, .22f));
            action.run();
        });

    }

    static boolean square(
            final @NotNull Canvas c,
            final @NotNull String icon,
            final float x,
            final float y,
            final boolean active,
            final @NotNull Runnable action
    ) {

        final Theme theme = c.theme();
        final boolean hover = zone(c, x, y, SQUARE, SQUARE, action);
        if (active || hover) {
            c.painter().round(x, y, SQUARE, SQUARE, 10, active ? theme.accent().soft() : theme.hover());
        }
        c.painter().icon(Icon.of(icon), x + 9, y + 9, 18, active ? theme.accent().ink() : hover ? theme.text() : theme.muted());
        return hover;

    }

    /**
     * A labelled button. The primary one is filled with the accent.
     */
    static boolean button(
            final @NotNull Canvas c,
            final @Nullable String icon,
            final @NotNull String label,
            final boolean primary,
            final float x,
            final float y,
            final float width,
            final @NotNull Runnable action
    ) {

        final Painter painter = c.painter();
        final Theme theme = c.theme();
        final boolean hover = zone(c, x, y, width, HEIGHT, action);
        if (primary) {
            painter.round(x, y, width, HEIGHT, 10, hover ? Shade.mix(theme.accent().color(), Canvas.WHITE, .18f) : theme.accent().color());
        } else {
            painter.round(x, y, width, HEIGHT, 10, hover ? theme.hover() : theme.field());
            painter.outline(x, y, width, HEIGHT, 10, theme.line());
        }
        final int color = primary ? Canvas.INK : theme.text();
        final float lead = icon == null ? 0 : 23;
        final float text = Math.min(Typeface.SANS.width(label, TEXT), width - 16 - lead);
        final float left = x + (width - text - lead) / 2;
        if (icon != null) {
            painter.icon(Icon.of(icon), left, y + (HEIGHT - 16) / 2, 16, color);
        }
        painter.clipped(Typeface.SANS, TEXT, label, left + lead, y + HEIGHT / 2, text + 1, color);
        return hover;

    }

    static float buttonWidth(final boolean icon, final @NotNull String label) {

        return Typeface.SANS.width(label, TEXT) + 32 + (icon ? 23 : 0);

    }

    /**
     * An optional choice in its own colour.
     *
     * @return width of the chip
     */
    static float chip(
            final @NotNull Canvas c,
            final @NotNull String label,
            final int tone,
            final boolean chosen,
            final float x,
            final float y,
            final @NotNull Runnable action
    ) {

        final Painter painter = c.painter();
        final Theme theme = c.theme();
        final float width = Typeface.SANS.width(label, SMALL) + 36;
        final boolean hover = zone(c, x, y, width, CHIP, action);
        if (chosen || hover) {
            painter.round(x, y, width, CHIP, CHIP / 2, chosen ? Shade.fade(tone, .24f) : theme.hover());
        }
        painter.outline(x, y, width, CHIP, CHIP / 2, chosen ? tone : theme.line());
        painter.round(x + 11, y + CHIP / 2 - 3.5f, 7, 7, 3.5f, tone);
        painter.text(Typeface.SANS, SMALL, label, x + 24, y + CHIP / 2, chosen ? theme.text() : theme.muted());
        return width;

    }

    static void toggle(
            final @NotNull Canvas c,
            final @NotNull String label,
            final boolean on,
            final float x,
            final float y,
            final float width,
            final @NotNull Runnable action
    ) {

        final Painter painter = c.painter();
        row(c, label, x, y, width, action);
        final float left = x + width - 44;
        painter.round(left, y + 7, 36, 20, 10, on ? c.theme().accent().color() : c.theme().track());
        painter.round(left + (on ? 18 : 2), y + 9, 16, 16, 8, Canvas.WHITE);

    }

    static void number(
            final @NotNull Canvas c,
            final @NotNull String label,
            final int value,
            final float x,
            final float y,
            final float width,
            final @NotNull Runnable action
    ) {

        row(c, label, x, y, width, action);
        final String digits = Integer.toString(value);
        final float text = Typeface.SANS.width(digits, TEXT);
        final float left = x + width - 28 - text;
        c.painter().round(left, y + 5, text + 20, 24, 8, c.theme().track());
        c.painter().text(Typeface.SANS, TEXT, digits, left + 10, y + 17, c.theme().text());

    }

    private static void row(
            final @NotNull Canvas c,
            final @NotNull String label,
            final float x,
            final float y,
            final float width,
            final @NotNull Runnable action
    ) {

        if (zone(c, x, y, width, HEIGHT, action)) {
            c.painter().round(x, y, width, HEIGHT, 10, c.theme().hover());
        }
        c.painter().clipped(Typeface.SANS, TEXT, label, x + 8, y + HEIGHT / 2, width - 70, c.theme().text());

    }

}
