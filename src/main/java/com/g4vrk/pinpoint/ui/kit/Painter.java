package com.g4vrk.pinpoint.ui.kit;

import java.util.Arrays;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/**
 * Immediate mode drawing in density independent units. Everything becomes tinted atlas quads,
 * clipped on the CPU, so a whole window is one draw call in painter order.
 */
public final class Painter {

    private static final int STATE = 8;
    private static final float TEXEL = 1f / Atlas.SIZE;
    private static final Icon DOT = Icon.filled(List.of("M0 12a12 12 0 1 0 24 0a12 12 0 1 0 -24 0Z"), null);

    private final Atlas atlas;
    private final Frame[] frames = {new Frame(), new Frame(), new Frame()};
    private final float[] stack = new float[STATE * 32];
    private Frame frame = frames[0];
    private int turn;
    private int depth;
    private float density = 1;
    private float zoom;
    private float originX;
    private float originY;
    private float alpha;
    float left;
    float top;
    float right;
    float bottom;
    private long now;
    private boolean still;
    private float width;
    private float height;

    /**
     * Recorded quads in physical pixels: four corners, then u0, v0, u1, v1. One ARGB tint per quad.
     */
    static final class Frame {

        static final int STRIDE = 12;
        private float[] quads = new float[STRIDE * 2048];
        private int[] colors = new int[2048];
        private int count;

        float @NotNull [] quads() {

            return quads;

        }

        int @NotNull [] colors() {

            return colors;

        }

        int count() {

            return count;

        }

    }

    public Painter(final @NotNull Atlas atlas) {

        this.atlas = atlas;

    }

    /**
     * Starts a frame.
     *
     * @param pixelsX framebuffer width
     * @param pixelsY framebuffer height
     * @param density physical pixels per unit
     * @param time    monotonic nanoseconds
     * @param still   true turns every animation off
     */
    void begin(final int pixelsX, final int pixelsY, final float density, final long time, final boolean still) {

        atlas.begin();
        turn = (turn + 1) % frames.length;
        frame = frames[turn];
        frame.count = 0;
        now = time;
        this.still = still;
        this.density = density;
        width = pixelsX / density;
        height = pixelsY / density;
        depth = 0;
        zoom = 1;
        originX = 0;
        originY = 0;
        alpha = 1;
        left = 0;
        top = 0;
        right = pixelsX;
        bottom = pixelsY;

    }

    @NotNull Frame end() {

        return frame;

    }

    public float width() {

        return width;

    }

    public float height() {

        return height;

    }

    public float density() {

        return density;

    }

    public long now() {

        return now;

    }

    boolean still() {

        return still;

    }

    /**
     * Eased 0 to 1 progress of an entrance that began at the given nanosecond.
     */
    public float entrance(final long since, final float seconds) {

        final float progress = Math.clamp((now - since) * 1e-9f / seconds, 0f, 1f);
        final float rest = 1 - progress;
        return still ? 1 : 1 - rest * rest * rest;

    }

    public void save() {

        final int at = depth++ * STATE;
        stack[at] = zoom;
        stack[at + 1] = originX;
        stack[at + 2] = originY;
        stack[at + 3] = alpha;
        stack[at + 4] = left;
        stack[at + 5] = top;
        stack[at + 6] = right;
        stack[at + 7] = bottom;

    }

    public void restore() {

        final int at = --depth * STATE;
        zoom = stack[at];
        originX = stack[at + 1];
        originY = stack[at + 2];
        alpha = stack[at + 3];
        left = stack[at + 4];
        top = stack[at + 5];
        right = stack[at + 6];
        bottom = stack[at + 7];

    }

    /**
     * Scales the following drawing around a fixed point.
     */
    public void zoom(final float x, final float y, final float factor) {

        originX = projectX(x) - x * zoom * factor * density;
        originY = projectY(y) - y * zoom * factor * density;
        zoom *= factor;

    }

    public void fade(final float factor) {

        alpha *= Math.clamp(factor, 0f, 1f);

    }

    void clip(final float x, final float y, final float width, final float height) {

        left = Math.max(left, Math.round(projectX(x)));
        top = Math.max(top, Math.round(projectY(y)));
        right = Math.min(right, Math.round(projectX(x + width)));
        bottom = Math.min(bottom, Math.round(projectY(y + height)));

    }

    /**
     * True when nothing of the given vertical range can be seen.
     */
    boolean hidden(final float y, final float height) {

        return projectY(y + height) <= top || projectY(y) >= bottom;

    }

    float projectX(final float x) {

        return originX + x * zoom * density;

    }

    float projectY(final float y) {

        return originY + y * zoom * density;

    }

    public void fill(final float x, final float y, final float width, final float height, final int color) {

        block(Math.round(projectX(x)), Math.round(projectY(y)), Math.round(projectX(x + width)), Math.round(projectY(y + height)), color);

    }

    public void rule(final float x, final float y, final float height, final int color) {

        final float from = Math.round(projectX(x));
        block(from, Math.round(projectY(y)), from + hair(), Math.round(projectY(y + height)), color);

    }

    private int hair() {

        return Math.max(1, Math.round(density));

    }

    public void round(final float x, final float y, final float width, final float height, final float radius, final int color) {

        round(x, y, width, height, radius, radius, radius, radius, color);

    }

    /**
     * A filled rectangle with its own radius for every corner, clockwise from the top left.
     */
    private void round(
            final float x,
            final float y,
            final float width,
            final float height,
            final float first,
            final float second,
            final float third,
            final float fourth,
            final int color
    ) {

        shape(x, y, width, height, first, second, third, fourth, 0, color);

    }

    public void outline(final float x, final float y, final float width, final float height, final float radius, final int color) {

        shape(x, y, width, height, radius, radius, radius, radius, hair(), color);

    }

    private void shape(
            final float x,
            final float y,
            final float width,
            final float height,
            final float first,
            final float second,
            final float third,
            final float fourth,
            final int thickness,
            final int color
    ) {

        final float x0 = Math.round(projectX(x));
        final float y0 = Math.round(projectY(y));
        final float x1 = Math.round(projectX(x + width));
        final float y1 = Math.round(projectY(y + height));
        final float limit = Math.min(x1 - x0, y1 - y0) / 2;
        if (limit <= 0 || alpha == 0) {
            return;
        }
        final float widest = Math.min(Math.max(Math.max(first, second), Math.max(third, fourth)) * density, limit / zoom);
        final int cell = Math.max(1, (int) Math.ceil(widest));
        final float size = Math.min(cell * zoom, limit);
        final float part = size / zoom;
        corner(atlas.corner(Math.min(first * density, widest), thickness, cell), x0, y0, size, part, false, false, color);
        corner(atlas.corner(Math.min(second * density, widest), thickness, cell), x1 - size, y0, size, part, true, false, color);
        corner(atlas.corner(Math.min(third * density, widest), thickness, cell), x1 - size, y1 - size, size, part, true, true, color);
        corner(atlas.corner(Math.min(fourth * density, widest), thickness, cell), x0, y1 - size, size, part, false, true, color);
        if (thickness > 0) {
            block(x0 + size, y0, x1 - size, y0 + thickness, color);
            block(x0 + size, y1 - thickness, x1 - size, y1, color);
            block(x0, y0 + size, x0 + thickness, y1 - size, color);
            block(x1 - thickness, y0 + size, x1, y1 - size, color);
        } else {
            block(x0 + size, y0, x1 - size, y0 + size, color);
            block(x0, y0 + size, x1, y1 - size, color);
            block(x0 + size, y1 - size, x1 - size, y1, color);
        }

    }

    private void corner(
            final @NotNull Atlas.Slot slot,
            final float x,
            final float y,
            final float size,
            final float part,
            final boolean flipX,
            final boolean flipY,
            final int color
    ) {

        if (slot.width() == 0) {
            return;
        }
        final float u0 = slot.x() + (flipX ? part : 0);
        final float u1 = slot.x() + (flipX ? 0 : part);
        final float v0 = slot.y() + (flipY ? part : 0);
        final float v1 = slot.y() + (flipY ? 0 : part);
        quad(x, y, x + size, y + size, u0, v0, u1, v1, color);

    }

    /**
     * A soft shadow around a rounded rectangle. Nothing is drawn under the rectangle itself.
     */
    public void shadow(
            final float x,
            final float y,
            final float width,
            final float height,
            final float radius,
            final float blur,
            final int color
    ) {

        final int spread = Math.round(blur * density);
        final Atlas.Slot slot = atlas.shadow(Math.round(radius * density), spread);
        final float cell = slot.width();
        final float x0 = Math.round(projectX(x)) - spread * zoom;
        final float y0 = Math.round(projectY(y)) - spread * zoom;
        final float x1 = Math.round(projectX(x + width)) + spread * zoom;
        final float y1 = Math.round(projectY(y + height)) + spread * zoom;
        final float size = cell * zoom;
        if (cell == 0 || x1 - x0 < size * 2 || y1 - y0 < size * 2) {
            return;
        }
        corner(slot, x0, y0, size, cell, false, false, color);
        corner(slot, x1 - size, y0, size, cell, true, false, color);
        corner(slot, x1 - size, y1 - size, size, cell, true, true, color);
        corner(slot, x0, y1 - size, size, cell, false, true, color);
        final float near = slot.x();
        final float above = slot.y();
        final float edgeX = near + cell - .5f;
        final float edgeY = above + cell - .5f;
        final float band = spread * zoom;
        quad(x0 + size, y0, x1 - size, y0 + band, edgeX, above, edgeX, above + spread, color);
        quad(x0 + size, y1 - band, x1 - size, y1, edgeX, above + spread, edgeX, above, color);
        quad(x0, y0 + size, x0 + band, y1 - size, near, edgeY, near + spread, edgeY, color);
        quad(x1 - band, y0 + size, x1, y1 - size, near + spread, edgeY, near, edgeY, color);

    }

    /**
     * A line in any direction with round caps. The edges stay smooth, clipping does not apply.
     */
    public void stroke(
            final float x0,
            final float y0,
            final float x1,
            final float y1,
            final float thickness,
            final int color
    ) {

        final float fromX = projectX(x0);
        final float fromY = projectY(y0);
        final float spanX = projectX(x1) - fromX;
        final float spanY = projectY(y1) - fromY;
        final float length = (float) Math.hypot(spanX, spanY);
        final int opacity = Math.round((color >>> 24) * alpha);
        if (opacity == 0) {
            return;
        }
        final float stepX = length == 0 ? 1 : spanX / length;
        final float stepY = length == 0 ? 0 : spanY / length;
        final Atlas.Slot dot = atlas.icon(DOT, Math.max(2, Math.round(thickness * density)));
        final float half = dot.width() / 2f + 1;
        final float[] along = {-half, 0, length, length + half};
        final float[] across = {dot.x() - 1, dot.x() - 1 + half, dot.x() - 1 + half, dot.x() + dot.width() + 1};
        for (int i = 0; i < 3; i++) {
            final int at = reserve();
            final float ax = fromX + stepX * along[i];
            final float ay = fromY + stepY * along[i];
            final float bx = fromX + stepX * along[i + 1];
            final float by = fromY + stepY * along[i + 1];
            corner(at, 0, ax + stepY * half, ay - stepX * half);
            corner(at, 1, ax - stepY * half, ay + stepX * half);
            corner(at, 2, bx - stepY * half, by + stepX * half);
            corner(at, 3, bx + stepY * half, by - stepX * half);
            cover(at, across[i], dot.y() - 1, across[i + 1], dot.y() + dot.height() + 1);
            frame.colors[frame.count++] = opacity << 24 | color & 0xffffff;
        }

    }

    public void icon(final @NotNull Icon icon, final float x, final float y, final float size, final int color) {

        square(atlas.icon(icon, Math.round(size * density)), x, y, color);

    }

    private void square(final @NotNull Atlas.Slot slot, final float x, final float y, final int color) {

        final float x0 = Math.round(projectX(x));
        final float y0 = Math.round(projectY(y));
        quad(x0, y0, x0 + slot.width() * zoom, y0 + slot.height() * zoom,
                slot.x(), slot.y(), slot.x() + slot.width(), slot.y() + slot.height(), color);

    }

    /**
     * One line of text, vertically centred on the given coordinate.
     */
    public void text(
            final @NotNull Typeface face,
            final float size,
            final @NotNull CharSequence text,
            final float x,
            final float middle,
            final int color
    ) {

        text(face, size, text, 0, text.length(), x, middle, color);

    }

    void text(
            final @NotNull Typeface face,
            final float size,
            final @NotNull CharSequence text,
            final int start,
            final int end,
            final float x,
            final float middle,
            final int color
    ) {

        final float baseline = baseline(size, middle);
        final float scale = size * density * zoom;
        float pen = projectX(x);
        for (int i = start; i < end && pen < right; ) {
            final int codepoint = Character.codePointAt(text, i);
            glyph(face, size, codepoint, pen, baseline, color);
            pen += face.advance(codepoint) * scale;
            i += Character.charCount(codepoint);
        }

    }

    /**
     * Text that ends with an ellipsis when it is wider than the limit. Returns the drawn width.
     */
    public float clipped(
            final @NotNull Typeface face,
            final float size,
            final @NotNull CharSequence text,
            final float x,
            final float middle,
            final float limit,
            final int color
    ) {

        final int end = face.fit(text, 0, text.length(), size, limit);
        if (end == text.length()) {
            text(face, size, text, x, middle, color);
            return face.width(text, size);
        }
        final float dots = face.width("…", size);
        if (limit <= dots) {
            return 0;
        }
        final int cut = face.fit(text, 0, end, size, limit - dots);
        final float width = face.width(text, 0, cut, size);
        text(face, size, text, 0, cut, x, middle, color);
        text(face, size, "…", x + width, middle, color);
        return width + dots;

    }

    private float baseline(final float size, final float middle) {

        return Math.round(projectY(middle) + Typeface.MIDDLE * size * density * zoom);

    }

    private void glyph(
            final @NotNull Typeface face,
            final float size,
            final int codepoint,
            final float pen,
            final float baseline,
            final int color
    ) {

        if (codepoint <= ' ' || codepoint == 0xa0 || baseline < top || baseline - size * density * zoom * 1.3f > bottom) {
            return;
        }
        final int quarters = Math.round(size * density * 4);
        final float whole = zoom == 1 ? (float) Math.floor(pen) : pen;
        final int phase = zoom == 1 ? (int) ((pen - whole) * 4) & 3 : 0;
        final Atlas.Slot slot = atlas.glyph(face, codepoint, quarters, phase);
        final float x0 = whole + slot.left() * zoom;
        final float y0 = baseline + slot.top() * zoom;
        quad(x0, y0, x0 + slot.width() * zoom, y0 + slot.height() * zoom,
                slot.x(), slot.y(), slot.x() + slot.width(), slot.y() + slot.height(), color);

    }

    private void block(final float x0, final float y0, final float x1, final float y1, final int color) {

        final float u = atlas.white().x() + 1;
        final float v = atlas.white().y() + 1;
        quad(x0, y0, x1, y1, u, v, u, v, color);

    }

    /**
     * Records one quad. Texture coordinates come in texels.
     */
    private void quad(
            final float x0,
            final float y0,
            final float x1,
            final float y1,
            final float u0,
            final float v0,
            final float u1,
            final float v1,
            final int color
    ) {

        final float l = Math.max(x0, left);
        final float t = Math.max(y0, top);
        final float r = Math.min(x1, right);
        final float b = Math.min(y1, bottom);
        final int opacity = Math.round((color >>> 24) * alpha);
        if (r <= l || b <= t || opacity == 0) {
            return;
        }
        final float stepU = (u1 - u0) / (x1 - x0);
        final float stepV = (v1 - v0) / (y1 - y0);
        final int at = reserve();
        corner(at, 0, l, t);
        corner(at, 1, l, b);
        corner(at, 2, r, b);
        corner(at, 3, r, t);
        cover(at, u0 + (l - x0) * stepU, v0 + (t - y0) * stepV, u1 - (x1 - r) * stepU, v1 - (y1 - b) * stepV);
        frame.colors[frame.count++] = opacity << 24 | color & 0xffffff;

    }

    private int reserve() {

        if (frame.count == frame.colors.length) {
            frame.colors = Arrays.copyOf(frame.colors, frame.count * 2);
            frame.quads = Arrays.copyOf(frame.quads, frame.count * 2 * Frame.STRIDE);
        }
        return frame.count * Frame.STRIDE;

    }

    private void corner(final int at, final int index, final float x, final float y) {

        frame.quads[at + index * 2] = x;
        frame.quads[at + index * 2 + 1] = y;

    }

    private void cover(final int at, final float u0, final float v0, final float u1, final float v1) {

        frame.quads[at + 8] = u0 * TEXEL;
        frame.quads[at + 9] = v0 * TEXEL;
        frame.quads[at + 10] = u1 * TEXEL;
        frame.quads[at + 11] = v1 * TEXEL;

    }

}
