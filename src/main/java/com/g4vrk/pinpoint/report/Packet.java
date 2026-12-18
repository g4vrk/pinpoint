package com.g4vrk.pinpoint.report;

import com.mojang.blaze3d.platform.NativeImage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Publishes completed local packets before attempting the opt-in upload.
 */
public record Packet(@NotNull Path folder, @NotNull String markdown, @NotNull String status) {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS");
    private static final int MAX_EDGE = 1280;

    static @NotNull Packet write(
            final @NotNull SessionInfo.Snapshot data,
            final @Nullable NativeImage clean,
            final @NotNull NativeImage marked
    ) throws IOException {

        final Path root = Files.createDirectories(data.root().resolve("pinpoint").toAbsolutePath().normalize());
        final Path dir = Files.createDirectory(root.resolve(STAMP.format(LocalDateTime.now())));
        final Report report = data.finish();
        final String text = ReportFormat.markdown(report);
        final boolean includeClean = data.saveClean() && clean != null;
        if (includeClean) {
            clean.writeToFile(dir.resolve("clean.png"));
        }
        screenshot(marked, dir.resolve("screenshot.png"));
        Files.writeString(dir.resolve("report.md"), text);
        Files.writeString(dir.resolve("index.md"), ReportFormat.index(report));
        Files.writeString(dir.resolve("report.json"), ReportFormat.json(report));
        publish(dir);

        if (data.endpoint().isEmpty()) {
            return new Packet(dir, text, "saved");
        }
        try {
            return new Packet(dir, text, upload(dir, data.endpoint(), includeClean) ? "uploaded" : "offline");
        } catch (final IOException | RuntimeException ignored) {
            return new Packet(dir, text, "offline");
        } catch (final InterruptedException ignored) {
            Thread.currentThread().interrupt();
            return new Packet(dir, text, "offline");
        }

    }

    private static void screenshot(final @NotNull NativeImage image, final @NotNull Path file) throws IOException {

        final int width = image.getWidth();
        final int height = image.getHeight();
        final int longest = Math.max(width, height);
        if (longest <= MAX_EDGE) {
            image.writeToFile(file);
            return;
        }

        final double scale = (double) MAX_EDGE / longest;
        final int w = Math.max(1, (int) Math.round(width * scale));
        final int h = Math.max(1, (int) Math.round(height * scale));
        try (final NativeImage resized = new NativeImage(image.format(), w, h, false)) {
            image.resizeSubRectTo(0, 0, width, height, resized);
            resized.writeToFile(file);
        }

    }

    private static void publish(final @NotNull Path dir) throws IOException {

        final Path root = dir.getParent();
        final Path latest = root.resolve("latest.txt");
        final Path pending = Files.createTempFile(root, "latest-", ".tmp");
        try {
            Files.writeString(pending, dir.toString());
            try {
                Files.move(pending, latest, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (final AtomicMoveNotSupportedException ignored) {
                Files.move(pending, latest, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(pending);
        }

    }

    private static boolean upload(
            final @NotNull Path folder,
            final @NotNull String endpoint,
            final boolean includeClean
    ) throws IOException, InterruptedException {

        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (final ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (final String name : List.of("report.md", "report.json", "index.md", "screenshot.png", "clean.png")) {
                if (!includeClean && name.equals("clean.png")) {
                    continue;
                }
                zip.putNextEntry(new ZipEntry(name));
                Files.copy(folder.resolve(name), zip);
                zip.closeEntry();
            }
        }
        final HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint)).timeout(Duration.ofSeconds(30)).header("Content-Type", "application/zip").POST(HttpRequest.BodyPublishers.ofByteArray(bytes.toByteArray())).build();
        try (final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build()) {
            return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() / 100 == 2;
        }

    }

}
