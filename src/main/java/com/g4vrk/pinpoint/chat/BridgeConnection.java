package com.g4vrk.pinpoint.chat;

import com.g4vrk.pinpoint.report.Report;
import com.g4vrk.pinpoint.report.SessionInfo;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Single-reader channel. A serial writer takes ownership of captured frames, including on failure.
 */
public final class BridgeConnection implements AutoCloseable {

    private static final Gson JSON = new Gson();
    private final Socket socket = new Socket(Proxy.NO_PROXY);
    private final ExecutorService outgoing = Executors.newSingleThreadExecutor(Thread.ofVirtual().factory());

    /**
     * Only typed events reach the client thread.
     */
    public record Event(
            @NotNull String type,
            @Nullable String text,
            @Nullable String item,
            int id,
            boolean approval,
            @Nullable List<String> options,
            @Nullable Region region
    ) {

    }

    public void listen(
            final @NotNull Path root,
            final @NotNull Consumer<Event> receive,
            final @NotNull Runnable disconnected
    ) {

        Thread.startVirtualThread(() -> {
            try (socket) {
                final Path file = root.resolve("pinpoint/bridge.token");
                if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) > 256) {
                    return;
                }
                final JsonObject endpoint = JSON.fromJson(Files.readString(file), JsonObject.class);
                final InetAddress local = InetAddress.getByAddress(new byte[]{127, 0, 0, 1});
                socket.connect(new InetSocketAddress(local, endpoint.get("port").getAsInt()), 3000);
                socket.setSoTimeout(6000);
                final InputStream input = new BufferedInputStream(socket.getInputStream());
                authenticate(input, endpoint.get("token").getAsString());
                socket.setSoTimeout(60000);
                while (!socket.isClosed()) {
                    final Event event = decode(read(input));
                    if ("ready".equals(event.type())) {
                        socket.setSoTimeout(0);
                    }
                    receive.accept(event);
                }
            } catch (final IOException | GeneralSecurityException | RuntimeException ignored) {
                /* Never include local paths, credentials or frame contents in the game log. */
            } finally {
                disconnected.run();
            }
        });

    }

    static @NotNull Event decode(final @NotNull String line) {

        final Event event = JSON.fromJson(line, Event.class);
        if ("region".equals(event.type())) {
            return new Event("region", null, null, 0, false, null, JSON.fromJson(line, Region.class));
        }
        if (event.type() == null || event.text() == null && !"resolved".equals(event.type())) {
            throw new IllegalArgumentException();
        }
        if ("question".equals(event.type()) && (event.options() == null || event.options().size() > 32 || event.options().contains(null))) {
            throw new IllegalArgumentException();
        }
        return event;

    }

    private void authenticate(
            final @NotNull InputStream input,
            final @NotNull String token
    ) throws IOException, GeneralSecurityException {

        final String challenge = JSON.fromJson(read(input), JsonObject.class).get("challenge").getAsString();
        if (!challenge.matches("[a-f0-9]{64}")) {
            throw new IOException();
        }
        final String nonce = HexFormat.of().formatHex(new SecureRandom().generateSeed(32));
        final Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(token.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        final String proof = HexFormat.of().formatHex(mac.doFinal((challenge + nonce).getBytes(StandardCharsets.UTF_8)));
        write(Map.of("nonce", nonce, "proof", proof));
        final String response = JSON.fromJson(read(input), JsonObject.class).get("proof").getAsString();
        if (!MessageDigest.isEqual(mac.doFinal((nonce + challenge).getBytes(StandardCharsets.UTF_8)), HexFormat.of().parseHex(response))) {
            throw new IOException();
        }

    }

    private static @NotNull String read(final @NotNull InputStream input) throws IOException {

        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        while (bytes.size() < 256 * 1024) {
            final int value = input.read();
            if (value == -1) {
                throw new IOException();
            }
            if (value == '\n') {
                return bytes.toString(StandardCharsets.UTF_8);
            }
            bytes.write(value);
        }
        throw new IOException();

    }

    private void write(final @NotNull Object message) throws IOException {

        final byte[] bytes = (JSON.toJson(message) + "\n").getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 4 * 1024 * 1024) {
            throw new IOException();
        }
        socket.getOutputStream().write(bytes);

    }

    public void answer(final int id, final @NotNull String text) {

        outgoing.execute(() -> {
            try {
                write(Map.of("type", "answer", "id", id, "text", text));
            } catch (final IOException ignored) {
                disconnect();
            }
        });

    }

    public void send(
            final @NotNull String text,
            final SessionInfo.@NotNull Snapshot snapshot,
            final @Nullable Region selection,
            final @NotNull NativeImage image
    ) {

        outgoing.execute(() -> {
            try (image) {
                final Report report = snapshot.forChat();
                final JsonObject message = new JsonObject();
                message.addProperty("type", "send");
                message.addProperty("text", text);
                message.add("context", JSON.toJsonTree(report.context()));
                message.add("notes", JSON.toJsonTree(report.notes()));
                message.add("selection", JSON.toJsonTree(selection));
                message.addProperty("image", encode(image));
                write(message);
            } catch (final IOException | RuntimeException ignored) {
                disconnect();
            }
        });

    }

    private static @NotNull String encode(final @NotNull NativeImage image) throws IOException {

        final double scale = Math.min(1, 960.0 / Math.max(image.getWidth(), image.getHeight()));
        final int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        final int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
        final BufferedImage rgb = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        try (final NativeImage scaled = new NativeImage(image.format(), width, height, false)) {
            image.resizeSubRectTo(0, 0, image.getWidth(), image.getHeight(), scaled);
            rgb.setRGB(0, 0, width, height, scaled.getPixels(), 0, width);
        }
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final ImageWriter writer = ImageIO.getImageWritersByFormatName("png").next();
        try (final MemoryCacheImageOutputStream output = new MemoryCacheImageOutputStream(bytes)) {
            writer.setOutput(output);
            writer.write(rgb);
        } finally {
            writer.dispose();
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());

    }

    @Override
    public void close() {

        outgoing.shutdown();
        Thread.startVirtualThread(this::disconnect);

    }

    private void disconnect() {

        try {
            socket.close();
        } catch (final IOException ignored) {
            /* Already disconnected. */
        }

    }

}
