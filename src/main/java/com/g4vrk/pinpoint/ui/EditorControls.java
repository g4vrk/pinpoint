package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.config.ExportSettings;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

import static com.g4vrk.pinpoint.ui.Canvas.EDGE;
import static com.g4vrk.pinpoint.ui.Canvas.GOLD;
import static com.g4vrk.pinpoint.ui.Canvas.HOT;
import static com.g4vrk.pinpoint.ui.Canvas.INK;
import static com.g4vrk.pinpoint.ui.Canvas.MUTED;
import static com.g4vrk.pinpoint.ui.Canvas.TEXT;
import static com.g4vrk.pinpoint.ui.Canvas.tr;

/**
 * Layout and hit regions come from the same extraction pass, including during animation.
 */
final class EditorControls {

    static final int WIDTH = 190;
    static final int TOP = 45;
    static final List<String> TOOLS = List.of("pin", "box", "arrow", "comment", "list", "clear", "settings", "send", "close");
    private final List<Hit> hits = new ArrayList<>();
    private final Workshop view;
    private String tip = "";

    EditorControls(final @NotNull Workshop view) {

        this.view = view;

    }

    boolean inside(final int x, final int y) {

        for (final Hit hit : hits) {
            if (hit.contains(x, y)) {
                return true;
            }
        }
        return false;

    }

    boolean press(final int x, final int y) {

        for (final Hit hit : hits.reversed()) {
            if (hit.contains(x, y)) {
                hit.action.run();
                return true;
            }
        }
        return false;

    }

    void invalidate() {

        hits.clear();
        tip = "";

    }

    void draw(final @NotNull Canvas c, final float delta) {

        invalidate();
        toolbar(c);
        final int x = view.width - WIDTH - 8 + view.slide();
        final int y = TOP;
        switch (view.page) {
            case "edit" -> editor(c, x, y, delta);
            case "list" -> list(c, x, y);
            case "settings" -> settings(c, x, y, delta);
            case "result" -> result(c, x, y);
            default -> {
            }
        }
        if (!tip.isEmpty()) {
            final int w = Math.min(view.width - 6, c.font().width(tip) + 14);
            final int tx = Math.clamp(c.mx() - w / 2, 3, view.width - w - 3);
            final int ty = view.dockBelow ? view.height - 57 : 40;
            c.round(tx, ty, w, 17, 5, INK);
            c.clipped(tip, tx + 7, ty + 5, w - 14, TEXT);
        }

    }

    private void toolbar(final @NotNull Canvas c) {

        final int step = Math.min(27, (view.width - 38) / TOOLS.size());
        final int width = step * TOOLS.size() + 18;
        final int x = (view.width - width) / 2;
        final int y = view.dockBelow ? view.height - 37 : 7;
        c.card(x, y, width, 30);
        hits.add(new Hit(x, y, width, 30, () -> {}));
        int pos = x + 5;
        for (final String id : TOOLS) {
            if (id.equals("list") || id.equals("close")) {
                c.gui().fill(pos + 1, y + 8, pos + 2, y + 22, EDGE);
                pos += 4;
            }
            final boolean selected = id.equals(view.tool) || id.equals(view.page);
            final boolean hot = c.over(pos, y + 3, step, 24);
            if (hot) {
                tip = tr(id);
                if (id.equals("clear") && view.shortcutsEnabled() && !view.clearBinding.isUnbound()) {
                    tip += " · " + view.clearBinding.getTranslatedKeyMessage().getString();
                }
            }
            final boolean send = id.equals("send");
            if (selected || hot || send) {
                c.round(pos + 1, y + 4, step - 2, 22, 6, send ? hot ? GOLD : HOT : selected ? 0xff622610 : 0xff39231b);
            }
            c.icon(id.equals("clear") ? "trash" : id, pos + (step - 14) / 2, y + 8, 14, send ? INK : selected ? GOLD : TEXT);
            hits.add(new Hit(pos, y + 3, step, 24, () -> view.action(id)));
            pos += step;
        }
        if (x > 88) {
            c.card(8, y, 76, 30);
            c.icon("pin", 15, y + 8, 14, HOT);
            c.label("Pinpoint", 33, y + 11, TEXT);
            hits.add(new Hit(8, y, 76, 30, () -> view.action("list")));
        }

    }

    private void header(
            final @NotNull Canvas c,
            final int x,
            final int y,
            final int h,
            final @NotNull String title
    ) {

        c.card(x, y, WIDTH, h);
        hits.add(new Hit(x, y, WIDTH, h, () -> {}));
        c.clipped(title, x + 11, y + 11, WIDTH - 40, TEXT);
        c.icon("close", x + WIDTH - 22, y + 8, 13, MUTED);
        hits.add(new Hit(x + WIDTH - 28, y + 4, 24, 21, view::back));
        c.gui().fill(x + 10, y + 26, x + WIDTH - 10, y + 27, EDGE);

    }

    private void button(
            final @NotNull Canvas c,
            final int x,
            final int y,
            final int w,
            final @NotNull String label,
            final boolean active,
            final @NotNull Runnable action
    ) {

        final boolean hover = c.over(x, y, w, 19);
        final int fill = active ? (hover ? GOLD : HOT) : hover ? 0xff503127 : 0xff2d2522;
        c.round(x, y, w, 19, 3, fill);
        c.clipped(label, x + Math.max(2, (w - c.font().width(label)) / 2), y + 6, w - 4, active ? INK : TEXT);
        hits.add(new Hit(x, y, w, 19, action));

    }

    private void editor(final @NotNull Canvas c, final int x, final int y, final float delta) {

        final Note note = view.session.draft();
        header(c, x, y, 180, "#" + (view.session.editing() + 1) + "  " + label(note));
        for (int i = 0; i < Note.TYPES.length; i++) {
            final String type = Note.TYPES[i];
            button(c, x + 9 + i * 43, y + 33, 41, tr(type), view.kind.equals(type), () -> view.kind = type);
        }
        c.round(x + 9, y + 59, 172, 58, 5, EDGE);
        c.round(x + 10, y + 60, 170, 56, 4, INK);
        view.input.setX(x + 14);
        view.input.setY(y + 63);
        view.input.extractRenderState(c.gui(), c.mx(), c.my(), delta);
        for (int i = 0; i < Note.COLORS.length; i++) {
            final int color = Note.COLORS[i];
            final int left = x + 10 + i * 19;
            if (view.tint == color) {
                c.round(left, y + 123, 15, 15, 7, TEXT);
            }
            c.round(left + 2, y + 125, 11, 11, 5, color);
            hits.add(new Hit(left, y + 123, 15, 15, () -> view.tint = color));
        }
        c.label("Shift + Enter", x + 109, y + 127, MUTED);
        if (view.session.editing() < view.notes.size()) {
            c.icon("trash", x + 13, y + 151, 14, HOT);
            hits.add(new Hit(x + 8, y + 146, 26, 24, view::delete));
        }
        button(c, x + 44, y + 149, 62, tr("cancel"), false, view::back);
        button(c, x + 110, y + 149, 71, tr("save"), true, view::save);

    }

    private void list(final @NotNull Canvas c, final int x, final int y) {

        final int count = view.notes.size();
        final int rows = view.rows();
        view.offset = Math.clamp(view.offset, 0, Math.max(0, count - rows));
        final int bottom = 32 + Math.max(1, Math.min(count, rows)) * 32;
        header(c, x, y, bottom + (count == 0 ? 8 : 32), tr("list"));
        final int counter = x + 18 + c.font().width(tr("list"));
        c.round(counter, y + 7, 22, 15, 6, 0xff522310);
        c.label(Integer.toString(count), counter + 11 - c.font().width(Integer.toString(count)) / 2, y + 11, GOLD);
        if (count == 0) {
            c.label(tr("empty"), x + 12, y + 42, MUTED);
        } else {
            button(c, x + 9, y + bottom + 5, 172, tr("clear"), false, view::clearAll);
        }
        for (int i = view.offset; i < Math.min(count, view.offset + rows); i++) {
            final int index = i;
            final int top = y + 32 + (i - view.offset) * 32;
            final Note note = view.notes.get(i);
            if (c.over(x + 5, top, WIDTH - 10, 31)) {
                c.round(x + 5, top, WIDTH - 10, 31, 5, 0xff39231b);
            }
            c.badge(i + 1, x + 20, top + 15, note.color(), false, note.created());
            c.clipped(tr(note.type()) + " · " + label(note), x + 37, top + 5, 139, note.color());
            c.clipped(note.text().lines().findFirst().orElse(""), x + 37, top + 17, 139, TEXT);
            hits.add(new Hit(x + 5, top, WIDTH - 10, 31, () -> view.edit(note, index)));
        }
        if (count > rows) {
            final int top = y + 32 + view.offset * (rows * 32 - 16) / (count - rows);
            c.round(x + WIDTH - 6, top, 2, 16, 1, GOLD);
        }

    }

    private static @NotNull String label(final @NotNull Note note) {

        return note.previousView() ? tr("previousView") : note.target().label();

    }

    private void settings(final @NotNull Canvas c, final int x, final int y, final float delta) {

        final ExportSettings cfg = view.config;
        header(c, x, y, 184, tr("settings"));
        button(c, x + 9, y + 32, 172, tr("clean") + "  " + tr(cfg.saveClean ? "on" : "off"), cfg.saveClean, () -> cfg.saveClean = !cfg.saveClean);
        button(c, x + 9, y + 55, 84, tr("chat") + "  " + cfg.chatLines, false, () -> cfg.chatLines = next(cfg.chatLines));
        button(c, x + 97, y + 55, 84, tr("logs") + "  " + cfg.logLines, false, () -> cfg.logLines = next(cfg.logLines));
        c.label(tr("endpoint"), x + 11, y + 82, MUTED);
        c.round(x + 9, y + 94, 172, 20, 4, INK);
        view.url.setX(x + 13);
        view.url.setY(y + 100);
        view.url.extractRenderState(c.gui(), c.mx(), c.my(), delta);
        button(c, x + 9, y + 119, 172, "Webhook   " + tr(cfg.upload ? "on" : "off"), cfg.upload, view::toggleUpload);
        c.clipped(tr("privacy"), x + 10, y + 143, 170, MUTED);
        button(c, x + 9, y + 157, 172, tr("save"), true, view::back);

    }

    private static int next(final int value) {

        return value < 10 ? 10 : value < 25 ? 25 : value < 50 ? 50 : value < 100 ? 100 : 0;

    }

    private void result(final @NotNull Canvas c, final int x, final int y) {

        header(c, x, y, 126, tr(view.packet.status()));
        c.icon("copy", x + 13, y + 36, 14, GOLD);
        c.icon("folder", x + 13, y + 61, 14, GOLD);
        button(c, x + 35, y + 34, 146, tr("copy"), false, view::copy);
        button(c, x + 35, y + 59, 146, tr("folder"), false, view::folder);
        c.icon("send", x + 13, y + 86, 14, GOLD);
        button(c, x + 35, y + 84, 146, tr("agent"), true, view::agent);
        if (c.over(x + 35, y + 84, 146, 19)) {
            tip = tr("agentHint");
        }
        c.clipped(tr("privacy"), x + 10, y + 110, 170, MUTED);

    }

    /**
     * A clickable area in logical GUI pixels.
     */
    private record Hit(int x, int y, int w, int h, @NotNull Runnable action) {

        boolean contains(final int mx, final int my) {

            return mx >= x && mx < x + w && my >= y && my < y + h;

        }

    }

}
