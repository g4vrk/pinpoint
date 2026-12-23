package com.g4vrk.pinpoint.ui.kit;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.jetbrains.annotations.NotNull;

/**
 * Bundled kit files. ROOT is the only thing to change when the kit moves to another mod.
 */
final class Resource {

    private static final String ROOT = "/assets/pinpoint/kit/";

    private Resource() {

    }

    static @NotNull InputStream open(final @NotNull String name) {

        final InputStream stream = Resource.class.getResourceAsStream(ROOT + name);
        if (stream == null) {
            throw new IllegalStateException("Missing kit resource " + name);
        }
        return stream;

    }

    static @NotNull JsonObject json(final @NotNull String name) {

        try (var reader = new InputStreamReader(open(name), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (final IOException exception) {
            throw new UncheckedIOException(exception);
        }

    }

}
