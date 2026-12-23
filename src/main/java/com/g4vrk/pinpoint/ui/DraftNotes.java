package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.target.Target;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Stores notes without masking for local recovery only. Live tracking is not restored.
 */
final class DraftNotes {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().create();

    private DraftNotes() {

    }

    static @NotNull String toJson(final @NotNull List<Note> notes) {

        final List<Stored> stored = new ArrayList<>(notes.size());
        for (final Note note : notes) {
            stored.add(store(note));
        }
        return GSON.toJson(stored);

    }

    /**
     * Returns an empty list for missing or incompatible data. Creation time is reset on restore.
     */
    static @NotNull List<Note> fromJson(final @Nullable String json) {

        final List<Note> notes = new ArrayList<>();
        if (json == null) {
            return notes;
        }
        try {
            for (final Stored stored : GSON.fromJson(json, Stored[].class)) {
                notes.add(load(stored));
            }
        } catch (final RuntimeException e) {
            LOGGER.warn("Ignoring incompatible Pinpoint draft notes", e);
            return new ArrayList<>();
        }
        return notes;

    }

    private static @NotNull Stored store(final @NotNull Note note) {

        final Target target = note.target();
        final StoredTarget stored = new StoredTarget(
                target.kind(), target.label(), target.x(), target.y(), target.width(), target.height(),
                target.details(), saveVec(target.world()), target.dimension(), saveBox(target.volume())
        );
        return new Stored(
                stored, note.tool(), note.x(), note.y(), note.endX(), note.endY(), note.width(), note.height(),
                note.type(), note.text(), note.revision()
        );

    }

    private static @NotNull Note load(final @NotNull Stored stored) {

        final StoredTarget saved = stored.target();
        if (stored.width() <= 0 || stored.height() <= 0 || stored.text() == null || stored.text().length() > 4096
                || stored.tool() == null || saved.kind() == null || saved.label() == null || saved.dimension() == null) {
            throw new IllegalArgumentException("Invalid draft fields");
        }
        final Target target = new Target(
                saved.kind(), saved.label(), saved.x(), saved.y(), saved.width(), saved.height(),
                saved.details(), loadVec(saved.world()), saved.dimension(), loadBox(saved.volume())
        );
        return new Note(
                target, stored.tool(), stored.x(), stored.y(), stored.endX(), stored.endY(), stored.width(), stored.height(),
                stored.type(), stored.text(), System.nanoTime(), stored.revision()
        );

    }

    private static @Nullable double[] saveVec(final @Nullable Vec3 world) {

        if (world == null) {
            return null;
        }
        return new double[] {world.x, world.y, world.z};

    }

    private static @Nullable Vec3 loadVec(final @Nullable double[] world) {

        if (world == null) {
            return null;
        }
        return new Vec3(world[0], world[1], world[2]);

    }

    private static @Nullable double[] saveBox(final @Nullable AABB box) {

        if (box == null) {
            return null;
        }
        return new double[] {box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ};

    }

    private static @Nullable AABB loadBox(final @Nullable double[] box) {

        if (box == null) {
            return null;
        }
        return new AABB(box[0], box[1], box[2], box[3], box[4], box[5]);

    }

    private record StoredTarget(
            @NotNull String kind,
            @NotNull String label,
            int x,
            int y,
            int width,
            int height,
            @NotNull Map<String, String> details,
            @Nullable double[] world,
            @NotNull String dimension,
            @Nullable double[] volume
    ) {

    }

    private record Stored(
            @NotNull StoredTarget target,
            @NotNull String tool,
            int x,
            int y,
            int endX,
            int endY,
            int width,
            int height,
            @Nullable String type,
            @NotNull String text,
            long revision
    ) {

    }

}
