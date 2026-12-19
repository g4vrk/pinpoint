package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.report.Entry;
import com.g4vrk.pinpoint.target.Point;
import com.g4vrk.pinpoint.target.Target;
import com.g4vrk.pinpoint.target.TargetPicker;
import com.g4vrk.pinpoint.target.WorldView;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Original viewport and endpoints allow UI geometry to follow GUI scaling.
 * A world anchor is projected every frame instead.
 */
record Note(
        @NotNull Target target,
        @NotNull String tool,
        int x,
        int y,
        int endX,
        int endY,
        int width,
        int height,
        @NotNull String type,
        int color,
        @NotNull String text,
        long created,
        long revision
) {

    static final String[] TYPES = {"bug", "change", "question", "idea"};
    static final int[] COLORS = {Canvas.HOT, 0xffffad36, 0xff7bcaff, 0xff85e4b5, 0xffd59cff};

    @NotNull Note edited(final @NotNull String kind, final int tint, final @NotNull String comment) {

        return new Note(target, tool, x, y, endX, endY, width, height, kind, tint, comment, System.nanoTime(), revision);

    }

    boolean previousView() {

        return target.world() == null && target.kind().equals("point") && !target.details().containsKey("screen") && revision != WorldView.revision();

    }

    @Nullable Point location(final @Nullable Screen screen, final int w, final int h) {

        if (target.world() != null) {
            return screen == null ? TargetPicker.project(target) : null;
        }
        final String owner = target.details().getOrDefault("screen", "");
        if (previousView() || !owner.equals(screen == null ? "" : screen.getClass().getName())) {
            return null;
        }
        if (screen != null && !screen.getTitle().getString().equals(target.details().get("title"))) {
            return null;
        }
        if (target.width() > 1 && target.height() > 1) {
            final int left = target.x() * w / width;
            final int top = target.y() * h / height;
            final int px = left >= 18 ? left - 11 : Math.min(w - 11, (target.x() + target.width()) * w / width + 11);
            return new Point(px, Math.clamp(top + target.height() * h / height / 2, 11, h - 11), -1);
        }
        return new Point(x * w / width, y * h / height, -1);

    }

    @NotNull Entry entry(final int number) {

        final Map<String, String> details = new LinkedHashMap<>(target.details());
        details.put("kind", target.kind());
        details.put("label", target.label());
        details.put("bounds", target.x() + "," + target.y() + "," + target.width() + "," + target.height());
        details.put("tool", tool);
        if (tool.equals("box") || tool.equals("arrow")) {
            details.put("bounds", Math.min(x, endX) + "," + Math.min(y, endY) + "," + (Math.abs(endX - x) + 1) + "," + (Math.abs(endY - y) + 1));
        }
        details.put("start", x + "," + y);
        details.put("end", endX + "," + endY);
        details.put("viewport", width + "x" + height);
        if (previousView()) {
            details.put("visibility", "previous view");
        }
        if (target.world() != null) {
            details.put("anchor", target.world().toString());
            details.put("dimension", target.dimension());
        }
        return new Entry(number, type, "#%06x".formatted(color & 0xffffff), text, details);

    }

}
