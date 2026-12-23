package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.ui.kit.Icon;
import com.g4vrk.pinpoint.ui.kit.Painter;
import com.g4vrk.pinpoint.ui.kit.Pointer;
import com.g4vrk.pinpoint.ui.kit.Theme;
import com.g4vrk.pinpoint.ui.kit.Typeface;
import org.jetbrains.annotations.NotNull;

/**
 * Side list of notes. The edited one opens in place, the grip reorders the rest.
 */
final class NoteList {

    private static final float ROW = 46;
    private static final float STEP = ROW + 6;
    private static final float FOOTER = Control.HEIGHT + 8;
    private final Workshop view;
    private int rows = 1;
    private int grabbed = -1;
    private int drop;

    NoteList(final @NotNull Workshop view) {

        this.view = view;

    }

    int rows() {

        return rows;

    }

    /**
     * Fits as many rows as the space allows and returns the height of the content.
     */
    float layout(final float width, final float available) {

        final int count = view.notes.size();
        if (count == 0) {
            return ROW;
        }
        final float form = form(width);
        rows = Math.max(1, (int) ((available - FOOTER - form) / STEP));
        view.offset = Math.clamp(view.offset, 0, Math.max(0, count - rows));
        if (form > 0) {
            view.offset = Math.clamp(view.offset, Math.max(0, view.session.editing() - rows + 1), view.session.editing());
        }
        return Math.min(rows, count) * STEP + form + FOOTER;

    }

    private float form(final float width) {

        return view.page.equals("edit") ? view.controls.form.height(width - 20) + 12 : 0;

    }

    void draw(final @NotNull Canvas c, final float x, final float y, final float width) {

        final int count = view.notes.size();
        if (count == 0) {
            c.painter().text(Typeface.SANS, 14, Canvas.tr("empty"), x + 4, y + ROW / 2, c.theme().muted());
            return;
        }
        float top = y;
        for (int i = view.offset; i < Math.min(count, view.offset + rows); i++) {
            final boolean open = view.page.equals("edit") && view.session.editing() == i;
            final float height = open ? ROW + form(width) : ROW;
            row(c, i, open, x, top, width, height, y);
            if (open) {
                view.controls.form.draw(c, x + 10, top + ROW, width - 20);
            }
            top += height + STEP - ROW;
        }
        if (count > rows) {
            final float track = top - y - 6;
            final float thumb = track * rows / count;
            c.painter().round(x + width + 5, y + (track - thumb) * view.offset / (count - rows), 3, thumb, 1.5f, c.theme().dot());
        }
        final float export = width - Control.SQUARE - 8;
        Control.button(c, "share", Canvas.tr("friend"), false, x, top + 4, export, () -> view.export.start(true));
        if (Control.square(c, "trash", x + export + 8, top + 3, false, view::clearAll)) {
            c.pointer().tip(Canvas.tr("clear"));
        }

    }

    private void row(
            final @NotNull Canvas c,
            final int index,
            final boolean open,
            final float x,
            final float y,
            final float width,
            final float height,
            final float first
    ) {

        final Painter painter = c.painter();
        final Theme theme = c.theme();
        final Note note = view.notes.get(index);
        final boolean hover = !open && Control.zone(c, x, y, width, ROW, () -> view.open(index));
        painter.round(x, y, width, height, 12, open || grabbed == index ? theme.accent().soft() : hover ? theme.hover() : theme.field());
        painter.outline(x, y, width, height, 12, theme.line());
        if (view.page.equals("list") && view.notes.size() > 1) {
            c.pointer().zone(painter, x, y, 30, ROW, () -> c.pointer().drag(reorder(index, first)));
            painter.icon(Icon.of("grip-vertical"), x + 9, y + ROW / 2 - 8, 16, theme.muted());
        }
        final float middle = y + ROW / 2;
        c.disc(index + 1, x + 43, middle, 11, note.color());
        final String text = note.text().lines().findFirst().orElse("");
        final String target = (note.type().isEmpty() ? "" : Canvas.tr(note.type()) + " · ") + label(note);
        final float limit = width - 64 - 34;
        if (text.isBlank()) {
            painter.clipped(Typeface.SANS, 14, target, x + 64, middle, limit, theme.text());
        } else {
            painter.clipped(Typeface.SANS, 14, text, x + 64, middle - 8, limit, theme.text());
            painter.clipped(Typeface.SANS, 12, target, x + 64, middle + 10, limit, theme.muted());
        }
        painter.icon(Icon.of(open ? "chevron-down" : "chevron-right"), x + width - 28, middle - 8, 16, theme.muted());
        if (grabbed >= 0 && drop == index && drop != grabbed) {
            painter.round(x, drop < grabbed ? y - 4 : y + ROW + 2, width, 2, 1, theme.accent().color());
        }

    }

    private @NotNull Pointer.Drag reorder(final int index, final float first) {

        return new Pointer.Drag() {

            @Override
            public void move(final float x, final float y) {

                grabbed = index;
                final int last = Math.min(rows, view.notes.size() - view.offset) - 1;
                drop = view.offset + Math.clamp((int) Math.floor((y - first) / STEP), 0, last);

            }

            @Override
            public void release() {

                grabbed = -1;
                if (view.page.equals("list") && drop != index) {
                    view.reorder(index, drop);
                }

            }

        };

    }

    static @NotNull String label(final @NotNull Note note) {

        return note.previousView() ? Canvas.tr("previousView") : note.target().label();

    }

}
