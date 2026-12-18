package com.g4vrk.pinpoint.report;

import com.mojang.blaze3d.platform.NativeImage;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises the local export with real PNGs and no game or network connection.
 */
final class PacketTest {

    @Test
    void publishesOnlyRequestedImagesAndReplacesLatest(final @TempDir @NotNull Path profile) throws IOException {

        final Report report = new Report(Map.of(), List.of(), List.of(), List.of(), List.of());
        final SessionInfo.Snapshot marked = new SessionInfo.Snapshot(report, profile, ReportPrivacy.filter(profile, "", List.of()), 0, "", false);
        final SessionInfo.Snapshot both = new SessionInfo.Snapshot(report, profile, ReportPrivacy.filter(profile, "", List.of()), 0, "", true);
        final Path latest = profile.resolve("pinpoint/latest.txt");

        try (final NativeImage large = new NativeImage(800, 1600, true); final NativeImage small = new NativeImage(64, 32, true)) {
            final Path first = Packet.write(marked, null, large).folder();
            assertEquals(first.toString(), Files.readString(latest));
            assertTrue(first.isAbsolute());
            assertFalse(Files.exists(first.resolve("clean.png")));
            assertEquals("", Files.readString(first.resolve("index.md")));
            assertEquals(ReportFormat.json(report), Files.readString(first.resolve("report.json")));
            dimensions(first.resolve("screenshot.png"), 640, 1280);

            final Path second = Packet.write(both, large, small).folder();
            assertEquals(second.toString(), Files.readString(latest));
            dimensions(second.resolve("screenshot.png"), 64, 32);
            dimensions(second.resolve("clean.png"), 800, 1600);
        }

    }

    private static void dimensions(final @NotNull Path file, final int width, final int height) throws IOException {

        try (final NativeImage image = NativeImage.read(Files.newInputStream(file))) {
            assertEquals(width, image.getWidth());
            assertEquals(height, image.getHeight());
        }

    }

}
