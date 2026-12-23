package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.ui.kit.TextArea;
import com.g4vrk.pinpoint.ui.kit.Theme;
import org.jetbrains.annotations.NotNull;

/**
 * Text, tag and actions of the edited note. Shared by the card next to a target and the notes list.
 */
final class NoteForm {

    private static final float INSET = 12;
    private final Workshop view;

    NoteForm(final @NotNull Workshop view) {

        this.view = view;

    }

    float height(final float width) {

        return Math.max(2 * TextArea.LINE, view.input.height(width - INSET * 2)) + 20 + 12 + Control.CHIP + 14 + Control.HEIGHT;

    }

    void draw(final @NotNull Canvas c, final float x, final float y, final float width) {

        final Theme theme = c.theme();
        final float field = height(width) - 12 - Control.CHIP - 14 - Control.HEIGHT;
        c.painter().round(x, y, width, field, 12, theme.field());
        c.painter().outline(x, y, width, field, 12, theme.accent().color());
        view.input.paint(c.painter(), c.pointer(), theme, x + INSET, y + 10, width - INSET * 2, true, Canvas.tr("placeholder"), () -> {});
        float left = x;
        final float chips = y + field + 12;
        for (final String type : NoteTag.OPTIONS) {
            left += 6 + Control.chip(c, Canvas.tr(type), NoteTag.color(type), view.kind.equals(type), left, chips,
                    () -> view.kind = view.kind.equals(type) ? "" : type);
        }
        actions(c, x, chips + Control.CHIP + 14, width);

    }

    private void actions(final @NotNull Canvas c, final float x, final float y, final float width) {

        if (view.session.editing() < view.notes.size()) {
            if (Control.square(c, "trash", x, y - 1, false, view::delete)) {
                c.pointer().tip(Canvas.tr("delete"));
            }
        }
        float right = x + width;
        final boolean fixer = FixerBridge.PROVIDER != null;
        if (fixer) {
            final float fix = Control.buttonWidth(true, Canvas.tr("fix"));
            right -= fix;
            Control.button(c, "sparkles", Canvas.tr("fix"), true, right, y, fix, view::fix);
            right -= 8;
        }
        final float save = Control.buttonWidth(false, Canvas.tr("save"));
        if (Control.button(c, null, Canvas.tr("save"), !fixer, right - save, y, save, view::save)) {
            c.pointer().tip(Canvas.tr("keys"));
        }

    }

}
