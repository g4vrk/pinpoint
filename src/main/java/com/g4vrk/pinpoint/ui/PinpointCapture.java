package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.report.SessionInfo;
import com.g4vrk.pinpoint.target.GuiCapture;
import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Client-thread scope for one protected frame and a detached, redacted report.
 * Hide your screen for several frames, then request the screenshot. Close this scope
 * after readback, on cancellation and on screen removal. Does not clear notes.
 */
@ApiStatus.AvailableSince("1.0.0")
public final class PinpointCapture implements AutoCloseable {

    private static @Nullable Function<Minecraft, Workshop> openEditor;
    private final String json;
    private final List<WeakReference<Note>> notes = Workshop.references();
    private boolean closed;

    private PinpointCapture(final SessionInfo.@NotNull Snapshot snapshot) {

        json = new Gson().toJson(snapshot.redacted());
        GuiCapture.protect(snapshot.mask());

    }

    /**
     * Binds the client entry point's editor factory once during initialization.
     */
    @ApiStatus.Internal
    public static void bindEditor(final @NotNull Function<Minecraft, @Nullable Workshop> factory) {

        if (openEditor != null) {
            throw new IllegalStateException("Editor already initialized");
        }
        openEditor = factory;

    }

    /**
     * Starts masking supported HUD text. Throws if another capture is active or outside a world.
     */
    public static @NotNull PinpointCapture begin() {

        final Minecraft client = Minecraft.getInstance();
        if (!client.isSameThread() || client.level == null || GuiCapture.capturing()) {
            throw new IllegalStateException("Capture unavailable");
        }
        return new PinpointCapture(SessionInfo.capture(client, null, Workshop.entries()));

    }

    /**
     * JSON with context (including crosshair.*), notes and empty mods, chat and logs.
     */
    public @NotNull String json() {

        return json;

    }

    /**
     * Reads the current render target. The callback owns the image and must close it.
     * Masking is best effort and does not cover arbitrary textures or other mods.
     */
    public void screenshot(final @NotNull Consumer<NativeImage> callback) {

        if (closed) {
            throw new IllegalStateException("Closed capture");
        }
        Screenshot.takeScreenshot(Minecraft.getInstance().gameRenderer.mainRenderTarget(), callback);

    }

    /**
     * Replaces the caller's screen with the world editor for a saved note, after close().
     * Call on the client thread in response to an explicit user action.
     * A marker is drawn only if the target is visible in the current view.
     *
     * @param number one-based note number from this capture's JSON
     * @return false for invalid or stale references, an active capture or editor,
     *         a different dimension, or an unavailable client
     */
    public boolean openNote(final int number) {

        final Minecraft client = Minecraft.getInstance();
        if (!client.isSameThread() || !closed || number < 1 || number > notes.size() || client.level == null || GuiCapture.capturing()) {
            return false;
        }
        final @Nullable Note note = notes.get(number - 1).get();
        if (note == null || openEditor == null || Workshop.indexOf(note) < 0) {
            return false;
        }
        if (note.target().world() != null && !note.target().dimension().equals(client.level.dimension().identifier().toString())) {
            return false;
        }
        final @Nullable Workshop editor = openEditor.apply(client);
        final int index = Workshop.indexOf(note);
        if (editor == null || index < 0) {
            return false;
        }
        editor.edit(note, index);
        return true;

    }

    @Override
    public void close() {

        if (!closed) {
            closed = true;
            GuiCapture.protect(null);
        }

    }

}
