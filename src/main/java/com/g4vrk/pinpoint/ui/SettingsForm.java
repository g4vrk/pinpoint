package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.config.ExportSettings;
import com.g4vrk.pinpoint.ui.kit.TextArea;
import com.g4vrk.pinpoint.ui.kit.Theme;
import com.g4vrk.pinpoint.ui.kit.Typeface;
import org.jetbrains.annotations.NotNull;

/**
 * Export options, the webhook and the panel theme.
 */
final class SettingsForm {

    static final float HEIGHT = 368;
    private static final float ROW = 38;
    private final Workshop view;

    SettingsForm(final @NotNull Workshop view) {

        this.view = view;

    }

    void draw(final @NotNull Canvas c, final float x, final float y, final float width) {

        final ExportSettings config = view.config;
        final Theme theme = c.theme();
        Control.toggle(c, Canvas.tr("light"), config.light, x, y, width, () -> config.light = !config.light);
        Control.number(c, Canvas.tr("size"), config.size, x, y + ROW, width, () -> config.size = config.size < 100 ? 100 : config.size < 115 ? 115 : config.size < 130 ? 130 : 85);
        Control.toggle(c, Canvas.tr("clean"), config.saveClean, x, y + ROW * 2, width, () -> config.saveClean = !config.saveClean);
        Control.number(c, Canvas.tr("chat"), config.chatLines, x, y + ROW * 3, width, () -> config.chatLines = next(config.chatLines));
        Control.number(c, Canvas.tr("logs"), config.logLines, x, y + ROW * 4, width, () -> config.logLines = next(config.logLines));
        Control.toggle(c, "Webhook", config.upload, x, y + ROW * 5, width, view::toggleUpload);
        c.painter().text(Typeface.SANS, 12, Canvas.tr("endpoint"), x + 8, y + 240, theme.muted());
        c.painter().round(x, y + 252, width, 38, 12, theme.field());
        c.painter().outline(x, y + 252, width, 38, 12, view.addressing ? theme.accent().color() : theme.line());
        view.url.paint(c.painter(), c.pointer(), theme, x + 12, y + 271 - TextArea.LINE / 2, width - 24, view.addressing, "https://…", () -> view.addressing = true);
        c.painter().clipped(Typeface.SANS, 12, Canvas.tr("privacy"), x + 8, y + 308, width - 16, theme.muted());
        Control.button(c, null, Canvas.tr("save"), true, x, y + HEIGHT - Control.HEIGHT - 6, width, view::back);

    }

    private static int next(final int value) {

        return value < 10 ? 10 : value < 25 ? 25 : value < 50 ? 50 : value < 100 ? 100 : 0;

    }

}
