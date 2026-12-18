package com.g4vrk.pinpoint;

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
public final class Preferences {

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pinpoint.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public boolean disclose;
    public boolean saveClean;
    public int chatLines;
    public int logLines;
    public boolean upload;
    public String webhook = "";

    public static @NotNull Preferences load() {

        try {
            if (Files.isRegularFile(FILE)) {
                final Preferences value = GSON.fromJson(Files.readString(FILE), Preferences.class);
                if (value != null && value.webhook != null) {
                    value.chatLines = Math.clamp(value.chatLines, 0, 100);
                    value.logLines = Math.clamp(value.logLines, 0, 100);
                    value.upload &= value.validEndpoint();
                    return value;
                }
            }
        } catch (final IOException | RuntimeException ignored) {
            // A broken file must fail closed without printing a secret URL.
        }
        return new Preferences();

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
