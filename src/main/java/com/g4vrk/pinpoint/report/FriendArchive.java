package com.g4vrk.pinpoint.report;

import com.google.gson.Gson;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Writes a local ZIP with fixed entry names. No text from the game is interpreted as a path or markup.
 */
final class FriendArchive {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS");
    private static final Gson GSON = new Gson();

    private FriendArchive() {

    }

    /**
     * Publishes only a closed archive. The normal packet's optional history and network settings never apply.
     */
    static @NotNull Path write(
            final SessionInfo.@NotNull Snapshot data,
            final @NotNull FriendEnvironment environment,
            final @NotNull ScreenshotWriter image
    ) throws IOException {

        final Report source = data.report();
        final Report shared = new Report(source.context(), source.mods(), source.notes(), List.of(), List.of());
        final Report report = ReportPrivacy.redact(shared, data.mask());
        final Path root = Files.createDirectories(data.root().resolve("pinpoint").toAbsolutePath().normalize());
        final Path pending = root.resolve("." + UUID.randomUUID() + ".tmp");
        try {
            try (final FileSystem zip = FileSystems.newFileSystem(pending, Map.of("create", "true"))) {
                Files.writeString(zip.getPath("/report.json"), ReportFormat.json(report));
                Files.writeString(zip.getPath("/environment.json"), GSON.toJson(environment.redact(data.mask())));
                image.write(zip.getPath("/screenshot.png"));
            }
            return publish(pending, LocalDateTime.now());
        } finally {
            Files.deleteIfExists(pending);
        }

    }

    /**
     * Never replaces a finished export, even when two captures have the same timestamp.
     */
    static @NotNull Path publish(final @NotNull Path pending, final @NotNull LocalDateTime time) throws IOException {

        final String stamp = STAMP.format(time);
        final Path destination = pending.resolveSibling(stamp + ".pinpoint");
        try {
            return Files.move(pending, destination);
        } catch (final FileAlreadyExistsException ignored) {
            return Files.move(pending, pending.resolveSibling(stamp + "-" + UUID.randomUUID() + ".pinpoint"));
        }

    }

    @FunctionalInterface
    interface ScreenshotWriter {

        void write(final @NotNull Path target) throws IOException;

    }

}
