package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.config.ExportSettings;
import com.g4vrk.pinpoint.report.Draft;
import com.g4vrk.pinpoint.report.Entry;
import com.g4vrk.pinpoint.report.SessionInfo;
import com.g4vrk.pinpoint.ui.kit.GameKeys;
import com.g4vrk.pinpoint.ui.kit.GameSurface;
import com.g4vrk.pinpoint.ui.kit.Painter;
import com.g4vrk.pinpoint.ui.kit.Pointer;
import com.g4vrk.pinpoint.ui.kit.TextArea;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * A real screen in the world, or an input layer over the existing screen.
 * The latter keeps container state and server-side menus alive.
 */
public final class Workshop extends Screen {

    public static final String CLEAR_KEY = "key.pinpoint.clear";
    private static final List<Note> SESSION = new ArrayList<>();
    final KeyMapping clearBinding = KeyMapping.get(CLEAR_KEY);
    final List<Note> notes = SESSION;
    final NoteSession session = new NoteSession(notes);
    final Pointer pointer = new Pointer();
    private final GameSurface surface = new GameSurface();
    final EditorControls controls = new EditorControls(this);
    final @Nullable Screen original;
    final ExportSettings config;
    private final MarkerLayer markers = new MarkerLayer(this);
    private final Runnable close;
    final EditorExport export = new EditorExport(this);
    private long opened;
    private String notice = "";
    private long until;
    private boolean undoHeld;
    private boolean tabHeld;
    private final boolean playerList;
    String page = "";
    String tool = "lasso";
    String kind = "";
    int offset;
    boolean listed;
    boolean addressing;
    final TextArea input = new TextArea(6, text -> {});
    final TextArea url;

    public Workshop(
            final @Nullable Screen original,
            final @NotNull ExportSettings config,
            final @NotNull Runnable close
    ) {

        super(Component.literal("Pinpoint"));
        this.original = original;
        this.config = config;
        this.close = close;
        url = new TextArea(1, text -> {
            config.webhook = text.strip();
            config.upload = false;
        });
        url.value(config.webhook);
        playerList = original == null && Minecraft.getInstance().options.keyPlayerList.isDown();
        tabHeld = InputConstants.isKeyDown(InputConstants.KEY_TAB);
        if (SESSION.isEmpty()) {
            SESSION.addAll(DraftNotes.fromJson(Draft.notes(Minecraft.getInstance().gameDirectory.toPath())));
        }

    }

    /**
     * Keeps the player list available when opening the screen releases the bound key.
     */
    public boolean playerList() {

        return playerList;

    }

    /**
     * Clears saved notes from gameplay without discarding the chat privacy context.
     */
    public static boolean clearNotes() {

        final boolean hadNotes = !SESSION.isEmpty();
        SESSION.clear();
        return hadNotes;

    }

    public static void reset() {

        SESSION.clear();
        SessionInfo.clear();

    }

    /**
     * Mirrors shared notes to the local draft. Empty notes remove it, so cleared notes never come back.
     */
    public static void saveDraft(final @NotNull Minecraft client, final @Nullable ExportSettings config) {

        if (SESSION.isEmpty()) {
            Draft.clear(client.gameDirectory.toPath());
            return;
        }
        Draft.save(SessionInfo.capture(client, config, entries()), DraftNotes.toJson(SESSION));

    }

    /**
     * Saves pending notes before a disconnect. Unlike {@link #saveDraft}, an empty session leaves the stored draft
     * untouched: the notes may simply not be loaded back yet after an earlier disconnect.
     */
    public static void keepDraft(final @NotNull Minecraft client, final @Nullable ExportSettings config) {

        if (!SESSION.isEmpty()) {
            saveDraft(client, config);
        }

    }

    static @NotNull List<Entry> entries() {

        final List<Entry> entries = new ArrayList<>(SESSION.size());
        for (int i = 0; i < SESSION.size(); i++) {
            entries.add(SESSION.get(i).entry(i + 1));
        }
        return entries;

    }

    static @NotNull List<WeakReference<Note>> references() {

        return SESSION.stream().map(WeakReference::new).toList();

    }

    static int indexOf(final @NotNull Note note) {

        for (int i = 0; i < SESSION.size(); i++) {
            if (SESSION.get(i) == note) {
                return i;
            }
        }
        return -1;

    }

    @Override
    protected void init() {

        markers.cancel();
        controls.panels.cancel();
        controls.invalidate();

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

        gui.nextStratum();
        final Window window = minecraft.getWindow();
        final Painter painter = surface.begin(minecraft, config.size / 100f, false);
        final float px = (float) (minecraft.mouseHandler.xpos() * window.getWidth() / window.getScreenWidth());
        final float py = (float) (minecraft.mouseHandler.ypos() * window.getHeight() / window.getScreenHeight());
        final boolean covered = pointer.covers(px, py);
        pointer.begin(painter, px, py);
        final Canvas canvas = new Canvas(painter, pointer, Canvas.theme(config.light), window.getGuiScale() / painter.density(), x, y, covered);
        if (export.active()) {
            export.draw(canvas, markers);
            surface.end(minecraft, gui);
            return;
        }
        gui.fill(0, 0, width, height, 0x300b0706);
        markers.draw(canvas, true);
        controls.draw(canvas, markers.selection(canvas));
        if (until > System.nanoTime()) {
            status(canvas, notice);
        }
        pointer.hint(painter, canvas.theme());
        surface.end(minecraft, gui);

    }

    void status(final @NotNull Canvas canvas, final @NotNull String text) {

        final float limit = canvas.painter().width();
        final float shown = Math.min(limit - 16, Canvas.captionWidth(text));
        canvas.caption(text, (limit - shown) / 2, (height - 58) * canvas.unit(), shown);

    }

    @Override
    public boolean mouseClicked(final @NotNull MouseButtonEvent event, final boolean twice) {

        if (export.active()) {
            return true;
        }
        if (shortcutsEnabled() && clearBinding.matchesMouse(event)) {
            clearAll();
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return true;
        }
        addressing = false;
        if (!pointer.press(GameSurface.pixels(minecraft, event.x()), GameSurface.pixels(minecraft, event.y())) && shortcutsEnabled()) {
            markers.begin((int) event.x(), (int) event.y());
        }
        return true;

    }

    @Override
    public boolean mouseReleased(final @NotNull MouseButtonEvent event) {

        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && !export.active()) {
            pointer.move(GameSurface.pixels(minecraft, event.x()), GameSurface.pixels(minecraft, event.y()));
            pointer.release();
            if (!controls.panels.release(pointer.unitX(), pointer.unitY())) {
                markers.release((int) event.x(), (int) event.y());
            }
        }
        return true;

    }

    @Override
    public boolean mouseDragged(final @NotNull MouseButtonEvent event, final double dx, final double dy) {

        if (export.active() || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return true;
        }
        pointer.move(GameSurface.pixels(minecraft, event.x()), GameSurface.pixels(minecraft, event.y()));
        if (!controls.panels.drag(pointer.unitX(), pointer.unitY())) {
            markers.drag((int) event.x(), (int) event.y());
        }
        return true;

    }

    @Override
    public boolean mouseScrolled(final double x, final double y, final double dx, final double dy) {

        if (page.equals("list")) {
            offset = Math.clamp(offset - (int) Math.signum(dy), 0, Math.max(0, notes.size() - controls.list.rows()));
        } else if (page.equals("edit")) {
            input.scroll((float) dy);
        }
        return true;

    }

    @Override
    public boolean keyPressed(final @NotNull KeyEvent event) {

        if (event.key() == InputConstants.KEY_ESCAPE) {
            if (controls.panels.cancel() || markers.cancel()) {
                return true;
            }
            if (page.isEmpty()) {
                onClose();
            } else {
                back();
            }
        } else if (!export.active()) {
            final boolean enter = event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER;
            if (page.equals("edit")) {
                if (enter && !event.hasShiftDown()) {
                    save();
                    if (event.hasControlDown()) {
                        export.start(false);
                    }
                } else if (enter) {
                    input.insert("\n");
                } else {
                    GameKeys.edit(minecraft, input, event);
                }
            } else if (page.equals("settings")) {
                if (addressing) {
                    GameKeys.edit(minecraft, url, event);
                }
            } else if (event.hasControlDown() && event.key() == InputConstants.KEY_Z) {
                if (!undoHeld) {
                    undoHeld = true;
                    markers.cancel();
                    final boolean undone = session.undo();
                    saveDraft(minecraft, config);
                    notifyUser(undone ? "undone" : "empty");
                    controls.invalidate();
                }
            } else if (clearBinding.matches(event)) {
                clearAll();
            } else if (event.key() == InputConstants.KEY_TAB && page.isEmpty()) {
                if (!tabHeld) {
                    tabHeld = true;
                    controls.panels.switchSide();
                }
            } else if (enter && event.hasControlDown()) {
                export.start(false);
            } else if (page.equals("result") && event.key() == InputConstants.KEY_C && event.hasControlDown() && event.hasShiftDown()) {
                export.agent();
            } else if (page.isEmpty() && event.key() >= InputConstants.KEY_1 && event.key() <= InputConstants.KEY_4) {
                action(EditorControls.TOOLS.get(event.key() - InputConstants.KEY_1));
            }
        }
        return true;

    }

    @Override
    public boolean keyReleased(final @NotNull KeyEvent event) {

        if (event.key() == InputConstants.KEY_Z) {
            undoHeld = false;
        } else if (event.key() == InputConstants.KEY_TAB) {
            tabHeld = false;
        }
        return true;

    }

    /**
     * True while a text field of the editor waits for typed characters.
     */
    public boolean writing() {

        return page.equals("edit") || page.equals("settings") && addressing;

    }

    boolean shortcutsEnabled() {

        return !page.equals("edit") && !page.equals("settings");

    }

    @Override
    public boolean charTyped(final @NotNull CharacterEvent event) {

        if (page.equals("edit")) {
            input.insert(event.codepointAsString());
        } else if (writing()) {
            url.insert(event.codepointAsString());
        }
        return true;

    }

    @Override
    public void onClose() {

        close.run();

    }

    @Override
    public void removed() {

        controls.panels.cancel();
        saveDraft(minecraft, config);
        markers.cancel();
        session.cancel();
        undoHeld = false;
        if (page.equals("edit")) {
            page = "";
        }
        export.cancel();
        if (page.equals("settings")) {
            back();
        }

    }

    long opened() {

        return opened;

    }

    void show(final @NotNull String next) {

        markers.cancel();
        controls.panels.cancel();
        controls.invalidate();
        if (!next.equals("edit")) {
            session.cancel();
        }
        if (page.isEmpty()) {
            opened = System.nanoTime();
        }
        page = next;
        listed = false;
        addressing = false;

    }

    void back() {

        if (page.equals("settings") && !config.save()) {
            notifyUser("error");
        }
        show("");

    }

    void action(final @NotNull String id) {

        if (id.equals("close")) {
            onClose();
            return;
        }
        if (id.equals("clear")) {
            clearAll();
            return;
        }
        if (page.equals("edit")) {
            save();
        } else if (page.equals("settings")) {
            back();
            if (id.equals("settings")) {
                return;
            }
        }
        switch (id) {
            case "send" -> export.start(false);
            case "list", "settings" -> show(page.equals(id) ? "" : id);
            default -> {
                tool = id;
                show("");
            }
        }

    }

    void edit(final @NotNull Note note, final int index) {

        session.edit(note, index);
        kind = note.type();
        input.value(note.text());
        show("edit");

    }

    /**
     * Opens a saved note in its row of the list. The note edited before keeps its changes.
     */
    void open(final int index) {

        if (page.equals("edit")) {
            session.save(kind, input.value());
            saveDraft(minecraft, config);
        }
        edit(notes.get(index), index);
        listed = true;

    }

    void save() {

        session.save(kind, input.value());
        saveDraft(minecraft, config);
        show("");

    }

    void fix() {

        if (FixerBridge.PROVIDER == null) {
            return;
        }
        final int number = session.editing() + 1;
        save();
        if (!FixerBridge.handOff(FixerBridge.PROVIDER, number, this::onClose)) {
            minecraft.gui.hud.setOverlayMessage(Component.translatable("pinpoint.fixFailed"), false);
        }

    }

    void reorder(final int from, final int to) {

        session.move(from, to);
        offset = Math.clamp(offset, Math.max(0, to - controls.list.rows() + 1), to);
        controls.invalidate();
        saveDraft(minecraft, config);

    }

    void delete() {

        session.delete();
        saveDraft(minecraft, config);
        show("list");

    }

    void clearAll() {

        if (page.equals("settings")) {
            back();
        }
        session.clear();
        saveDraft(minecraft, config);
        offset = 0;
        show("");
        notifyUser("cleared");

    }

    void toggleUpload() {

        if (!config.validEndpoint()) {
            notifyUser("invalid");
            return;
        }
        config.upload = !config.upload;

    }

    void notifyUser(final @NotNull String key) {

        notice(Canvas.tr(key));

    }

    void notice(final @NotNull String text) {

        notice = text;
        until = System.nanoTime() + 2200000000L;

    }

}
