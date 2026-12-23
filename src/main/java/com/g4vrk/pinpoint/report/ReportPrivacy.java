package com.g4vrk.pinpoint.report;

import org.jetbrains.annotations.NotNull;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Builds one immutable filter for the rendered frames and every text representation of a packet.
 */
final class ReportPrivacy {

    private static final Pattern REGISTRY_KEY = Pattern.compile("(?:crosshair\\.)?(?:block|item|type|dimension|biome|blockEntity)");
    private static final Pattern IDENTIFIER = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern ADDRESS = Pattern.compile("(?i)(?<![\\w.])(?:(?:\\d{1,3}\\.){3}\\d{1,3}|\\[[\\da-f:.%]+]|(?:[\\da-f]{1,4}:){7}[\\da-f]{1,4}|(?:[\\da-f]{1,4}:){0,6}[\\da-f]{0,4}::(?:[\\da-f]{1,4}:){0,6}[\\da-f]{0,4})(?::\\d{1,5})?(?!\\w)");
    private static final Pattern PRIVATE_URL = Pattern.compile("(?i)https?://\\S+");
    private static final Pattern USER_PATH = Pattern.compile("(?i)(?:[a-z]:[\\\\/]+Users|/home|/Users)[\\\\/]+(?:[^\\\\/\\s\"<>]+(?: +[^\\\\/\\s\"<>]+)*(?=[\\\\/\"])|[^\\\\/\\s\"<>]+)");

    private ReportPrivacy() {

    }

    static @NotNull UnaryOperator<String> filter(
            final @NotNull Path root,
            final @NotNull String server,
            final @NotNull List<String> names
    ) {

        final String paths = Stream.of(root.toAbsolutePath().normalize().toString(), System.getProperty("user.home", "")).filter(path -> path.length() > 1).flatMap(path -> Stream.of(path, path.replace('\\', '/'), path.replace("\\", "\\\\"))).distinct().map(Pattern::quote).collect(Collectors.joining("|"));
        final Pattern profile = Pattern.compile(paths.isEmpty() ? "(?!)" : paths, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        final String users = names.stream().filter(name -> !name.isBlank()).distinct().map(Pattern::quote).collect(Collectors.joining("|"));
        final Pattern nick = Pattern.compile(users.isEmpty() ? "(?!)" : "(?i)(?<![a-z0-9_])(?:" + users + ")(?![a-z0-9_])");
        final String host = server.startsWith("[") ? server.replaceFirst("].*$", "]") : server.replaceFirst("^([^:]+):\\d+$", "$1");
        final Pattern domain = Pattern.compile(host.isBlank() ? "(?!)" : "(?i)" + Pattern.quote(host) + "(?::\\d+)?");
        return value -> {
            final String urls = PRIVATE_URL.matcher(value).replaceAll("[url]");
            final String local = USER_PATH.matcher(profile.matcher(urls).replaceAll("[profile]")).replaceAll("[home]");
            final String addresses = ADDRESS.matcher(domain.matcher(local).replaceAll("[server]")).replaceAll("[ip]");
            return nick.matcher(addresses).replaceAll("[player]");
        };

    }

    static @NotNull Report redact(final @NotNull Report report, final @NotNull UnaryOperator<String> mask) {

        final List<Entry> entries = report.notes().stream().map(note -> new Entry(note.number(), mask.apply(note.type()), mask.apply(note.color()), mask.apply(note.comment()), masked(note.target(), mask))).toList();

        return new Report(masked(report.context(), mask), report.mods().stream().map(mask).toList(), entries, report.chat().stream().map(mask).toList(), report.logs().stream().map(mask).toList());

    }

    private static @NotNull Map<String, String> masked(
            final @NotNull Map<String, String> source,
            final @NotNull UnaryOperator<String> mask
    ) {

        final Map<String, String> result = new LinkedHashMap<>();
        source.forEach((key, value) -> {
            final boolean identifier = REGISTRY_KEY.matcher(key).matches() && IDENTIFIER.matcher(value).matches();
            result.put(key, identifier ? value : mask.apply(value));
        });
        return result;

    }

}
