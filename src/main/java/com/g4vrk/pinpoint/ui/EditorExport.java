package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.report.Capture;
import com.g4vrk.pinpoint.report.Packet;
import com.g4vrk.pinpoint.report.SessionInfo;
import com.g4vrk.pinpoint.target.GuiCapture;
import com.mojang.blaze3d.Blaze3D;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.sdl.SDLClipboard;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Owns the editor's screenshot request. Only a completed standard packet clears
 * the session. A shareable archive is a local copy and never uses the webhook.
 */
final class EditorExport {

    private final Minecraft client = Minecraft.getInstance();
    private final Workshop view;
    private @Nullable Capture capture;
    private @Nullable Packet packet;

    EditorExport(final @NotNull Workshop view) {

        this.view = view;

    }

    boolean active() {

        return capture != null;

    }

    void draw(final @NotNull Canvas canvas, final @NotNull MarkerLayer markers) {

        final Capture request = Objects.requireNonNull(capture);
        if (!GuiCapture.capturing()) {
            view.status(canvas, Canvas.tr("exporting"));
            return;
        }
        if (request.marked()) {
            markers.draw(canvas, false);
        }
        request.advance(client);

    }

    void cancel() {

        if (capture != null) {
            capture.cancel();
            capture = null;
        }

    }

    void start(final boolean friend) {

        if (view.notes.isEmpty() || active() || GuiCapture.capturing()) {
            view.notifyUser(view.notes.isEmpty() ? "empty" : "error");
            return;
        }
        view.show("");
        try {
            if (friend) {
                capture = Capture.forFriend(client, view.original, view.config, Workshop.entries(), this::revealArchive, this::failed);
            } else {
                final SessionInfo.Snapshot snapshot = SessionInfo.capture(client, view.config, Workshop.entries());
                capture = new Capture(snapshot, this::saved, this::failed);
            }
        } catch (final RuntimeException | LinkageError ignored) {
            failed();
        }

    }

    private void revealArchive(final @NotNull Path path) {

        capture = null;
        try {
            client.keyboardHandler.setClipboard(path.toString());
            view.notifyUser("friendSaved");
        } catch (final RuntimeException ignored) {
            view.notifyUser("saved");
        }
        try {
            Blaze3D.openPath(path.getParent());
        } catch (final RuntimeException ignored) {
            view.notice(path.toString());
        }

    }

    private void saved(final @NotNull Packet result) {

        capture = null;
        view.session.clear();
        Workshop.saveDraft(client, view.config);
        view.offset = 0;
        packet = result;
        view.show("result");

    }

    private void failed() {

        capture = null;
        view.notifyUser("error");

    }

    @NotNull Packet result() {

        return Objects.requireNonNull(packet);

    }

    void copy() {

        copyLarge(result().markdown());
        view.notifyUser("copied");

    }

    /**
     * The game helper encodes the text on the LWJGL stack, which is 64 KiB: a long report crashed the client.
     * The buffer for a report is therefore allocated on the native heap.
     */
    private static void copyLarge(final @NotNull String text) {

        final ByteBuffer buffer = MemoryUtil.memUTF8(text);
        try {
            SDLClipboard.SDL_SetClipboardText(buffer);
        } finally {
            MemoryUtil.memFree(buffer);
        }

    }

    void agent() {

        client.keyboardHandler.setClipboard("/pinpoint " + result().folder());
        view.notifyUser("prompt");

    }

    void folder() {

        Blaze3D.openPath(result().folder());

    }

}
