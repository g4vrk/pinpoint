package com.g4vrk.pinpoint.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Local-only defaults. Reading a URL alone never enables uploads.
 */
public final class ExportSettings {

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pinpoint.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public boolean light;
    public int size = 100;
    public boolean saveClean;
    public int chatLines;
    public int logLines;
    public boolean upload;
    public String webhook = "";
    public double toolbarX = -1;
    public double toolbarY = -1;
    public double cardX = -1;
    public double cardY = -1;

    public static @NotNull ExportSettings load() {

        try {
            if (Files.isRegularFile(FILE)) {
                final ExportSettings value = GSON.fromJson(Files.readString(FILE), ExportSettings.class);
                if (value != null && value.webhook != null) {
                    value.size = Math.clamp(value.size, 75, 150);
                    value.chatLines = Math.clamp(value.chatLines, 0, 100);
                    value.logLines = Math.clamp(value.logLines, 0, 100);
                    value.upload &= value.validEndpoint();
                    return value;
                }
            }
        } catch (final IOException | RuntimeException ignored) {
            return new ExportSettings();
        }
        return new ExportSettings();

    }

    public boolean validEndpoint() {

        try {
            final URI uri = URI.create(webhook);
            return uri.getHost() != null && uri.getUserInfo() == null && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()));
        } catch (final IllegalArgumentException ignored) {
            return false;
        }

    }

    public boolean save() {

        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this));
            return true;
        } catch (final IOException ignored) {
            return false;
        }

    }

}
