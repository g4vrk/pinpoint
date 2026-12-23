package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.target.Point;
import com.g4vrk.pinpoint.target.Target;
import com.g4vrk.pinpoint.target.TargetPicker;
import com.g4vrk.pinpoint.target.WorldView;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Scene layer shared by interactive mode and the annotated screenshot.
 */
final class MarkerLayer {

    private final Workshop view;
    private final Lasso lasso = new Lasso();
    private int startX;
    private int startY;
    private long revision;
    private boolean dragging;
    private long circled;

    MarkerLayer(final @NotNull Workshop view) {

        this.view = view;

    }

    void draw(final @NotNull Canvas c, final boolean interactive) {

        if (dragging && changedView() && (lasso.moved() || dragged(c.mx(), c.my()))) {
            cancel();
        }
        final List<Note> notes = view.notes;
        for (int i = 0; i < notes.size(); i++) {
            if (view.session.editing() == i) {
                continue;
            }
            paint(c, notes.get(i), i, false);
        }
        if (!interactive) {
            return;
        }
        if (view.page.equals("edit")) {
            paint(c, view.session.draft(), view.session.editing(), true);
        } else if (dragging && view.tool.equals("lasso")) {
            lasso.draw(c);
        } else if (dragging && dragged(c.mx(), c.my())) {
            shape(c, view.tool, startX, startY, c.mx(), c.my(), Canvas.MINT);
        } else if (view.page.isEmpty() && !c.covered()) {
            hover(c);
        }

    }

    private void paint(final @NotNull Canvas c, final @NotNull Note note, final int index, final boolean active) {

        final Point p = note.location(view.original, view.width, view.height);
        if (p == null) {
            return;
        }
        final int color = active ? NoteTag.color(view.kind) : note.color();
        final Target target = note.target();
        if (active && circled == note.created() && !changedView()) {
            lasso.draw(c);
        } else if (target.width() > 1 && target.height() > 1) {
            final int left = target.x() * view.width / note.width();
            final int top = target.y() * view.height / note.height();
            c.frame(left - 1, top - 1, left + target.width() * view.width / note.width(), top + target.height() * view.height / note.height(), color);
        }
        if (note.tool().equals("box") || note.tool().equals("arrow")) {
            shape(c, note.tool(), p.x(), p.y(), note.endX() * view.width / note.width(), note.endY() * view.height / note.height(), color);
        }
        if (p.distance() >= 0) {
            final String distance = Math.round(p.distance()) + " m";
            c.caption(distance, p.x() * c.unit() + 19, p.y() * c.unit(), Canvas.captionWidth(distance));
        }
        c.badge(index + 1, p.x(), p.y(), color, active, note.created());

    }

    private static void shape(
            final @NotNull Canvas c,
            final @NotNull String tool,
            final int x,
            final int y,
            final int ex,
            final int ey,
            final int color
    ) {

        if (tool.equals("arrow")) {
            c.arrow(x, y, ex, ey, color);
        } else {
            c.frame(x, y, ex, ey, color);
        }

    }

    private void hover(final @NotNull Canvas c) {

        if (!view.tool.equals("lasso")) {
            c.wire(c.mx() - 5, c.my(), c.mx() + 5, c.my(), Canvas.MINT);
            c.wire(c.mx(), c.my() - 5, c.mx(), c.my() + 5, Canvas.MINT);
            return;
        }
        final Target target = pick(view.original, c.mx(), c.my(), false);
        if (target.volume() != null) {
            outline(c, target.volume());
        } else if (target.width() > 1 && target.height() > 1) {
            c.frame(target.x() - 1, target.y() - 1, target.x() + target.width(), target.y() + target.height(), Canvas.MINT);
        }
        final float width = Math.min(320, Canvas.captionWidth(target.label()));
        final float x = Math.clamp(c.mx() * c.unit() + 22, 6, Math.max(6, c.painter().width() - width - 6));
        final float y = c.my() * c.unit();
        c.caption(target.label(), x, y > c.painter().height() - 60 ? y - 32 : y + 32, width);

    }

    /**
     * Where the edited target is, in kit units. Null when it cannot be seen now.
     */
    @Nullable Area selection(final @NotNull Canvas c) {

        if (!view.page.equals("edit")) {
            return null;
        }
        final Note note = view.session.draft();
        final Point p = note.location(view.original, view.width, view.height);
        if (p == null) {
            return null;
        }
        if (circled == note.created() && !changedView()) {
            return lasso.area(c.unit());
        }
        final Target target = note.target();
        final float x = p.x() * c.unit();
        final float y = p.y() * c.unit();
        if (p.distance() >= 0 || target.width() <= 1 || target.height() <= 1) {
            return new Area(x - 40, y - 40, x + 40, y + 40);
        }
        final float scaleX = c.unit() * view.width / note.width();
        final float scaleY = c.unit() * view.height / note.height();
        return new Area(target.x() * scaleX, target.y() * scaleY, (target.x() + target.width()) * scaleX, (target.y() + target.height()) * scaleY);

    }

    /**
     * A rectangle in kit units.
     */
    record Area(float left, float top, float right, float bottom) {

    }

    private static void outline(final @NotNull Canvas c, final @NotNull AABB box) {

        final Point[] corners = new Point[8];
        for (int i = 0; i < 8; i++) {
            final Vec3 corner = new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ);
            final Point a = WorldView.project(corner);
            corners[i] = a;
            if (a == null) {
                continue;
            }
            for (int bit = 1; bit <= 4; bit *= 2) {
                final Point b = corners[i ^ bit];
                if (b != null) {
                    c.wire(a.x(), a.y(), b.x(), b.y(), Canvas.MINT);
                }
            }
        }

    }

    private static @NotNull Target pick(
            final @Nullable Screen owner,
            final int x,
            final int y,
            final boolean snapshot
    ) {

        try {
            return TargetPicker.pick(owner, x, y, snapshot);
        } catch (final RuntimeException | LinkageError ignored) {
            return point(owner, x, y);
        }

    }

    private static @NotNull Target point(final @Nullable Screen screen, final int x, final int y) {

        final Map<String, String> data = screen == null ? Map.of() : Map.of("screen", screen.getClass().getName(), "title", screen.getTitle().getString());
        return new Target("point", Canvas.tr("area"), x, y, 1, 1, data, null, "");

    }

    void begin(final int x, final int y) {

        for (int i = view.notes.size() - 1; i >= 0; i--) {
            final Note note = view.notes.get(i);
            final Point pin = note.location(view.original, view.width, view.height);
            if (pin != null && Math.hypot(x - pin.x(), y - pin.y()) <= 10) {
                view.edit(note, i);
                return;
            }
        }
        startX = x;
        startY = y;
        lasso.start(x, y);
        revision = WorldView.revision();
        dragging = true;
        circled = 0;

    }

    void drag(final int x, final int y) {

        if (dragging && view.tool.equals("lasso")) {
            lasso.add(x, y);
        }

    }

    boolean cancel() {

        final boolean active = dragging;
        dragging = false;
        return active;

    }

    private boolean changedView() {

        return view.original == null && revision != WorldView.revision();

    }

    private boolean dragged(final int x, final int y) {

        return Math.hypot(x - startX, y - startY) > 4;

    }

    void release(final int x, final int y) {

        drag(x, y);
        if (!cancel()) {
            return;
        }
        final boolean freehand = view.tool.equals("lasso");
        final boolean drag = freehand ? lasso.moved() : dragged(x, y);
        if (drag && changedView()) {
            return;
        }
        if (!drag && (view.tool.equals("box") || view.tool.equals("arrow"))) {
            return;
        }
        final Target target;
        if (freehand && drag) {
            target = lasso.select((px, py, snapshot) -> pick(view.original, px, py, snapshot));
            if (target == null) {
                return;
            }
        } else {
            target = freehand ? pick(view.original, startX, startY, true) : point(view.original, startX, startY);
        }
        final String tool = freehand && !drag ? "pin" : view.tool;
        final int px = freehand && drag ? target.x() : startX;
        final int py = freehand && drag ? target.y() : startY;
        final Note note = new Note(target, tool, px, py, freehand ? px : x, freehand ? py : y, view.width, view.height, "", "", System.nanoTime(), WorldView.revision());
        if (freehand && drag) {
            circled = note.created();
        }
        view.edit(note, view.notes.size());

    }

}
