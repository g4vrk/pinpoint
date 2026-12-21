package com.g4vrk.pinpoint.report;

import com.mojang.logging.LogUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Keeps the unfinished report in one local folder. Drafts are never uploaded and never reach latest.txt.
 */
public final class Draft {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String NOTES = "session.json";
    private static final List<String> FILES = List.of("report.md", "index.md", "report.json", NOTES);

    private Draft() {

    }

    /**
     * Writes the sanitized report plus the unredacted notes JSON that the editor reads back after a crash.
     */
    public static void save(final @NotNull SessionInfo.Snapshot data, final @NotNull String notes) {

        final Path dir = folder(data.root());
        try {
            Files.createDirectories(dir);
            Packet.writeText(dir, data.finish());
            Packet.replace(dir.resolve(NOTES), notes);
        } catch (final IOException e) {
            LOGGER.warn("Could not save Pinpoint draft", e);
        }

    }

    /**
     * Returns the stored notes JSON, or null when no draft exists or it cannot be read.
     */
    public static @Nullable String notes(final @NotNull Path root) {

        final Path file = folder(root).resolve(NOTES);
        if (!Files.exists(file)) {
            return null;
        }
        try {
            return Files.readString(file);
        } catch (final IOException e) {
            LOGGER.warn("Could not read Pinpoint draft", e);
            return null;
        }

    }

    /**
     * Removes the draft after a final packet exists or when no notes remain.
     */
    public static void clear(final @NotNull Path root) {

        final Path dir = folder(root);
        try {
            for (final String name : FILES) {
                Files.deleteIfExists(dir.resolve(name));
            }
            Files.deleteIfExists(dir);
        } catch (final IOException e) {
            LOGGER.warn("Could not clear Pinpoint draft", e);
        }

    }

    private static Path folder(final @NotNull Path root) {

        return root.resolve("pinpoint").resolve("_draft");

    }

}
