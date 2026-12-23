package com.g4vrk.pinpoint.ui.kit;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Click areas registered while painting. The last painted area under the pointer wins, and lower
 * layers do not even highlight below a popover.
 */
public final class Pointer {

    private static final long TIP_DELAY = 450_000_000L;

    private final List<Zone> zones = new ArrayList<>();
    private float x;
    private float y;
    private float density = 1;
    private @Nullable Drag drag;
    private String tip = "";
    private String tipShown = "";
    private long tipSince;

    private record Zone(float left, float top, float right, float bottom, @Nullable Runnable press) {

        private boolean contains(final float x, final float y) {

            return x >= left && x < right && y >= top && y < bottom;

        }

    }

    /**
     * A gesture that keeps the pointer until the button is released. Coordinates are in units.
     */
    public interface Drag {

        void move(float x, float y);

        default void release() {
        }

    }

    /**
     * Starts a frame with the pointer position in physical pixels.
     */
    public void begin(final @NotNull Painter painter, final float x, final float y) {

        this.x = x;
        this.y = y;
        density = painter.density();
        zones.clear();
        if (!tip.equals(tipShown)) {
            tipShown = tip;
            tipSince = painter.now();
        }
        tip = "";

    }

    /**
     * Registers an area in the current painter transform and clip.
     *
     * @return true while the pointer is over it
     */
    public boolean zone(
            final @NotNull Painter painter,
            final float x,
            final float y,
            final float width,
            final float height,
            final @Nullable Runnable press
    ) {

        final Zone zone = new Zone(
                Math.max(painter.left, painter.projectX(x)),
                Math.max(painter.top, painter.projectY(y)),
                Math.min(painter.right, painter.projectX(x + width)),
                Math.min(painter.bottom, painter.projectY(y + height)),
                press
        );
        zones.add(zone);
        return drag == null && press != null && zone.contains(this.x, this.y);

    }

    /**
     * A short explanation of the hovered control.
     */
    public void tip(final @NotNull String text) {

        tip = text;

    }

    /**
     * Presses the topmost area.
     *
     * @return true when the point belongs to the interface at all
     */
    public boolean press(final float x, final float y) {

        this.x = x;
        this.y = y;
        tipSince = Long.MAX_VALUE;
        for (int i = zones.size() - 1; i >= 0; i--) {
            final Zone zone = zones.get(i);
            if (zone.contains(x, y)) {
                if (zone.press() != null) {
                    zone.press().run();
                }
                return true;
            }
        }
        return false;

    }

    public void drag(final @NotNull Drag gesture) {

        drag = gesture;
        gesture.move(unitX(), unitY());

    }

    public void move(final float x, final float y) {

        this.x = x;
        this.y = y;
        if (drag != null) {
            drag.move(unitX(), unitY());
        }

    }

    /**
     * Whether something of the last frame lies at this point.
     */
    public boolean covers(final float x, final float y) {

        return zones.stream().anyMatch(zone -> zone.contains(x, y));

    }

    /**
     * Forgets the zones of the last frame, so a second click cannot repeat an action that already ran.
     */
    public void clear() {

        zones.clear();

    }

    public void release() {

        final Drag gesture = drag;
        drag = null;
        if (gesture != null) {
            gesture.release();
        }

    }

    public float unitX() {

        return x / density;

    }

    public float unitY() {

        return y / density;

    }

    /**
     * Paints the hint of the control hovered in this frame. Call last.
     */
    public void hint(final @NotNull Painter painter, final @NotNull Theme theme) {

        if (tip.isEmpty() || !tip.equals(tipShown) || painter.now() - tipSince < TIP_DELAY) {
            return;
        }
        final float width = Typeface.SANS.width(tip, 12) + 16;
        final float left = Math.clamp(unitX() - width / 2, 4, Math.max(4, painter.width() - width - 4));
        final float top = unitY() > 60 ? unitY() - 34 : unitY() + 20;
        painter.round(left, top, width, 24, 7, theme.accent().raised());
        painter.outline(left, top, width, 24, 7, theme.line());
        painter.text(Typeface.SANS, 12, tip, left + 8, top + 12, theme.text());

    }

}
