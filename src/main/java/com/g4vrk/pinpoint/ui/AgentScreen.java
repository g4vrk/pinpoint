package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.chat.BridgeConnection;
import com.g4vrk.pinpoint.chat.BridgeConnection.Event;
import com.g4vrk.pinpoint.chat.Region;
import com.g4vrk.pinpoint.report.SessionInfo;
import com.g4vrk.pinpoint.target.GuiCapture;
import com.g4vrk.pinpoint.ui.AgentChat.Block;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A non-pausing chat. Hides its entire surface for the protected screenshot pass.
 */
public final class AgentScreen extends Screen {

    private static final int TOP = 36;
    private final AgentChat chat;
    private EditBox input;
    private int left;
    private int span;
    private int bottom;
    private int offset;
    private int overflow;
    private int origin;
    private int frames;
    private int optionStart;
    private @Nullable Event visible;
    private SessionInfo.@Nullable Snapshot capture;

    public AgentScreen(final @NotNull AgentChat chat) {

        super(Component.literal("Pinpoint"));
        this.chat = chat;

    }

    @Override
    protected void init() {

        span = Math.min(420, width - 24);
        left = (width - span) / 2;
        input = addRenderableWidget(new EditBox(font, left + 6, height - 29, span - 70, 16, title));
        input.setMaxLength(4096);
        input.setValue(chat.draft);
        input.setResponder(value -> chat.draft = value);
        input.setHint(Component.translatable("pinpoint.chat.input"));
        setInitialFocus(input);
        chat.connect(minecraft);

    }

    @Override
    public boolean isPauseScreen() {

        return false;

    }

    @Override
    public void extractBackground(
            final @NotNull GuiGraphicsExtractor gui,
            final int x,
            final int y,
            final float delta
    ) {

    }

    @Override
    public void extractRenderState(
            final @NotNull GuiGraphicsExtractor gui,
            final int x,
            final int y,
            final float delta
    ) {

        if (capture != null) {
            advance(capture);
            return;
        }
        final Canvas canvas = new Canvas(gui, font, x, y);
        gui.nextStratum();
        gui.fill(0, 0, width, height, 0x58090707);
        canvas.card(left - 5, 6, span + 10, height - 12);
        canvas.label("Pinpoint", left + 6, 17, Canvas.GOLD);
        canvas.clipped(Canvas.tr("chat." + chat.status), left + 62, 17, span - 145, Canvas.MUTED);
        if (chat.region != null) {
            button(canvas, left + span - 78, 12, 74, Canvas.tr("chat.hide"), true);
        }
        if (visible != chat.questions.peek()) {
            visible = chat.questions.peek();
            optionStart = 0;
            offset = 0;
        }
        bottom = height - 37;
        if (visible != null && visible.options() != null && !visible.options().isEmpty()) {
            choices(canvas, visible.options());
        }
        history(canvas);
        final boolean enabled = visible == null ? chat.ready && !chat.busy : !visible.approval();
        input.setEditable(enabled);
        button(canvas, left + span - 57, height - 31, 53, Canvas.tr(chat.channel == null ? "chat.retry" : "chat.send"), enabled || chat.channel == null);
        super.extractRenderState(gui, x, y, delta);

    }

    private void history(final @NotNull Canvas canvas) {

        int total = 0;
        for (final Block block : chat.history) {
            block.top = total;
            block.height = 22 + block.layout(font, span - 28).size() * 11;
            total += block.height + 4;
        }
        overflow = Math.max(0, total - (bottom - TOP));
        offset = Math.clamp(offset, 0, overflow);
        origin = TOP - overflow + offset;
        canvas.gui().enableScissor(left, TOP, left + span, bottom);
        for (final Block block : chat.history) {
            final int y = origin + block.top;
            if (y + block.height <= TOP || y >= bottom) {
                continue;
            }
            final boolean question = "question".equals(block.kind) || "approval".equals(block.kind);
            final boolean plan = "plan".equals(block.kind);
            final int accent = question ? Canvas.GOLD : "you".equals(block.kind) ? 0xff85ddcc : Canvas.MUTED;
            canvas.round(left + 4, y, span - 10, block.height, 4, question ? 0xff3c281d : Canvas.INK);
            final String prefix = plan ? (block.folded ? "+  " : "−  ") : "";
            canvas.label(prefix + Canvas.tr("chat." + block.kind), left + 12, y + 6, accent);
            final List<FormattedCharSequence> lines = block.layout(font, span - 28);
            final int start = Math.max(0, (TOP - y - 18) / 11);
            for (int i = start; i < lines.size() && y + 18 + i * 11 < bottom; i++) {
                canvas.gui().text(font, lines.get(i), left + 12, y + 18 + i * 11, plan ? Canvas.MUTED : Canvas.TEXT, false);
            }
        }
        canvas.gui().disableScissor();
        if (overflow > 0) {
            final int bar = bottom - TOP;
            final int size = Math.max(8, bar * bar / total);
            final int y = TOP + (bar - size) * (overflow - offset) / overflow;
            canvas.gui().fill(left + span - 3, y, left + span - 1, y + size, Canvas.GOLD);
        }

    }

    private void choices(final @NotNull Canvas canvas, final @NotNull List<String> options) {

        final int count = Math.min(4, options.size());
        bottom -= 24;
        final int step = (span - 8) / (count + (options.size() > count ? 1 : 0));
        for (int i = 0; i < count; i++) {
            button(canvas, left + 4 + step * i, bottom + 2, step - 2, options.get(optionStart + i), true);
        }
        if (options.size() > count) {
            button(canvas, left + 4 + step * count, bottom + 2, step - 2, "…", true);
        }

    }

    private void button(
            final @NotNull Canvas canvas,
            final int x,
            final int y,
            final int width,
            final @NotNull String label,
            final boolean enabled
    ) {

        final boolean hover = enabled && canvas.over(x, y, width, 19);
        canvas.round(x, y, width, 19, 4, hover ? Canvas.GOLD : enabled ? Canvas.EDGE : Canvas.INK);
        canvas.clipped(label, x + 5, y + 6, width - 10, hover ? Canvas.INK : enabled ? Canvas.TEXT : Canvas.MUTED);

    }

    @Override
    public boolean mouseScrolled(final double x, final double y, final double dx, final double dy) {

        offset = Math.clamp(offset + (int) Math.round(dy * 24), 0, overflow);
        return true;

    }

    @Override
    public boolean mouseClicked(final @NotNull MouseButtonEvent event, final boolean twice) {

        if (capture != null || visible != chat.questions.peek()) {
            return true;
        }
        final int x = (int) event.x() - left;
        final int y = (int) event.y();
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || x < 4 || x >= span - 4) {
            return false;
        }
        if (y >= 12 && y < 31 && x >= span - 78) {
            chat.region = null;
            return true;
        }
        if (y >= TOP && y < bottom) {
            for (final Block block : chat.history) {
                final int line = y - origin - block.top;
                if (line >= 0 && line < 21 && "plan".equals(block.kind)) {
                    block.folded = !block.folded;
                    return true;
                }
            }
        } else if (visible != null && visible.options() != null && !visible.options().isEmpty() && y >= bottom + 2 && y < bottom + 21) {
            final List<String> options = visible.options();
            final int step = (span - 8) / Math.min(5, options.size());
            final int index = (x - 4) / step;
            if (index == 4 && options.size() > 4) {
                optionStart = optionStart == options.size() - 4 ? 0 : Math.min(options.size() - 4, optionStart + 4);
            } else if (index < Math.min(4, options.size()) && (x - 4) % step < step - 2) {
                chat.answer(options.get(optionStart + index));
            }
            return true;
        } else if (y >= height - 31 && y < height - 12 && x >= span - 57) {
            submit();
            return true;
        }
        return super.mouseClicked(event, twice);

    }

    @Override
    public boolean keyPressed(final @NotNull KeyEvent event) {

        if (event.key() == InputConstants.KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (capture != null) {
            return true;
        }
        if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
            submit();
            return true;
        }
        return super.keyPressed(event);

    }

    private void submit() {

        if (chat.channel == null) {
            chat.connect(minecraft);
            return;
        }
        final String text = input.getValue().strip();
        if (text.isEmpty() || !chat.ready || visible != chat.questions.peek()) {
            return;
        }
        if (visible != null) {
            if (!visible.approval()) {
                chat.answer(text);
                input.setValue("");
            }
        } else if (!chat.busy && minecraft.level != null) {
            capture = SessionInfo.capture(minecraft, null, Workshop.entries());
            input.setEditable(false);
            GuiCapture.protect(capture.mask());
            frames = 0;
        }
        offset = 0;

    }

    private void advance(final SessionInfo.@NotNull Snapshot snapshot) {

        if (++frames > 200 || !chat.ready || minecraft.level == null || minecraft.gui.overlay() != null
                || !minecraft.level.dimension().identifier().toString().equals(snapshot.report().context().get("dimension"))) {
            cancelCapture();
            chat.add("notice", Canvas.tr("chat.failed"));
            return;
        }
        if (frames != 4) {
            return;
        }
        final BridgeConnection channel = chat.channel;
        final Region selection = Region.selection(snapshot.report().context().get("dimension"));
        final String text = input.getValue().strip();
        try {
            Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> minecraft.execute(() -> {
                if (capture != snapshot || channel == null || channel != chat.channel) {
                    image.close();
                    return;
                }
                cancelCapture();
                chat.busy = true;
                chat.status = "working";
                chat.add("you", text);
                if (selection != null) {
                    chat.add("notice", "Axiom  " + selection.min() + " → " + selection.max());
                }
                input.setValue("");
                channel.send(text, snapshot, selection, image);
            }));
        } catch (final RuntimeException ignored) {
            cancelCapture();
            chat.add("notice", Canvas.tr("chat.failed"));
        }

    }

    private void cancelCapture() {

        if (capture != null) {
            capture = null;
            GuiCapture.protect(null);
        }

    }

    @Override
    public void removed() {

        cancelCapture();
        super.removed();

    }

}
