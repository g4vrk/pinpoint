package com.g4vrk.pinpoint.report;

import com.google.gson.Gson;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks report privacy and export formats without starting Minecraft.
 */
final class ReportsTest {

    private static final Gson GSON = new Gson();
    private static final String SERVER = "play.example.test";
    private static final List<String> NAMES = List.of("Mira42", "Fox_87");

    @Test
    void redactsEmbeddedNamesAndAddressesAcrossTheEntireReport() {

        final String details = "player=Mira42, peer=<Fox_87>, host=play.example.test, remote=/192.0.2.17:29876, owner=Mira42";
        final Report source = reportWithDetails(details);
        final Report redacted = ReportFormat.redact(source, SERVER, NAMES);

        assertPrivate(GSON.toJson(redacted));
        assertPrivate(ReportFormat.json(redacted));
        assertPrivate(ReportFormat.markdown(redacted));
        assertPrivate(ReportFormat.index(redacted));
        assertEquals(reportWithDetails(details), source);

        final Entry note = redacted.notes().getFirst();
        assertEquals(7, note.number());
        assertTrue(redacted.context().get("session").contains("world"));
        assertTrue(redacted.mods().getFirst().contains("mod"));
        assertTrue(note.type().contains("block"));
        assertTrue(note.color().contains("blue"));
        assertTrue(note.comment().contains("comment"));
        assertTrue(note.target().get("description").contains("target"));
        assertTrue(redacted.chat().getFirst().contains("chat"));
        assertTrue(redacted.logs().getFirst().contains("log"));

    }

    @Test
    void redactsIpv4WithAndWithoutPortWhenNoServerOrPlayersAreKnown() {

        final String line = "Connected to /198.51.100.23:31415 from 203.0.113.8";
        final Report source = new Report(Map.of(), List.of(), List.of(), List.of(), List.of(line));
        final Report redacted = ReportFormat.redact(source, "", List.of());
        final String log = redacted.logs().getFirst();

        assertTrue(log.contains("Connected"));
        assertFalse(log.contains("198.51.100.23"));
        assertFalse(log.contains("31415"));
        assertFalse(log.contains("203.0.113.8"));

    }

    @Test
    void jsonRoundTripsUnicodeEscapesAndNestedEntries() {

        final String comment = "Лёд 🧊 \"北\"\nC:\\mods\\pinpoint\t<&>";
        final Entry first = new Entry(1, "block", "#abcdef", comment, Map.of("name", "氷", "pos", "12 64 -8"));
        final Entry second = new Entry(2, "entity", "#102030", "", Map.of());
        final Report source = new Report(Map.of("world", "Север"), List.of("Fabric API"), List.of(first, second), List.of("Привет!", "你好"), List.of("a\r\nb"));

        final String json = ReportFormat.json(source);
        assertFalse(json.contains("\n"));
        assertEquals(source, GSON.fromJson(json, Report.class));

    }

    @Test
    void indexKeepsOneLinePerNoteAndOmitsVerboseData() {

        final Entry first = new Entry(1, "bug", "#abcdef", "Лёд\r\nтает", Map.of("kind", "block", "block", "minecraft:ice", "position", "1, 2, 3", "nbt", "private"));
        final Entry second = new Entry(2, "idea", "#abcdef", "", Map.of("kind", "entity", "type", "minecraft:player", "id", "12", "npcId", "seller"));
        final Report report = new Report(Map.of(), List.of("mod"), List.of(first, second), List.of("chat"), List.of("log"));

        assertEquals("- #1 block minecraft:ice @ 1, 2, 3 — Лёд тает\n- #2 entity minecraft:player id=12 npcId=seller\n", ReportFormat.index(report));

    }

    @Test
    void markdownKeepsUnicodeAndLineBreaksInNotesChatAndLogs() {

        final Entry note = new Entry(1, "block", "#abcdef", "Первая 🧊\nВторая", Map.of());
        final Report source = new Report(Map.of(), List.of(), List.of(note), List.of("北\n南"), List.of("Начало\nКонец"));
        final String markdown = ReportFormat.markdown(source);

        assertLineBreak(markdown, "Первая 🧊", "Вторая");
        assertLineBreak(markdown, "北", "南");
        assertLineBreak(markdown, "Начало", "Конец");

    }

    private static @NotNull Report reportWithDetails(final @NotNull String details) {

        final Map<String, String> context = Map.of("session", "world " + details);
        final Map<String, String> target = Map.of("description", "target " + details);
        final Entry note = new Entry(7, "block " + details, "blue " + details, "comment " + details, target);

        return new Report(context, List.of("mod " + details), List.of(note), List.of("chat " + details), List.of("log " + details));

    }

    private static void assertPrivate(final @NotNull String text) {

        for (final String name : NAMES) {
            assertFalse(text.contains(name), "Player name leaked");
        }

        assertFalse(text.contains(SERVER), "Server name leaked");
        assertFalse(text.contains("192.0.2.17"), "IPv4 address leaked");
        assertFalse(text.contains("29876"), "Port leaked");

    }

    private static void assertLineBreak(
            final @NotNull String markdown,
            final @NotNull String first,
            final @NotNull String second
    ) {

        final int start = markdown.indexOf(first);
        final int end = markdown.indexOf(second);

        assertTrue(start >= 0 && end > start, "Missing or reordered lines: " + first + ", " + second);

        final String separator = markdown.substring(start + first.length(), end);
        assertTrue(separator.contains("\n") || separator.contains("<br"), "Missing line break after " + first);

    }

}
