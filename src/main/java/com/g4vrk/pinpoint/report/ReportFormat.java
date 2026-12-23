package com.g4vrk.pinpoint.report;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Renders a sanitized report as JSON, Markdown and a compact note index.
 */
final class ReportFormat {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private ReportFormat() {

    }

    static @NotNull String json(final @NotNull Report report) {

        return GSON.toJson(report);

    }

    /**
     * Summarizes the sanitized notes without exposing NBT, chat or logs.
     */
    static @NotNull String index(final @NotNull Report report) {

        final StringBuilder index = new StringBuilder();
        for (final Entry note : report.notes()) {
            final Map<String, String> target = note.target();
            final String kind = target.getOrDefault("kind", note.type());
            final String name = Stream.of("block", "type", "item", "label").map(target::get).filter(Objects::nonNull).findFirst().orElse("");
            final StringBuilder line = new StringBuilder("- #").append(note.number()).append(' ').append(kind).append(' ').append(name);
            for (final String key : List.of("id", "item", "hologramId", "npcId")) {
                final String value = target.get(key);
                if (value != null && !value.equals(name)) {
                    line.append(' ').append(key).append('=').append(value);
                }
            }
            if (target.containsKey("position")) {
                line.append(" @ ").append(target.get("position"));
            }
            if (!note.comment().isBlank()) {
                line.append(" — ").append(note.comment());
            }
            index.append(inline(line.toString())).append('\n');
        }
        return index.toString();

    }

    private static @NotNull String inline(final @NotNull String text) {

        return text.replaceAll("\\R+", " ").stripTrailing()
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("](", "]&#40;").replace("][", "]&#91;");

    }

    static @NotNull String markdown(final @NotNull Report report) {

        final StringBuilder text = new StringBuilder("# Pinpoint\n\n");
        details(text, report.context());

        for (final Entry note : report.notes()) {
            text.append("\n## ").append(note.number());
            if (!note.type().isEmpty()) {
                text.append(" · ").append(inline(note.type()));
            }
            text.append(" · ").append(inline(note.color())).append("\n\n");
            block(text, note.comment());
            details(text, note.target());
        }

        section(text, "Mods", report.mods());
        section(text, "Chat", report.chat());
        section(text, "Logs", report.logs());
        return text.toString();

    }

    private static void details(final @NotNull StringBuilder text, final @NotNull Map<String, String> data) {

        data.forEach((key, value) -> block(text, key + " = " + value));

    }

    private static void section(
            final @NotNull StringBuilder text,
            final @NotNull String title,
            final @NotNull List<String> lines
    ) {

        if (!lines.isEmpty()) {
            text.append("\n## ").append(title).append("\n\n");
            block(text, String.join("\n", lines));
        }

    }

    private static void block(final @NotNull StringBuilder text, final @NotNull String value) {

        text.append("    ").append(value.replace("\r", "").replace("\n", "\n    ")).append("\n\n");

    }

}
