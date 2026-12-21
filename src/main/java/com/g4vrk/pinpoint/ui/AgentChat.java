package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.chat.BridgeConnection;
import com.g4vrk.pinpoint.chat.BridgeConnection.Event;
import com.g4vrk.pinpoint.chat.Region;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Client-thread state survives screen changes but never travels to another server.
 */
public final class AgentChat {

    final List<Block> history = new ArrayList<>();
    final ArrayDeque<Event> questions = new ArrayDeque<>();
    @Nullable BridgeConnection channel;
    @Nullable Region region;
    boolean ready;
    boolean busy;
    String draft = "";
    String status = "offline";

    void connect(final @NotNull Minecraft client) {

        if (channel != null) {
            return;
        }
        final BridgeConnection connection = new BridgeConnection();
        channel = connection;
        status = "connecting";
        connection.listen(client.gameDirectory.toPath(), event -> client.execute(() -> {
            if (channel == connection) {
                receive(client, event);
            }
        }), () -> client.execute(() -> {
            if (channel == connection) {
                disconnect();
                add("notice", Canvas.tr("chat.offline"));
            }
        }));

    }

    private void receive(final @NotNull Minecraft client, final @NotNull Event event) {

        final String text = Objects.requireNonNullElse(event.text(), "");
        switch (event.type()) {
            case "ready" -> {
                ready = true;
                status = "ready";
                add("notice", text + " · " + Canvas.tr("chat.privacy"));
            }
            case "question" -> {
                questions.add(event);
                if (questions.size() == 1) {
                    showQuestion();
                }
                if (!(client.gui.screen() instanceof AgentScreen)) {
                    client.gui.hud.setOverlayMessage(Component.translatable("pinpoint.chat.question"), false);
                }
            }
            case "resolved" -> {
                final boolean first = !questions.isEmpty() && questions.getFirst().id() == event.id();
                questions.removeIf(question -> question.id() == event.id());
                if (first) {
                    showQuestion();
                }
            }
            case "region" -> {
                region = event.region();
                if (region != null) {
                    add("notice", region.dimension() + "  " + region.min() + " → " + region.max());
                }
            }
            case "done" -> {
                busy = false;
                status = "ready";
                questions.clear();
                if (!"completed".equals(text)) {
                    add("notice", text);
                }
                if (!(client.gui.screen() instanceof AgentScreen)) {
                    client.gui.hud.setOverlayMessage(Component.translatable("pinpoint.chat.done"), false);
                }
            }
            case "message", "plan" -> {
                if (!history.isEmpty() && history.getLast().append(event, text)) {
                    return;
                }
                push(new Block(event.type(), event.item(), text));
            }
            case "notice" -> add("notice", text);
        }

    }

    void answer(final @NotNull String text) {

        if (channel != null && !questions.isEmpty()) {
            final Event question = questions.removeFirst();
            channel.answer(question.id(), text);
            add("you", text);
            showQuestion();
        }

    }

    private void showQuestion() {

        if (!questions.isEmpty()) {
            final Event question = questions.getFirst();
            add(question.approval() ? "approval" : "question", Objects.requireNonNull(question.text()));
        }

    }

    void add(final @NotNull String kind, final @NotNull String text) {

        push(new Block(kind, null, text));

    }

    private void push(final @NotNull Block block) {

        if (history.size() >= 160) {
            history.removeFirst();
        }
        history.add(block);

    }

    public void tick(final @NotNull Minecraft client) {

        if (region != null) {
            region.highlight(client);
        }

    }

    public void reset() {

        disconnect();
        history.clear();
        draft = "";

    }

    private void disconnect() {

        if (channel != null) {
            channel.close();
            channel = null;
        }
        ready = false;
        busy = false;
        status = "offline";
        questions.clear();
        region = null;

    }

    /**
     * Cache line breaks for completed blocks. Only the streaming tail needs new layout.
     */
    static final class Block {

        final String kind;
        private final @Nullable String item;
        private final StringBuilder content;
        private List<FormattedCharSequence> lines = List.of();
        private int width;
        boolean folded;
        int top;
        int height;

        private Block(final @NotNull String kind, final @Nullable String item, final @NotNull String text) {

            this.kind = kind;
            this.item = item;
            content = new StringBuilder(text);
            folded = "plan".equals(kind);

        }

        private boolean append(final @NotNull Event event, final @NotNull String text) {

            if (item == null || !item.equals(event.item()) || !kind.equals(event.type()) || content.length() >= 2048) {
                return false;
            }
            content.append(text);
            width = 0;
            return true;

        }

        @NotNull List<FormattedCharSequence> layout(final @NotNull Font font, final int available) {

            if (folded) {
                return List.of();
            }
            if (available != width) {
                lines = font.split(Component.literal(content.toString()), available);
                width = available;
            }
            return lines;

        }

    }

}
