package com.g4vrk.pinpoint.target;

import com.g4vrk.pinpoint.target.mixin.ChatLinesAccessor;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.UnaryOperator;

/**
 * Tracks rendered text only in the relevant extraction passes. Text conversion is deferred until a pick.
 */
public final class GuiCapture {

    private static final List<Line> hud = new ArrayList<>();
    private static @Nullable Tooltip previous;
    private static @Nullable Tooltip rendered;
    private static @Nullable String layer;
    private static @Nullable Tooltip current;
    private static volatile @Nullable UnaryOperator<String> privacy;

    private GuiCapture() {

    }

    /**
     * Applies the packet filter only while the client is capturing frames.
     */
    public static void protect(final @Nullable UnaryOperator<String> filter) {

        privacy = filter;

    }

    public static boolean capturing() {

        return privacy != null;

    }

    /**
     * Checks a complete world label before vanilla splits it into independent glyph runs.
     */
    public static boolean sensitive(final @NotNull Component text) {

        final UnaryOperator<String> filter = privacy;
        if (filter == null) {
            return false;
        }
        final String value = text.getString(4097);
        return value.length() > 4096 || !filter.apply(value).equals(value);

    }

    public static @NotNull FormattedCharSequence sanitized(final @NotNull FormattedCharSequence text) {

        final UnaryOperator<String> filter = privacy;
        if (filter == null) {
            return text;
        }
        final String original = plain(text);
        final String masked = filter.apply(original);
        return original.equals(masked) ? text : Component.literal(masked).getVisualOrderText();

    }

    static void init() {

        HudElementRegistry.addFirst(id("begin"), (graphics, delta) -> hud.clear());
        watch(VanillaHudElements.CHAT, "chat");
        watch(VanillaHudElements.PLAYER_LIST, "player_list");
        watch(VanillaHudElements.BOSS_BAR, "bossbar");
        watch(VanillaHudElements.SCOREBOARD, "scoreboard");
        watch(VanillaHudElements.TITLE_AND_SUBTITLE, "title");
        watch(VanillaHudElements.OVERLAY_MESSAGE, "actionbar");
        watch(VanillaHudElements.HELD_ITEM_TOOLTIP, "held_item");

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {

            if (screen instanceof ChatScreen) {
                ScreenEvents.beforeExtract(screen).register((owner, graphics, x, y, tick) -> layer = "chat");
                ScreenEvents.afterExtract(screen).register((owner, graphics, x, y, tick) -> layer = null);
            }

        });

    }

    private static @NotNull Identifier id(final @NotNull String path) {

        return Identifier.fromNamespaceAndPath("pinpoint", path);

    }

    private static void watch(final @NotNull Identifier element, final @NotNull String kind) {

        HudElementRegistry.attachElementBefore(element, id("before_" + kind), (graphics, delta) -> layer = kind);
        HudElementRegistry.attachElementAfter(element, id("after_" + kind), (graphics, delta) -> layer = null);

    }

    /**
     * Keeps the last submitted tooltip for picking before deferred GUI extraction.
     */
    public static void beginFrame() {

        current = null;
        layer = null;
        previous = rendered;
        rendered = null;

    }

    /**
     * Records actual tooltip background coordinates after vanilla positioning.
     */
    public static void beginTooltip(final int x, final int y, final int width, final int height) {

        final Minecraft client = Minecraft.getInstance();
        final int mouseX = (int) client.mouseHandler.getScaledXPos(client.getWindow());
        final int mouseY = (int) client.mouseHandler.getScaledYPos(client.getWindow());
        final ScreenRectangle bounds = new ScreenRectangle(x - 3, y - 3, width + 6, height + 6);
        current = new Tooltip(client.gui.screen(), mouseX, mouseY, bounds, new ArrayList<>());
        rendered = current;

    }

    /**
     * Stops collecting tooltip contents.
     */
    public static void endTooltip() {

        current = null;

    }

    /**
     * Tracks the transformed and clipped text submitted by vanilla.
     */
    public static void text(final @NotNull GuiTextRenderState state, final @NotNull FormattedCharSequence text) {

        if (current != null) {
            current.lines().add(text);
        } else if (layer != null) {
            hud.add(new Line(layer, state, text));
        }

    }

    static @Nullable Target tooltip(
            final @Nullable Screen original,
            final int x,
            final int y,
            final @NotNull Map<String, String> details
    ) {

        final Tooltip tooltip = rendered == null ? previous : rendered;
        if (tooltip == null || tooltip.owner() != original && tooltip.owner() != Minecraft.getInstance().gui.screen()) {
            return null;
        }

        final boolean inside = tooltip.bounds().containsPoint(x, y);
        if (!inside && (x != tooltip.mouseX() || y != tooltip.mouseY())) {
            return null;
        }

        final StringJoiner content = new StringJoiner("\n");
        for (final FormattedCharSequence line : tooltip.lines()) {
            content.add(plain(line));
        }

        details.put("tooltip", content.toString());
        if (!inside) {
            return null;
        }

        final ScreenRectangle bounds = tooltip.bounds();
        final String label = tooltip.lines().isEmpty() ? "Tooltip" : plain(tooltip.lines().getFirst());
        return new Target("tooltip", label, bounds.left(), bounds.top(), bounds.width(), bounds.height(), details, null, "");

    }

    static @Nullable Target hud(final int x, final int y, final @NotNull Map<String, String> details) {

        for (final Line line : hud.reversed()) {
            final ScreenRectangle text = line.state().bounds();
            if (text == null) {
                continue;
            }

            final boolean boss = "bossbar".equals(line.kind());
            final int center = Minecraft.getInstance().getWindow().getGuiScaledWidth() / 2;
            final int left = boss ? Math.min(text.left(), center - 91) : text.left();
            final int right = boss ? Math.max(text.right(), center + 91) : text.right();
            final int bottom = boss ? text.top() + 15 : text.bottom();
            if (x >= left && x < right && y >= text.top() && y < bottom) {
                final boolean chat = line.kind().equals("chat");
                final String content = chat ? message(line.text()) : plain(line.text());
                if (content == null) {
                    continue;
                }
                final String label = chat ? plain(line.text()) : content;
                details.put("text", content);
                return new Target(line.kind(), label, left, text.top(), right - left, bottom - text.top(), details, null, "");
            }
        }

        return null;

    }

    private static @Nullable String message(final @NotNull FormattedCharSequence text) {

        final ChatLinesAccessor chat = (ChatLinesAccessor) Minecraft.getInstance().gui.hud.getChat();
        for (final GuiMessage.Line line : chat.pinpointLines()) {
            if (line.content() == text) {
                return line.parent().content().getString(4096);
            }
        }
        return null;

    }

    private static @NotNull String plain(final @NotNull FormattedCharSequence text) {

        final StringBuilder result = new StringBuilder();
        text.accept((index, style, codePoint) -> {
            result.appendCodePoint(codePoint);
            return true;
        });
        return result.toString();

    }

    /**
     * A vanilla text submission in one HUD layer.
     */
    private record Line(
            @NotNull String kind,
            @NotNull GuiTextRenderState state,
            @NotNull FormattedCharSequence text
    ) {

    }

    /**
     * Final tooltip bounds and the lines actually drawn inside them.
     */
    private record Tooltip(
            @Nullable Screen owner,
            int mouseX,
            int mouseY,
            @NotNull ScreenRectangle bounds,
            @NotNull List<FormattedCharSequence> lines
    ) {

    }

}
