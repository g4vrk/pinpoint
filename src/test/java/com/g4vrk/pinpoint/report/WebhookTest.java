package com.g4vrk.pinpoint.report;

import com.mojang.blaze3d.platform.NativeImage;
import com.sun.net.httpserver.HttpServer;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Confirms that the opt-in delivery sends exactly the public packet files to a loopback receiver.
 */
final class WebhookTest {

    @Test
    void deliversOnlySanitizedFiles(final @TempDir @NotNull Path profile) throws IOException, URISyntaxException {

        final InetAddress loopback = InetAddress.getLoopbackAddress();
        final HttpServer server = HttpServer.create(new InetSocketAddress(loopback, 0), 0);
        final AtomicReference<byte[]> received = new AtomicReference<>();
        server.createContext("/packet", exchange -> {
            try (exchange) {
                if ("POST".equals(exchange.getRequestMethod()) && "application/zip".equals(exchange.getRequestHeaders().getFirst("Content-Type"))) {
                    received.set(exchange.getRequestBody().readAllBytes());
                }
                exchange.sendResponseHeaders(204, -1);
            }
        });
        server.start();
        try (final NativeImage image = new NativeImage(16, 16, true)) {
            final String endpoint = new URI("http", null, loopback.getHostAddress(), server.getAddress().getPort(), "/packet", null, null).toString();
            final Entry note = new Entry(1, "bug", "#ff5c20", profile + " player_under_test", Map.of());
            final Report report = new Report(Map.of(), List.of(), List.of(note), List.of(), List.of());
            final SessionInfo.Snapshot data = new SessionInfo.Snapshot(report, profile, ReportPrivacy.filter(profile, "", List.of("player_under_test")), 0, endpoint, false);
            final Packet packet = Packet.write(data, null, image);

            assertEquals("uploaded", packet.status());
            assertTrue(packet.markdown().contains("[profile] [player]"));
            assertFalse(packet.markdown().contains("player_under_test"));
            verifyArchive(packet.folder(), received.get());
        } finally {
            server.stop(0);
        }

    }

    private static void verifyArchive(final @NotNull Path folder, final byte @NotNull [] bytes) throws IOException {

        final Set<String> expected = new HashSet<>(List.of("index.md", "report.json", "report.md", "screenshot.png"));
        try (final ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                assertTrue(expected.remove(entry.getName()));
                assertArrayEquals(Files.readAllBytes(folder.resolve(entry.getName())), zip.readAllBytes());
            }
        }
        assertTrue(expected.isEmpty());

    }

}
