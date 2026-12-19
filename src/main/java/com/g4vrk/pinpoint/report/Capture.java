package com.g4vrk.pinpoint.report;

import com.g4vrk.pinpoint.target.GuiCapture;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Waits for the render pipeline before capturing each requested view.
 */
public final class Capture {

    private final SessionInfo.Snapshot data;
    private final Consumer<Packet> complete;
    private final Runnable failure;
    private @Nullable NativeImage original;
    private int frames;
    private boolean waiting;
    private boolean cancelled;

    public Capture(
            final @NotNull SessionInfo.Snapshot data,
            final @NotNull Consumer<Packet> complete,
            final @NotNull Runnable failure
    ) {

        this.data = data;
        this.complete = complete;
        this.failure = failure;
        GuiCapture.protect(data.mask());

    }

    public boolean marked() {

        return !data.saveClean() || original != null;

    }

    public void cancel() {

        cancelled = true;
        GuiCapture.protect(null);
        if (original != null) {
            original.close();
            original = null;
        }

    }

    public void advance(final @NotNull Minecraft client) {

        if (waiting || cancelled || ++frames < 4) {
            return;
        }
        waiting = true;
        try {
            Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> client.execute(() -> receive(client, image)));
        } catch (final RuntimeException ignored) {
            cancel();
            failure.run();
        }

    }

    private void receive(final @NotNull Minecraft client, final @NotNull NativeImage image) {

        if (cancelled) {
            image.close();
            return;
        }
        if (!marked()) {
            original = image;
            waiting = false;
            frames = 0;
            return;
        }
        GuiCapture.protect(null);
        final @Nullable NativeImage clean = original;
        original = null;
        CompletableFuture.runAsync(() -> {
            try (image; clean) {
                final Packet result = Packet.write(data, clean, image);
                client.execute(() -> finish(result));
            } catch (final IOException | RuntimeException ignored) {
                client.execute(() -> finish(null));
            }
        });

    }

    /**
     * Dispatches on the client thread. A closed editor no longer owns the shared notes.
     */
    void finish(final @Nullable Packet result) {

        if (cancelled) {
            return;
        }
        if (result == null) {
            failure.run();
        } else {
            complete.accept(result);
        }

    }

}
