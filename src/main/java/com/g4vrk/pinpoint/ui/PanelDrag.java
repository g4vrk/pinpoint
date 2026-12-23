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
    private float startX;
    private float startY;
    private float offsetX;
    private float offsetY;
    private float x;
    private float y;
    private float width;
    private float height;
    private float screenWidth;
    private float screenHeight;

    PanelDrag(final @NotNull Workshop view) {

        this.view = view;

    }

    void resize(final float width, final float height) {

        screenWidth = width;
        screenHeight = height;

    }

    void start(
            final boolean bar,
            final @NotNull Runnable action,
            final float left,
            final float top,
            final float w,
            final float h
    ) {

        toolbar = bar;
        click = action;
        moved = false;
        startX = view.pointer.unitX();
        startY = view.pointer.unitY();
        offsetX = startX - left;
        offsetY = startY - top;
        width = w;
        height = h;

    }

    boolean drag(final float mx, final float my) {

        if (click == null) {
            return false;
        }
        moved |= Math.abs(mx - startX) + Math.abs(my - startY) > 3;
        x = Math.clamp(mx - offsetX, 0, Math.max(0, screenWidth - width));
        y = Math.clamp(my - offsetY, 0, Math.max(0, screenHeight - height));
        return true;

    }

    boolean release(final float mx, final float my) {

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
        final double horizontal = (double) x / Math.max(1, screenWidth - width);
        final double vertical = (double) y / Math.max(1, screenHeight - height);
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

    boolean cancel() {

        final boolean active = click != null;
        click = null;
        return active;

    }

    void switchSide() {

        cancel();
        final float range = Math.max(1, screenHeight - EditorControls.BAR);
        final double margin = Math.min(0.5, 16.0 / range);
        view.config.toolbarY = view.config.toolbarY > 0.5 ? margin : 1 - margin;
        persist();

    }

    private void persist() {

        view.controls.invalidate();
        if (!view.config.save()) {
            view.notifyUser("error");
        }

    }

    float left(final boolean bar, final float w, final float fallback) {

        if (click != null && moved && toolbar == bar) {
            return x;
        }
        return position(bar ? view.config.toolbarX : view.config.cardX, screenWidth - w, fallback);

    }

    float top(final boolean bar, final float h, final float fallback) {

        if (click != null && moved && toolbar == bar) {
            return y;
        }
        return position(bar ? view.config.toolbarY : view.config.cardY, screenHeight - h, fallback);

    }

    private static float position(final double fraction, final float available, final float fallback) {

        final float limit = Math.max(0, available);
        return fraction >= 0 && fraction <= 1 ? (float) (limit * fraction) : Math.clamp(fallback, 0, limit);

    }

}
