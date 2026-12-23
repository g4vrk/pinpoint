package com.g4vrk.pinpoint.ui.kit;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;

/**
 * One texture with every glyph, icon and rounded corner in use, rasterised once per physical size.
 * Masks are white with an alpha channel, so a quad only needs a tint.
 */
final class Atlas {

    public static final int SIZE = 2048;

    private static final long GLYPH = 1L << 60;
    private static final long ICON = 2L << 60;
    private static final long CORNER = 3L << 60;
    private static final long SHADOW = 4L << 60;
    private static final int SHELF = 8;

    private final Sink sink;
    private final Long2ObjectOpenHashMap<Slot> slots = new Long2ObjectOpenHashMap<>();
    private final Map<Integer, int[]> shelves = new HashMap<>();
    private int floor;
    private boolean full;
    private Slot white;

    /**
     * Receives freshly rasterised pixels.
     */
    interface Sink {

        void upload(int x, int y, int width, int height, int @NotNull [] argb);

    }

    /**
     * A rectangle of the atlas and its offset from the drawing origin, both in physical pixels.
     */
    record Slot(int x, int y, int left, int top, int width, int height) {

    }

    public Atlas(final @NotNull Sink sink) {

        this.sink = sink;
        reset();

    }

    /**
     * Starts a frame. An overflowing atlas is rebuilt here, never in the middle of a frame.
     */
    void begin() {

        if (full) {
            reset();
        }

    }

    private void reset() {

        slots.clear();
        shelves.clear();
        floor = 0;
        full = false;
        white = raster(0, 0, 0, 2, 2, graphics -> graphics.fillRect(-1, -1, 4, 4), false);

    }

    @NotNull Slot white() {

        return white;

    }

    @NotNull Slot glyph(final @NotNull Typeface face, final int codepoint, final int quarters, final int phase) {

        final long key = GLYPH | (long) face.id << 36 | (long) phase << 34 | (long) quarters << 21 | codepoint;
        final Slot known = slots.get(key);
        if (known != null) {
            return known;
        }
        final Shape outline = face.outline(codepoint, quarters / 4f, phase / 4f);
        final Rectangle box = outline.getBounds();
        return raster(key, box.x, box.y, box.width + 1, box.height + 1, graphics -> graphics.fill(outline), false);

    }

    @NotNull Slot icon(final @NotNull Icon icon, final int size) {

        final long key = ICON | (long) icon.id << 16 | size;
        final Slot known = slots.get(key);
        if (known != null) {
            return known;
        }
        return raster(key, 0, 0, size, size, graphics -> {
            graphics.scale(size / 24.0, size / 24.0);
            if (icon.paint != null) {
                graphics.setPaint(icon.paint);
            }
            if (icon.stroked) {
                graphics.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                graphics.draw(icon.shape);
            } else {
                graphics.fill(icon.shape);
            }
        }, icon.paint != null);

    }

    /**
     * Top left corner of a rounded rectangle. Zero thickness means filled.
     */
    @NotNull Slot corner(final float radius, final int thickness, final int cell) {

        final long key = CORNER | (long) Math.round(radius * 4) << 24 | (long) thickness << 16 | cell;
        final Slot known = slots.get(key);
        if (known != null) {
            return known;
        }
        final float span = cell * 2 + radius * 2 + 8;
        final Path2D shape = new Path2D.Float(Path2D.WIND_EVEN_ODD);
        shape.append(new RoundRectangle2D.Float(0, 0, span, span, radius * 2, radius * 2), false);
        if (thickness > 0) {
            final float inner = Math.max(0, radius - thickness) * 2;
            shape.append(new RoundRectangle2D.Float(thickness, thickness, span - thickness * 2, span - thickness * 2, inner, inner), false);
        }
        return raster(key, 0, 0, cell, cell, graphics -> graphics.fill(shape), false);

    }

    /**
     * Top left part of a soft outer shadow. The area under the rectangle itself stays empty,
     * otherwise a translucent window would get darker.
     */
    @NotNull Slot shadow(final int radius, final int blur) {

        final long key = SHADOW | (long) radius << 16 | blur;
        final Slot known = slots.get(key);
        if (known != null) {
            return known;
        }
        final int cell = blur + Math.max(radius, blur);
        final int side = cell + 2;
        final int[] pixels = new int[side * side];
        for (int i = 0; i < pixels.length; i++) {
            final double dx = radius - (i % side - .5 - blur);
            final double dy = radius - ((double) (i / side) - .5 - blur);
            final double distance = Math.hypot(Math.max(0, dx), Math.max(0, dy)) + Math.min(0, Math.max(dx, dy)) - radius;
            final double fall = Math.clamp(1 - distance / blur, 0, 1);
            final double alpha = fall * fall * (3 - 2 * fall) * fall * Math.clamp(distance + .5, 0, 1);
            pixels[i] = (int) Math.round(alpha * 255) << 24 | 0xffffff;
        }
        return place(key, 0, 0, cell, cell, pixels);

    }

    private @NotNull Slot raster(
            final long key,
            final int left,
            final int top,
            final int width,
            final int height,
            final @NotNull Consumer<Graphics2D> brush,
            final boolean painted
    ) {

        final int columns = width + 2;
        final int rows = height + 2;
        final BufferedImage image = new BufferedImage(columns, rows, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        graphics.setColor(Color.WHITE);
        graphics.translate(1 - left, 1 - top);
        brush.accept(graphics);
        graphics.dispose();
        final int[] pixels = image.getRGB(0, 0, columns, rows, null, 0, columns);
        if (!painted) {
            for (int i = 0; i < pixels.length; i++) {
                pixels[i] = pixels[i] & 0xff000000 | 0xffffff;
            }
        }
        return place(key, left, top, width, height, pixels);

    }

    private @NotNull Slot place(
            final long key,
            final int left,
            final int top,
            final int width,
            final int height,
            final int @NotNull [] pixels
    ) {

        final int columns = width + 2;
        final int tall = (height + 1 + SHELF) / SHELF * SHELF;
        int[] shelf = shelves.get(tall);
        if (shelf == null || shelf[0] + columns > SIZE) {
            if (floor + tall > SIZE || columns > SIZE) {
                full = true;
                return new Slot(0, 0, 0, 0, 0, 0);
            }
            shelf = new int[]{0, floor};
            floor += tall;
            shelves.put(tall, shelf);
        }
        sink.upload(shelf[0], shelf[1], columns, height + 2, pixels);
        final Slot slot = new Slot(shelf[0] + 1, shelf[1] + 1, left, top, width, height);
        shelf[0] += columns;
        slots.put(key, slot);
        return slot;

    }

}
