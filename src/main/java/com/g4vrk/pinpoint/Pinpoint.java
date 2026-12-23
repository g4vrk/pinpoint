package com.g4vrk.pinpoint;

import com.g4vrk.pinpoint.config.ExportSettings;
import com.g4vrk.pinpoint.report.SessionInfo;
import com.g4vrk.pinpoint.target.TargetPicker;
import com.g4vrk.pinpoint.target.mixin.ChatInputAccessor;
import com.g4vrk.pinpoint.ui.PinpointCapture;
import com.g4vrk.pinpoint.ui.Workshop;
import com.g4vrk.pinpoint.ui.kit.TextFocus;
import com.g4vrk.pinpoint.ui.kit.Typeface;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


/**
 * Routes Fabric input without replacing open vanilla or modded container screens.
 */
public final class Pinpoint implements ClientModInitializer {

    private final ExportSettings preferences = ExportSettings.load();
    private final TextFocus input = new TextFocus();
    private @Nullable Workshop layer;
    private KeyMapping binding;

    @Override
    public void onInitializeClient() {

        final KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("pinpoint", "tools"));
        binding = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.pinpoint.annotate", InputConstants.KEY_K, category));
        final KeyMapping clear = KeyMappingHelper.registerKeyMapping(new KeyMapping(Workshop.CLEAR_KEY, InputConstants.KEY_DELETE, category));
        Thread.ofPlatform().daemon().name("pinpoint fonts").start(Typeface::warm);
        TargetPicker.init();
        SessionInfo.init();
        PinpointCapture.bindEditor(this::openEditor);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (clear.consumeClick()) {
                if (client.gui.screen() == null && client.gui.overlay() == null && client.level != null && Workshop.clearNotes()) {
                    Workshop.saveDraft(client, preferences);
                    client.gui.hud.setOverlayMessage(Component.translatable("pinpoint.cleared"), false);
                }
            }
            while (binding.consumeClick()) {
                if (client.gui.screen() == null && client.gui.overlay() == null && client.level != null) {
                    openEditor(client);
                }
            }
            final Workshop editor = layer != null ? layer : client.gui.screen() instanceof Workshop own ? own : null;
            input.update(client, editor != null && editor.writing());
        });
        ScreenEvents.AFTER_INIT.register(this::attach);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {

            Workshop.saveDraft(client, preferences);
            Workshop.reset();

        });

    }

    /**
     * Opens the world editor using the same settings as the key binding.
     * Never replace an active editor, including one attached to another screen.
     */
    private @Nullable Workshop openEditor(final @NotNull Minecraft client) {

        if (layer != null || client.gui.screen() instanceof Workshop || client.gui.overlay() != null || client.level == null) {
            return null;
        }
        final Workshop editor = new Workshop(null, preferences, () -> client.gui.setScreen(null));
        client.gui.setScreen(editor);
        return client.gui.screen() == editor ? editor : null;

    }

    private void attach(
            final @NotNull Minecraft client,
            final @NotNull Screen screen,
            final int width,
            final int height
    ) {

        if (screen instanceof Workshop) {
            return;
        }
        if (layer != null) {
            layer.resize(width, height);
        }
        ScreenEvents.remove(screen).register(owner -> detach());
        ScreenEvents.afterExtract(screen).register((owner, gui, x, y, delta) -> {
            if (layer != null && client.gui.screen() == owner) {
                layer.extractRenderState(gui, x, y, delta);
            }
        });
        ScreenKeyboardEvents.allowKeyPress(screen).register((owner, key) -> {
            if (layer != null) {
                layer.keyPressed(key);
                return false;
            }
            if (binding.matches(key) && (key.hasAltDown() || acceptsShortcut(owner))) {
                layer = new Workshop(owner, preferences, this::detach);
                layer.init(owner.width, owner.height);
                return false;
            }
            return true;
        });
        ScreenKeyboardEvents.allowCharType(screen).register((owner, event) -> layer == null || !layer.charTyped(event));
        ScreenKeyboardEvents.allowKeyRelease(screen).register((owner, event) -> layer == null || !layer.keyReleased(event));
        ScreenMouseEvents.allowMouseClick(screen).register((owner, event) -> layer == null || !layer.mouseClicked(event, false));
        ScreenMouseEvents.allowMouseRelease(screen).register((owner, event) -> layer == null || !layer.mouseReleased(event));
        ScreenMouseEvents.allowMouseDrag(screen).register((owner, event, dx, dy) -> layer == null || !layer.mouseDragged(event, dx, dy));
        ScreenMouseEvents.allowMouseScroll(screen).register((owner, x, y, dx, dy) -> layer == null || !layer.mouseScrolled(x, y, dx, dy));

    }

    private static boolean acceptsShortcut(final @NotNull Screen owner) {

        if (owner instanceof ChatScreen) {
            return ((ChatInputAccessor) owner).pinpointInput().getValue().isEmpty();
        }
        return !TextFocus.active(Minecraft.getInstance());

    }

    private void detach() {

        if (layer != null) {
            layer.removed();
            layer = null;
        }

    }

}
