package com.g4vrk.pinpoint.ui;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Distinguishes a click on a tool from dragging its toolbar. Store relative
 * positions so saved panels stay reachable after resizing or changing GUI scale.
 */
final class PanelDrag {

    private final Workshop view;
    private @Nullable Runnable click;
    private boolean toolbar;
    private boolean moved;
    private int startX;
    private int startY;
    private int offsetX;
    private int offsetY;
    private int x;
    private int y;
    private int width;

    PanelDrag(final @NotNull Workshop view) {

        this.view = view;

    }

    void start(
            final boolean bar,
            final @NotNull Runnable action,
            final int mx,
            final int my,
            final int left,
            final int top,
            final int w
    ) {

        toolbar = bar;
        click = action;
        moved = false;
        startX = mx;
        startY = my;
        offsetX = mx - left;
        offsetY = my - top;
        width = w;

    }

    boolean drag(final int mx, final int my) {

        if (click == null) {
            return false;
        }
        moved |= Math.abs(mx - startX) + Math.abs(my - startY) > 3;
        x = Math.clamp(mx - offsetX, 0, Math.max(0, view.width - width));
        y = Math.clamp(my - offsetY, 0, Math.max(0, view.height - height()));
        return true;

    }

    boolean release(final int mx, final int my) {

        final Runnable action = click;
        if (action == null) {
            return false;
        }
        drag(mx, my);
        click = null;
        if (!moved) {
            action.run();
            return true;
        }
        final double horizontal = (double) x / Math.max(1, view.width - width);
        final double vertical = (double) y / Math.max(1, view.height - height());
        if (toolbar) {
            view.config.toolbarX = horizontal;
            view.config.toolbarY = vertical;
        } else {
            view.config.cardX = horizontal;
            view.config.cardY = vertical;
        }
        persist();
        return true;

    }

    private int height() {

        return toolbar ? 30 : 180;

    }

    boolean cancel() {

        final boolean active = click != null;
        click = null;
        return active;

    }

    void switchSide() {

        cancel();
        final int range = Math.max(1, view.height - 30);
        final double margin = Math.min(0.5, 7.0 / range);
        view.config.toolbarY = view.config.toolbarY > 0.5 ? margin : 1 - margin;
        persist();

    }

    private void persist() {

        view.controls.invalidate();
        if (!view.config.save()) {
            view.notifyUser("error");
        }

    }

    int left(final boolean bar, final int w, final int fallback) {

        if (click != null && moved && toolbar == bar) {
            return x;
        }
        return position(bar ? view.config.toolbarX : view.config.cardX, view.width - w, fallback);

    }

    int top(final boolean bar, final int fallback) {

        if (click != null && moved && toolbar == bar) {
            return y;
        }
        return position(bar ? view.config.toolbarY : view.config.cardY, view.height - (bar ? 30 : 180), fallback);

    }

    private static int position(final double fraction, final int available, final int fallback) {

        final int limit = Math.max(0, available);
        return fraction >= 0 && fraction <= 1 ? (int) Math.round(limit * fraction) : Math.clamp(fallback, 0, limit);

    }

}
