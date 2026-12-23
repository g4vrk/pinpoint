package com.g4vrk.pinpoint.ui.kit;

import com.google.gson.JsonElement;
import java.awt.Paint;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A 24x24 vector symbol. Lucide icons are stroked and tinted, logos may carry their own paint.
 */
public final class Icon {

    private static final Map<String, Icon> LUCIDE = load();
    private static int sequence;

    final int id;
    final Path2D shape;
    final boolean stroked;
    final @Nullable Paint paint;

    private Icon(final @NotNull Path2D shape, final boolean stroked, final @Nullable Paint paint) {

        id = sequence++;
        this.shape = shape;
        this.stroked = stroked;
        this.paint = paint;

    }

    /**
     * A bundled Lucide icon by its original name.
     */
    public static @NotNull Icon of(final @NotNull String name) {

        final Icon icon = LUCIDE.get(name);
        if (icon == null) {
            throw new IllegalArgumentException("Unknown icon " + name);
        }
        return icon;

    }

    /**
     * A filled logo from SVG path data. Without a paint it is tinted like any other icon.
     */
    static @NotNull Icon filled(final @NotNull List<String> paths, final @Nullable Paint paint) {

        return new Icon(join(paths), false, paint);

    }

    private static @NotNull Path2D join(final @NotNull List<String> paths) {

        final Path2D shape = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        for (final String path : paths) {
            new PathReader(path).append(shape);
        }
        return shape;

    }

    private static @NotNull Map<String, Icon> load() {

        final Map<String, Icon> icons = new HashMap<>();
        for (final var entry : Resource.json("icons.json").entrySet()) {
            final List<String> paths = new ArrayList<>();
            for (final JsonElement path : entry.getValue().getAsJsonArray()) {
                paths.add(path.getAsString());
            }
            icons.put(entry.getKey(), new Icon(join(paths), true, null));
        }
        return icons;

    }

}
