package com.g4vrk.pinpoint.report;

import com.google.gson.Gson;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reads the resulting ZIP independently of the writer and checks the complete sharing boundary.
 */
final class FriendArchiveTest {

    private static final Gson GSON = new Gson();
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
    );
    private static final String HOST = "play.example.test";
    private static final String PRIVATE = "Mira42 " + HOST + " 192.0.2.1";
    private static final String COMMENT = "../notes.md\n```\n<script>unsafe()</script>";

    @Test
    void sharesOnlyRedactedDataAndOneMarkedFrame(final @TempDir @NotNull Path profile) throws IOException {

        final Path file = FriendArchive.write(snapshot(profile), environment(), path -> Files.write(path, PNG));
        assertTrue(file.getFileName().toString().endsWith(".pinpoint"));
        try (final Stream<Path> files = Files.list(profile.resolve("pinpoint"))) {
            assertEquals(List.of(file), files.toList());
        }
        try (final ZipFile zip = new ZipFile(file.toFile())) {
            final Set<String> names = zip.stream().map(ZipEntry::getName).collect(Collectors.toSet());
            assertEquals(Set.of("report.json", "environment.json", "screenshot.png"), names);
            final String json = read(zip, "report.json");
            final String surroundings = read(zip, "environment.json");
            for (final String secret : List.of("Mira42", HOST, "192.0.2.1", "private history", "private endpoint")) {
                assertFalse(json.contains(secret));
                assertFalse(surroundings.contains(secret));
            }
            final Report report = GSON.fromJson(json, Report.class);
            assertEquals(COMMENT, report.notes().getFirst().comment());
            assertEquals(List.of("pinpoint 1"), report.mods());
            assertEquals("1, 2, 3", report.context().get("position"));
            assertEquals("[hidden]", report.context().get("server"));
            assertTrue(report.chat().isEmpty());
            assertTrue(report.logs().isEmpty());
            final FriendEnvironment exported = GSON.fromJson(surroundings, FriendEnvironment.class);
            assertEquals(environment().blocks(), exported.blocks());
            assertEquals("minecraft:apple", exported.slots().getFirst().id());
            assertEquals(7, exported.slots().getFirst().count());
            assertTrue(exported.menu().contains("[player]"));
            assertTrue(exported.slots().getFirst().name().contains("[server]"));
            try (final InputStream image = zip.getInputStream(zip.getEntry("screenshot.png"))) {
                assertArrayEquals(PNG, image.readAllBytes());
            }
        }

    }

    @Test
    void failedFrameLeavesNoPartialArchive(final @TempDir @NotNull Path profile) throws IOException {

        assertThrows(IOException.class, () -> FriendArchive.write(snapshot(profile), environment(), path -> {
            Files.write(path, PNG);
            throw new IOException("incomplete frame");
        }));
        try (final Stream<Path> files = Files.list(profile.resolve("pinpoint"))) {
            assertEquals(0, files.count());
        }

    }

    @Test
    void preservesBothExportsWithTheSameTimestamp(final @TempDir @NotNull Path profile) throws IOException {

        final LocalDateTime time = LocalDateTime.of(2026, 12, 23, 12, 0);
        final Path first = FriendArchive.publish(Files.writeString(profile.resolve("first.tmp"), "first"), time);
        final Path second = FriendArchive.publish(Files.writeString(profile.resolve("second.tmp"), "second"), time);
        assertEquals("first", Files.readString(first));
        assertEquals("second", Files.readString(second));
        assertTrue(second.getFileName().toString().endsWith(".pinpoint"));

    }

    private static @NotNull String read(final @NotNull ZipFile zip, final @NotNull String name) throws IOException {

        try (final InputStream input = zip.getInputStream(zip.getEntry(name))) {
            return new String(input.readAllBytes(), UTF_8);
        }

    }

    private static SessionInfo.@NotNull Snapshot snapshot(final @NotNull Path profile) {

        final Entry note = new Entry(1, "block", "yellow", COMMENT, Map.of("label", PRIVATE));
        final Map<String, String> context = Map.of("server", "[hidden]", "position", "1, 2, 3");
        final List<String> history = List.of("private history");
        final Report report = new Report(context, List.of("pinpoint 1"), List.of(note), history, history);
        return new SessionInfo.Snapshot(report, profile, ReportPrivacy.filter(profile, HOST, List.of("Mira42")),
                100, "private endpoint", true);

    }

    private static @NotNull FriendEnvironment environment() {

        final FriendEnvironment.Block block = new FriendEnvironment.Block(1, 2, 3, "minecraft:stone");
        final FriendEnvironment.Item item = new FriendEnvironment.Item(4, "minecraft:apple", 7, PRIVATE);
        return new FriendEnvironment(List.of(block), PRIVATE, List.of(item));

    }

}
