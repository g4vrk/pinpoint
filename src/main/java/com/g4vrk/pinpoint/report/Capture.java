package com.g4vrk.pinpoint.report;

import com.g4vrk.pinpoint.config.ExportSettings;
import com.g4vrk.pinpoint.target.GuiCapture;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Waits for the render pipeline before capturing each requested view.
 */
public final class Capture {

    private final SessionInfo.Snapshot data;
    private final @Nullable Consumer<Packet> complete;
    private final Runnable failure;
    private final @Nullable FriendExport friend;
    private @Nullable NativeImage original;
    private int frames;
    private boolean waiting;
    private boolean cancelled;
    private boolean masking = true;

    public Capture(
            final SessionInfo.@NotNull Snapshot data,
            final @NotNull Consumer<Packet> complete,
            final @NotNull Runnable failure
    ) {

        this(data, complete, failure, null);

    }

    private Capture(
            final SessionInfo.@NotNull Snapshot data,
            final @Nullable Consumer<Packet> complete,
            final @NotNull Runnable failure,
            final @Nullable FriendExport friend
    ) {

        this.data = data;
        this.friend = friend;
        this.complete = complete;
        this.failure = failure;
        GuiCapture.protect(data.mask());

    }

    /**
     * Freezes client state before the asynchronous export. Only the marked frame is shared.
     */
    public static @NotNull Capture forFriend(
            final @NotNull Minecraft client,
            final @Nullable Screen original,
            final @NotNull ExportSettings config,
            final @NotNull List<Entry> entries,
            final @NotNull Consumer<Path> complete,
            final @NotNull Runnable failure
    ) {

        final SessionInfo.Snapshot data = SessionInfo.capture(client, config, entries);
        final FriendEnvironment environment = FriendEnvironment.capture(client, original);
        return new Capture(data, null, failure, new FriendExport(environment, complete));

    }

    public boolean marked() {

        return friend != null || !data.saveClean() || original != null;

    }

    public void cancel() {

        cancelled = true;
        releaseMask();
        if (original != null) {
            original.close();
            original = null;
        }

    }

    private void releaseMask() {

        if (masking) {
            masking = false;
            GuiCapture.protect(null);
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
        releaseMask();
        final @Nullable NativeImage clean = original;
        original = null;
        CompletableFuture.runAsync(() -> {
            try (image; clean) {
                if (friend != null) {
                    final Path archive = FriendArchive.write(data, friend.environment(), image::writeToFile);
                    client.execute(() -> {
                        if (!cancelled) {
                            friend.complete().accept(archive);
                        }
                    });
                } else {
                    final Packet result = Packet.write(data, clean, image);
                    client.execute(() -> finish(result));
                }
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
        } else if (complete != null) {
            complete.accept(result);
        }

    }

    private record FriendExport(@NotNull FriendEnvironment environment, @NotNull Consumer<Path> complete) {

    }

}
