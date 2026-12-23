package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.target.Target;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Bounded freehand path in scaled screen pixels. The closing edge is implicit.
 * Only release performs hit tests, with one detailed snapshot of the chosen hit.
 */
final class Lasso {

    private static final int LIMIT = 512;
    private final int[] xs = new int[LIMIT];
    private final int[] ys = new int[LIMIT];
    private int size;
    private int left;
    private int top;
    private int right;
    private int bottom;

    void start(final int x, final int y) {

        size = 1;
        xs[0] = left = right = x;
        ys[0] = top = bottom = y;

    }

    void add(final int x, final int y) {

        if (Math.abs(x - xs[size - 1]) + Math.abs(y - ys[size - 1]) < 2) {
            return;
        }
        if (size == LIMIT) {
            for (int i = 1; i < LIMIT / 2; i++) {
                xs[i] = xs[i * 2];
                ys[i] = ys[i * 2];
            }
            size /= 2;
        }
        xs[size] = x;
        ys[size++] = y;
        left = Math.min(left, x);
        right = Math.max(right, x);
        top = Math.min(top, y);
        bottom = Math.max(bottom, y);

    }

    boolean moved() {

        return right - left > 4 || bottom - top > 4;

    }

    void draw(final @NotNull Canvas canvas) {

        for (int i = 1; i < size; i++) {
            canvas.line(xs[i - 1], ys[i - 1], xs[i], ys[i], Canvas.GOLD, false);
        }

    }

    boolean contains(final int x, final int y) {

        boolean inside = false;
        for (int i = 0, j = size - 1; i < size; j = i++) {
            if ((ys[i] > y) != (ys[j] > y)
                    && x < xs[i] + (double) (xs[j] - xs[i]) * (y - ys[i]) / (ys[j] - ys[i])) {
                inside = !inside;
            }
        }
        return inside;

    }

    /**
     * Prefer foreground controls or entities to scenery behind them. Sample from the
     * middle outwards, excluding gaps in concave outlines and empty screen points.
     */
    @Nullable Target select(final @NotNull Picker picker) {

        final List<Probe> probes = new ArrayList<>(49);
        for (int row = -3; row <= 3; row++) {
            for (int column = -3; column <= 3; column++) {
                final int x = left + (int) Math.round((right - left) * (0.5 + column / 7.0));
                final int y = top + (int) Math.round((bottom - top) * (0.5 + row / 7.0));
                if (contains(x, y)) {
                    probes.add(new Probe(x, y, row * row + column * column));
                }
            }
        }
        probes.sort(Comparator.comparingInt(Probe::distance));
        Probe block = null;
        for (final Probe probe : probes) {
            final Target hit = picker.pick(probe.x(), probe.y(), false);
            if (hit.kind().equals("point")) {
                continue;
            }
            if (hit.kind().equals("block")) {
                if (block == null) {
                    block = probe;
                }
                continue;
            }
            return picker.pick(probe.x(), probe.y(), true);
        }
        return block == null ? null : picker.pick(block.x(), block.y(), true);

    }

    @FunctionalInterface
    interface Picker {

        @NotNull Target pick(final int x, final int y, final boolean snapshot);

    }

    private record Probe(int x, int y, int distance) {

    }

}
