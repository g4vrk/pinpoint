package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.report.SessionInfo;
import com.g4vrk.pinpoint.target.GuiCapture;
import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/**
 * Client-thread scope for one protected frame and a detached, redacted report.
 * Hide your screen for several frames, then request the screenshot. Close this scope
 * after readback, on cancellation and on screen removal. Does not clear notes.
 */
@ApiStatus.Experimental
public final class PinpointCapture implements AutoCloseable {

    private final String json;
    private boolean closed;

    private PinpointCapture(final SessionInfo.@NotNull Snapshot snapshot) {

        json = new Gson().toJson(snapshot.redacted());
        GuiCapture.protect(snapshot.mask());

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

    @Override
    public void close() {

        if (!closed) {
            closed = true;
            GuiCapture.protect(null);
        }

    }

}
