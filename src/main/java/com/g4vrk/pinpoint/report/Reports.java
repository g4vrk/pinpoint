package com.g4vrk.pinpoint.report;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Applies privacy rules before producing either representation of the report.
 */
public final class Reports {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final Pattern ADDRESS = Pattern.compile("(?i)(?<![\\w.])(?:(?:\\d{1,3}\\.){3}\\d{1,3}|\\[[\\da-f:.%]+]|(?:[\\da-f]{0,4}:){3,7}[\\da-f]{0,4})(?::\\d{1,5})?(?![\\w.])");
    private static final Pattern PRIVATE_URL = Pattern.compile("(?i)https?://\\S+");

    private Reports() {

    }

    public static @NotNull Report redact(final @NotNull Report report, final @NotNull String server, final @NotNull List<String> names) {

        final String users = names.stream().filter(name -> !name.isBlank()).distinct().map(Pattern::quote).collect(Collectors.joining("|"));
        final Pattern nick = Pattern.compile(users.isEmpty() ? "(?!)" : "(?i)(?<![a-z0-9_])(?:" + users + ")(?![a-z0-9_])");
        final String host = server.startsWith("[") ? server.replaceFirst("].*$", "]") : server.replaceFirst("^([^:]+):\\d+$", "$1");
        final Pattern domain = Pattern.compile(host.isBlank() ? "(?!)" : "(?i)" + Pattern.quote(host) + "(?::\\d+)?");
        final UnaryOperator<String> mask = value -> nick.matcher(domain.matcher(ADDRESS.matcher(PRIVATE_URL.matcher(value).replaceAll("[url]")).replaceAll("[ip]")).replaceAll("[server]")).replaceAll("[player]");

        final List<Entry> entries = report.notes().stream().map(note -> new Entry(note.number(), mask.apply(note.type()), mask.apply(note.color()), mask.apply(note.comment()), masked(note.target(), mask))).toList();

        return new Report(masked(report.context(), mask), report.mods().stream().map(mask).toList(), entries, report.chat().stream().map(mask).toList(), report.logs().stream().map(mask).toList());

    }

    private static @NotNull Map<String, String> masked(final @NotNull Map<String, String> source, final @NotNull UnaryOperator<String> mask) {

        final Map<String, String> result = new LinkedHashMap<>();
        source.forEach((key, value) -> result.put(mask.apply(key), mask.apply(value)));
        return result;

    }

    public static @NotNull String json(final @NotNull Report report) {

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
            index.append(line.toString().replaceAll("\\R+", " ").stripTrailing()).append('\n');
        }
        return index.toString();

    }

    public static @NotNull String markdown(final @NotNull Report report) {

        final StringBuilder text = new StringBuilder("# Pinpoint\n\n");
        details(text, report.context());

        for (final Entry note : report.notes()) {
            text.append("\n## ").append(note.number()).append(" · ").append(note.type()).append(" · ").append(note.color()).append("\n\n");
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

    private static void section(final @NotNull StringBuilder text, final @NotNull String title, final @NotNull List<String> lines) {

        if (!lines.isEmpty()) {
            text.append("\n## ").append(title).append("\n\n");
            block(text, String.join("\n", lines));
        }

    }

    private static void block(final @NotNull StringBuilder text, final @NotNull String value) {

        text.append("    ").append(value.replace("\r", "").replace("\n", "\n    ")).append("\n\n");

    }

}
