package com.g4vrk.pinpoint.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * Small GUI primitives shared by the toolbar, cards and projected markers.
 */
record Canvas(@NotNull GuiGraphicsExtractor gui, @NotNull Font font, int mx, int my) {

    static final int INK = 0xff12100f;
    static final int PANEL = 0xfd1c1918;
    static final int EDGE = 0xff554039;
    static final int TEXT = 0xfffff3e2;
    static final int MUTED = 0xffd2bfb5;
    static final int HOT = 0xffff5c20;
    static final int GOLD = 0xffff993d;
    private static final Map<String, Identifier> ICONS = new HashMap<>();

    static @NotNull String tr(final @NotNull String key) {

        return Component.translatable("pinpoint." + key).getString();

    }

    boolean over(final int x, final int y, final int w, final int h) {

        return mx >= x && my >= y && mx < x + w && my < y + h;

    }

    void round(final int x, final int y, final int w, final int h, final int radius, final int color) {

        final int r = Math.min(radius, Math.min(w, h) / 2);
        if (h > 2 * r) {
            gui.fill(x, y + r, x + w, y + h - r, color);
        }
        for (int i = 0; i < r; i++) {
            final double dy = r - i - .5;
            final int pad = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
            gui.fill(x + pad, y + i, x + w - pad, y + i + 1, color);
            gui.fill(x + pad, y + h - i - 1, x + w - pad, y + h - i, color);
        }

    }

    void card(final int x, final int y, final int w, final int h) {

        round(x, y, w, h, 5, EDGE);
        round(x + 1, y + 1, w - 2, h - 2, 4, PANEL);
        gui.fill(x + 8, y, x + 24, y + 1, HOT);

    }

    void label(final @NotNull String text, final int x, final int y, final int color) {

        gui.text(font, text, x, y, color, false);

    }

    void clipped(final @NotNull String text, final int x, final int y, final int width, final int color) {

        final String line = text.replace('\n', ' ');
        label(font.width(line) <= width ? line : font.plainSubstrByWidth(line, width - 8) + "…", x, y, color);

    }

    void icon(final @NotNull String id, final int x, final int y, final int size, final int color) {

        final Identifier texture = ICONS.computeIfAbsent(id, name -> Identifier.fromNamespaceAndPath("pinpoint", "textures/gui/" + name + ".png"));
        gui.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, size, size, size, size, color);

    }

    void line(final int x, final int y, final int ex, final int ey, final int color, final boolean arrow) {

        final int length = (int) Math.round(Math.hypot(ex - x, ey - y));
        gui.pose().pushMatrix();
        gui.pose().translate(x, y).rotate((float) Math.atan2(ey - y, ex - x));
        gui.fill(0, arrow ? -1 : 0, length, 1, color);
        if (!arrow) {
            gui.pose().popMatrix();
            return;
        }
        gui.pose().translate(length, 0).rotate(.65f);
        gui.fill(-9, -1, 1, 1, color);
        gui.pose().rotate(-1.3f);
        gui.fill(-9, -1, 1, 1, color);
        gui.pose().popMatrix();

    }

    void frame(final int x, final int y, final int ex, final int ey, final int color) {

        final int left = Math.min(x, ex);
        final int top = Math.min(y, ey);
        final int w = Math.abs(x - ex) + 1;
        final int h = Math.abs(y - ey) + 1;
        gui.fill(left, top, left + w, top + h, (color & 0xffffff) | 0x28000000);
        gui.outline(left, top, w, h, color);

    }

    void badge(
            final int number,
            final int x,
            final int y,
            final int color,
            final boolean active,
            final long created
    ) {

        final double age = (System.nanoTime() - created) / 1.0e9;
        final int r = (int) Math.round(9 * (1 - Math.pow(1 - Math.min(1, age * 6), 3)));
        if (active) {
            final int pulse = 12 + (int) Math.round(Math.sin(age * 5) * 2);
            round(x - pulse, y - pulse, pulse * 2, pulse * 2, pulse, (color & 0xffffff) | 0x55000000);
        }
        round(x - r - 1, y - r - 1, r * 2 + 2, r * 2 + 2, r + 1, 0xe80b0706);
        round(x - r, y - r, r * 2, r * 2, r, color);
        if (r > 6) {
            final String digits = Integer.toString(number);
            label(digits, x - font.width(digits) / 2, y - 4, INK);
        }

    }

}
