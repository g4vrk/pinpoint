package com.g4vrk.pinpoint.ui.kit;

import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.io.IOException;
import java.io.InputStream;
import org.jetbrains.annotations.NotNull;

/**
 * A bundled TTF with a system fallback for missing symbols. Metrics are unhinted and scale linearly.
 */
public final class Typeface {

    public static final Typeface SANS = new Typeface(0, "Inter-Regular.ttf", Font.SANS_SERIF);
    public static final Typeface STRONG = new Typeface(1, "Inter-Medium.ttf", Font.SANS_SERIF);

    /**
     * Half of the capital height, moves a baseline so that a line looks vertically centred.
     */
    static final float MIDDLE = .3635f;

    private static final float UNIT = 64;
    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);

    final int id;
    private final Font font;
    private final Font fallback;
    private final Int2FloatOpenHashMap advances = new Int2FloatOpenHashMap();

    private Typeface(final int id, final @NotNull String file, final @NotNull String fallback) {

        this.id = id;
        this.fallback = new Font(fallback, Font.PLAIN, 1);
        try (InputStream stream = Resource.open("fonts/" + file)) {
            font = Font.createFont(Font.TRUETYPE_FONT, stream);
        } catch (final IOException | FontFormatException exception) {
            throw new IllegalStateException("Cannot load " + file, exception);
        }
        advances.defaultReturnValue(-1);

    }

    /**
     * Loads the fonts ahead of the first frame. Safe to call from any thread.
     */
    public static void warm() {

        SANS.outline('A', 14, 0);

    }

    float advance(final int codepoint) {

        float value = advances.get(codepoint);
        if (value < 0) {
            value = Character.isISOControl(codepoint) ? 0 : pick(codepoint, UNIT)
                    .createGlyphVector(CONTEXT, Character.toChars(codepoint)).getGlyphMetrics(0).getAdvanceX() / UNIT;
            advances.put(codepoint, value);
        }
        return value;

    }

    public float width(final @NotNull CharSequence text, final float size) {

        return width(text, 0, text.length(), size);

    }

    float width(final @NotNull CharSequence text, final int start, final int end, final float size) {

        float total = 0;
        for (int i = start; i < end; ) {
            final int codepoint = Character.codePointAt(text, i);
            total += advance(codepoint);
            i += Character.charCount(codepoint);
        }
        return total * size;

    }

    /**
     * Index of the first character that does not fit into the given width.
     */
    int fit(final @NotNull CharSequence text, final int start, final int end, final float size, final float width) {

        float left = width / size;
        for (int i = start; i < end; ) {
            final int codepoint = Character.codePointAt(text, i);
            left -= advance(codepoint);
            if (left < 0) {
                return i;
            }
            i += Character.charCount(codepoint);
        }
        return end;

    }

    @NotNull Shape outline(final int codepoint, final float size, final float x) {

        return pick(codepoint, size).createGlyphVector(CONTEXT, Character.toChars(codepoint)).getOutline(x, 0);

    }

    private @NotNull Font pick(final int codepoint, final float size) {

        return (font.canDisplay(codepoint) ? font : fallback).deriveFont(size);

    }

}
