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

/**
 * Pins the screenshot size limit of a local packet at its boundaries, with real PNG files.
 */
final class PacketScreenshotTest {

    @Test
    void keepsScreenshotWhoseLongestEdgeEqualsTheLimit(final @TempDir @NotNull Path profile) throws IOException {

        final Path folder = write(profile, 1280, 720);
        dimensions(folder.resolve("screenshot.png"), 1280, 720);

    }

    @Test
    void scalesScreenshotWhoseLongestEdgeIsOneOverTheLimit(final @TempDir @NotNull Path profile) throws IOException {

        final Path folder = write(profile, 1281, 720);
        dimensions(folder.resolve("screenshot.png"), 1280, 719);

    }

    @Test
    void keepsOnePixelHeightWhenScalingSquashedScreenshot(final @TempDir @NotNull Path profile) throws IOException {

        final Path folder = write(profile, 2561, 1);
        dimensions(folder.resolve("screenshot.png"), 1280, 1);

    }

    private static @NotNull Path write(final @NotNull Path profile, final int width, final int height) throws IOException {

        final Report report = new Report(Map.of(), List.of(), List.of(), List.of(), List.of());
        final SessionInfo.Snapshot data = new SessionInfo.Snapshot(report, profile, ReportPrivacy.filter(profile, "", List.of()), 0, "", false);
        try (final NativeImage marked = new NativeImage(width, height, true)) {
            return Packet.write(data, null, marked).folder();
        }

    }

    private static void dimensions(final @NotNull Path file, final int width, final int height) throws IOException {

        try (final NativeImage image = NativeImage.read(Files.newInputStream(file))) {
            assertEquals(width, image.getWidth());
            assertEquals(height, image.getHeight());
        }

    }

}
