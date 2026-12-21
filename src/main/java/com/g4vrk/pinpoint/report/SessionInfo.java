package com.g4vrk.pinpoint.report;

import com.g4vrk.pinpoint.config.ExportSettings;
import com.g4vrk.pinpoint.target.TargetPicker;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Reads client data on the game thread and caps optional history at 100 lines.
 */
public final class SessionInfo {

    private static final ArrayDeque<String> CHAT = new ArrayDeque<>();
    private static final Set<String> NAMES = new LinkedHashSet<>();

    private SessionInfo() {

    }

    public static void init() {

        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, parameters, time) -> {
            remember(message.getString());
            if (sender != null) {
                NAMES.add(sender.name());
            }
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) {
                remember(message.getString());
            }
        });

    }

    private static void remember(final @NotNull String message) {

        if (CHAT.size() == 100) {
            CHAT.removeFirst();
        }
        CHAT.addLast(message);

    }

    public static void clear() {

        CHAT.clear();
        NAMES.clear();

    }

    public static @NotNull SessionInfo.Snapshot capture(
            final @NotNull Minecraft client,
            final @Nullable ExportSettings config,
            final @NotNull List<Entry> entries
    ) {

        final ServerData remote = client.getCurrentServer();
        final String address = remote == null ? "" : remote.ip;
        final Map<String, String> context = new LinkedHashMap<>();
        context.put("Minecraft", "26.3");
        context.put("created", Instant.now().toString());
        context.put("server", remote == null ? "local" : "[hidden]");
        context.put("viewport", client.getWindow().getGuiScaledWidth() + " x " + client.getWindow().getGuiScaledHeight());
        if (client.level != null && client.player != null) {
            context.put("dimension", client.level.dimension().identifier().toString());
            context.put("position", client.player.position().toString());
            context.put("look", client.player.getLookAngle().toString());
            TargetPicker.crosshair(client).forEach((key, value) -> context.put("crosshair." + key, value));
        }
        if (client.getConnection() != null) {
            client.getConnection().getOnlinePlayers().forEach(info -> NAMES.add(info.getProfile().name()));
        }
        final List<String> names = new ArrayList<>(NAMES);
        names.add(client.getUser().getName());
        for (final Entry entry : entries) {
            if ("minecraft:player".equals(entry.target().get("type"))) {
                names.add(entry.target().getOrDefault("name", ""));
            }
        }
        final Path root = client.gameDirectory.toPath();
        final UnaryOperator<String> mask = ReportPrivacy.filter(root, address, names);
        if (config == null) {
            return new Snapshot(new Report(context, List.of(), entries, List.of(), List.of()), root, mask, 0, "", false);
        }
        final List<String> mods = FabricLoader.getInstance().getAllMods().stream().map(mod -> mod.getMetadata().getId() + " " + mod.getMetadata().getVersion().getFriendlyString()).sorted().toList();
        final List<String> chat = CHAT.stream().skip(Math.max(0, CHAT.size() - config.chatLines)).toList();
        return new Snapshot(new Report(context, mods, entries, chat, List.of()), root, mask, config.logLines, config.upload && config.validEndpoint() ? config.webhook : "", config.saveClean);

    }

    /**
     * Captures options once so a later settings change cannot opt an export into upload.
     */
    public record Snapshot(
            @NotNull Report report,
            @NotNull Path root,
            @NotNull UnaryOperator<String> mask,
            int lines,
            @NotNull String endpoint,
            boolean saveClean
    ) {

        /**
         * External capture never inherits log, mod, webhook or chat-history export options.
         */
        public @NotNull Report redacted() {

            return ReportPrivacy.redact(new Report(report.context(), List.of(), report.notes(), List.of(), List.of()), mask);

        }

        @NotNull Report finish() {

            final Report full = new Report(report.context(), report.mods(), report.notes(), report.chat(), tail());
            return ReportPrivacy.redact(full, mask);

        }

        private @NotNull List<String> tail() {

            if (lines == 0) {
                return List.of();
            }
            try (final RandomAccessFile log = new RandomAccessFile(root.resolve("logs/latest.log").toFile(), "r")) {
                final long length = log.length();
                final byte[] buffer = new byte[(int) Math.min(131072, length)];
                log.seek(length - buffer.length);
                log.readFully(buffer);
                final List<String> recent = new String(buffer, StandardCharsets.UTF_8).lines().skip(length > buffer.length ? 1 : 0).toList();
                return recent.subList(Math.max(0, recent.size() - lines), recent.size());
            } catch (final IOException ignored) {
                return List.of();
            }

        }

    }

}
