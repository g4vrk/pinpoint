package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.ui.kit.Icon;
import com.g4vrk.pinpoint.ui.kit.Painter;
import com.g4vrk.pinpoint.ui.kit.Theme;
import com.g4vrk.pinpoint.ui.kit.Typeface;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.g4vrk.pinpoint.ui.Canvas.tr;

/**
 * Toolbar and panels in kit units. Layout and hit regions come from the same pass, including during animation.
 */
final class EditorControls {

    static final List<String> TOOLS = List.of("lasso", "box", "arrow", "comment", "list", "clear", "settings", "send", "close");
    static final float BAR = 48;
    private static final float WIDTH = 348;
    private static final float PAD = 14;
    private static final float HEADER = 50;
    private static final float EDGE = 16;
    private static final float TOP = EDGE + BAR + 12;
    final PanelDrag panels;
    final NoteForm form;
    final NoteList list;
    private final Workshop view;
    private final SettingsForm settings;
    private float cardX = Float.NaN;
    private float cardY;

    EditorControls(final @NotNull Workshop view) {

        this.view = view;
        panels = new PanelDrag(view);
        form = new NoteForm(view);
        list = new NoteList(view);
        settings = new SettingsForm(view);

    }

    /**
     * Drops the hit regions and the place of the card until the next frame.
     */
    void invalidate() {

        view.pointer.clear();
        cardX = Float.NaN;

    }

    void draw(final @NotNull Canvas c, final @Nullable MarkerLayer.Area selection) {

        panels.resize(c.painter().width(), c.painter().height());
        toolbar(c);
        if (view.page.isEmpty()) {
            return;
        }
        final Painter painter = c.painter();
        final float right = painter.width() - WIDTH - EDGE;
        final float content = switch (view.page) {
            case "edit" -> view.listed ? list.layout(WIDTH - PAD * 2, painter.height() - TOP - HEADER - PAD - EDGE) : form.height(WIDTH - PAD * 2);
            case "list" -> list.layout(WIDTH - PAD * 2, painter.height() - TOP - HEADER - PAD - EDGE);
            case "settings" -> SettingsForm.HEIGHT;
            default -> 156;
        };
        final float height = HEADER + content + PAD;
        final boolean card = view.page.equals("edit") && !view.listed;
        if (card && Float.isNaN(cardX)) {
            place(painter, selection, height);
        }
        final float x = card ? panels.left(false, WIDTH, cardX) : right;
        final float y = card ? panels.top(false, height, cardY) : TOP;
        final float shown = painter.entrance(view.opened(), .2f);
        painter.save();
        painter.fade(shown);
        painter.zoom(x + WIDTH / 2, y + height / 2, .96f + .04f * shown);
        header(c, x, y, height, card);
        final float left = x + PAD;
        final float top = y + HEADER;
        switch (view.page) {
            case "edit", "list" -> {
                if (card) {
                    form.draw(c, left, top, WIDTH - PAD * 2);
                } else {
                    list.draw(c, left, top, WIDTH - PAD * 2);
                }
            }
            case "settings" -> settings.draw(c, left, top, WIDTH - PAD * 2);
            default -> result(c, left, top, WIDTH - PAD * 2);
        }
        painter.restore();

    }

    /**
     * Puts the card beside the selection, on the side with enough space, and keeps it there while it is open.
     */
    private void place(final @NotNull Painter painter, final @Nullable MarkerLayer.Area selection, final float height) {

        final float limitX = painter.width() - WIDTH - EDGE;
        final float limitY = Math.max(EDGE, painter.height() - height - EDGE);
        if (selection == null) {
            cardX = limitX;
            cardY = Math.min(TOP, limitY);
            return;
        }
        cardY = Math.clamp((selection.top() + selection.bottom() - height) / 2, Math.min(TOP, limitY), limitY);
        if (selection.right() + 24 <= limitX) {
            cardX = selection.right() + 24;
        } else if (selection.left() - 24 - WIDTH >= EDGE) {
            cardX = selection.left() - 24 - WIDTH;
        } else {
            cardX = limitX;
        }

    }

    private void toolbar(final @NotNull Canvas c) {

        final float step = Control.SQUARE + 4;
        final float width = step * TOOLS.size() + 8 + 26;
        final float x = panels.left(true, width, (c.painter().width() - width) / 2);
        final float y = panels.top(true, BAR, EDGE);
        Control.surface(c, x, y, width, BAR);
        c.pointer().zone(c.painter(), x, y, width, BAR, () -> panels.start(true, () -> {}, x, y, width, BAR));
        float left = x + 6;
        for (final String id : TOOLS) {
            if (id.equals("list") || id.equals("close")) {
                c.painter().rule(left + 4, y + 14, BAR - 28, c.theme().line());
                left += 13;
            }
            final String icon = switch (id) {
                case "clear" -> "trash";
                case "lasso" -> "pin";
                default -> id;
            };
            final boolean active = id.equals(view.tool) || id.equals(view.page) || id.equals("list") && view.listed;
            if (Control.square(c, icon, left, y + 6, active, () -> panels.start(true, () -> view.action(id), x, y, width, BAR))) {
                c.pointer().tip(hint(id));
            }
            left += step;
        }
        brand(c, x, y);

    }

    private @NotNull String hint(final @NotNull String id) {

        final String text = tr(id.equals("lasso") ? "pin" : id);
        if (id.equals("clear") && view.shortcutsEnabled() && !view.clearBinding.isUnbound()) {
            return text + " · " + view.clearBinding.getTranslatedKeyMessage().getString();
        }
        return text;

    }

    private void brand(final @NotNull Canvas c, final float bar, final float y) {

        final float width = 58 + Typeface.SANS.width("Pinpoint", 15);
        if (bar < EDGE * 2 + width) {
            return;
        }
        Control.surface(c, EDGE, y, width, BAR);
        Control.zone(c, EDGE, y, width, BAR, () -> view.action("list"));
        c.painter().icon(Icon.of("pin"), EDGE + 14, y + 14, 20, c.theme().accent().ink());
        c.painter().text(Typeface.SANS, 15, "Pinpoint", EDGE + 42, y + BAR / 2, c.theme().text());

    }

    private void header(
            final @NotNull Canvas c,
            final float x,
            final float y,
            final float height,
            final boolean card
    ) {

        final Painter painter = c.painter();
        final Theme theme = c.theme();
        final String title = switch (view.page) {
            case "edit" -> card ? "Pinpoint" : tr("list");
            case "list", "settings" -> tr(view.page);
            default -> tr(view.export.result().status());
        };
        Control.surface(c, x, y, WIDTH, height);
        if (card) {
            c.pointer().zone(painter, x, y, WIDTH, HEADER, () -> panels.start(false, () -> {}, x, y, WIDTH, height));
        }
        painter.icon(Icon.of("pin"), x + PAD, y + HEADER / 2 - 9, 18, theme.accent().ink());
        final float limit = WIDTH - PAD * 2 - 66;
        final float used = painter.clipped(Typeface.SANS, 16, title, x + PAD + 28, y + HEADER / 2, limit, theme.text());
        if (card || view.page.equals("list")) {
            final String detail = card
                    ? "#" + (view.session.editing() + 1) + "  " + NoteList.label(view.session.draft())
                    : Integer.toString(view.notes.size());
            painter.clipped(Typeface.SANS, 13, detail, x + PAD + 38 + used, y + HEADER / 2 + 1, limit - used - 10, theme.muted());
        }
        if (Control.square(c, "close", x + WIDTH - Control.SQUARE - 8, y + (HEADER - Control.SQUARE) / 2, false, view::back)) {
            c.pointer().tip(tr("back"));
        }

    }

    private void result(final @NotNull Canvas c, final float x, final float y, final float width) {

        final float step = Control.HEIGHT + 8;
        if (Control.button(c, "send", tr("agent"), true, x, y, width, view.export::agent)) {
            c.pointer().tip(tr("agentHint"));
        }
        Control.button(c, "copy", tr("copy"), false, x, y + step, width, view.export::copy);
        Control.button(c, "folder", tr("folder"), false, x, y + step * 2, width, view.export::folder);
        c.painter().clipped(Typeface.SANS, 12, tr("privacy"), x + 4, y + step * 3 + 12, width - 8, c.theme().muted());

    }

}
