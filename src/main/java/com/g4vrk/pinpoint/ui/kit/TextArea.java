package com.g4vrk.pinpoint.ui.kit;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Multi line text input with word wrap, selection and undo. It knows nothing about the game or the clipboard.
 */
public final class TextArea {

    public static final float LINE = 22;

    private static final float SIZE = 14;
    private static final int LIMIT = 4096;

    private final StringBuilder value = new StringBuilder();
    private final IntArrayList starts = new IntArrayList();
    private final Consumer<String> changed;
    private String text = "";
    private String undo = "";
    private int caret;
    private int anchor;
    private final int rows;
    private float width;
    private float column = -1;
    private float scroll;
    private long touched;
    private boolean dirty = true;
    private boolean reveal;

    /**
     * Creates an empty area that grows up to the given number of lines.
     */
    public TextArea(final int rows, final @NotNull Consumer<String> changed) {

        this.rows = rows;
        this.changed = changed;
        starts.add(0);

    }

    public @NotNull String value() {

        return text;

    }

    /**
     * Replaces the text from outside, without a change event.
     */
    public void value(final @NotNull String replacement) {

        value.setLength(0);
        value.append(replacement, 0, Math.min(replacement.length(), LIMIT));
        caret = value.length();
        anchor = caret;
        refresh();

    }

    boolean selected() {

        return caret != anchor;

    }

    @NotNull String selection() {

        return value.substring(Math.min(caret, anchor), Math.max(caret, anchor));

    }

    public void insert(final @NotNull String addition) {

        final StringBuilder clean = new StringBuilder(addition.length());
        for (int i = 0; i < addition.length(); i++) {
            final char symbol = addition.charAt(i);
            if (symbol == '\t') {
                clean.append("    ");
            } else if (symbol == '\n' || symbol >= ' ' && symbol != 127) {
                clean.append(symbol);
            }
        }
        final int from = Math.min(caret, anchor);
        final int to = Math.max(caret, anchor);
        int room = Math.min(clean.length(), LIMIT - value.length() + to - from);
        if (room > 0 && room < clean.length() && Character.isHighSurrogate(clean.charAt(room - 1))) {
            room--;
        }
        if (clean.length() > 1 || clean.toString().isBlank()) {
            undo = text;
        }
        value.replace(from, to, clean.substring(0, Math.max(0, room)));
        caret = from + Math.max(0, room);
        anchor = caret;
        edited();

    }

    /**
     * Deletes the selection, or a character or a word next to the caret.
     */
    void delete(final int direction, final boolean word) {

        if (caret == anchor) {
            anchor = word ? jump(direction) : step(direction);
        }
        if (caret != anchor) {
            undo = text;
            final int from = Math.min(caret, anchor);
            value.delete(from, Math.max(caret, anchor));
            caret = from;
            anchor = from;
            edited();
        }

    }

    void undo() {

        final String previous = undo;
        undo = text;
        value(previous);
        changed.accept(text);

    }

    void move(final int direction, final boolean word, final boolean select) {

        if (caret != anchor && !select) {
            caret = direction < 0 ? Math.min(caret, anchor) : Math.max(caret, anchor);
        } else {
            caret = word ? jump(direction) : step(direction);
        }
        placed(select);

    }

    /**
     * Moves by one visual line and keeps the column.
     */
    void vertical(final int direction, final boolean select) {

        final int line = line(caret);
        final float kept = column < 0 ? Typeface.SANS.width(value, starts.getInt(line), caret, SIZE) : column;
        final int next = line + direction;
        if (next < 0 || next >= starts.size()) {
            caret = next < 0 ? 0 : value.length();
        } else {
            caret = nearest(next, kept);
        }
        placed(select);
        column = kept;

    }

    /**
     * Moves to the edge of the visual line, or of the whole text.
     */
    void edge(final boolean end, final boolean whole, final boolean select) {

        final int line = line(caret);
        caret = end ? whole ? value.length() : finish(line) : whole ? 0 : starts.getInt(line);
        placed(select);

    }

    void selectAll() {

        anchor = 0;
        caret = value.length();
        reveal = true;

    }

    private void placed(final boolean select) {

        if (!select) {
            anchor = caret;
        }
        column = -1;
        touched = 0;
        reveal = true;

    }

    private void edited() {

        refresh();
        changed.accept(text);

    }

    private void refresh() {

        text = value.toString();
        dirty = true;
        layout();
        placed(true);

    }

    private int step(final int direction) {

        final int next = caret + direction;
        if (next < 0 || next > value.length()) {
            return caret;
        }
        return next > 0 && next < value.length() && Character.isLowSurrogate(value.charAt(next)) ? next + direction : next;

    }

    private int jump(final int direction) {

        int at = caret;
        final int shift = direction < 0 ? -1 : 0;
        while (at + shift >= 0 && at + shift < value.length() && Character.isWhitespace(value.charAt(at + shift))) {
            at += direction;
        }
        while (at + shift >= 0 && at + shift < value.length() && !Character.isWhitespace(value.charAt(at + shift))) {
            at += direction;
        }
        return at;

    }

    private int line(final int index) {

        int line = starts.size() - 1;
        while (line > 0 && starts.getInt(line) > index) {
            line--;
        }
        return line;

    }

    private int finish(final int line) {

        if (line + 1 >= starts.size()) {
            return value.length();
        }
        final int next = starts.getInt(line + 1);
        return Math.max(starts.getInt(line), next - 1);

    }

    private int nearest(final int line, final float x) {

        final int from = starts.getInt(line);
        final int to = finish(line);
        final int cut = Typeface.SANS.fit(value, from, to, SIZE, Math.max(0, x));
        if (cut < to) {
            final int next = cut + Character.charCount(Character.codePointAt(value, cut));
            final float before = Typeface.SANS.width(value, from, cut, SIZE);
            final float after = Typeface.SANS.width(value, from, next, SIZE);
            return x - before > after - x ? next : cut;
        }
        return cut;

    }

    private void layout() {

        if (!dirty || width <= 0) {
            return;
        }
        dirty = false;
        starts.clear();
        starts.add(0);
        int start = 0;
        while (start < value.length()) {
            int end = value.indexOf("\n", start);
            if (end < 0) {
                end = value.length();
            }
            int cut = Typeface.SANS.fit(value, start, end, SIZE, width);
            if (cut == end) {
                if (end == value.length()) {
                    break;
                }
                start = end + 1;
            } else {
                final int space = value.lastIndexOf(" ", cut);
                cut = space > start ? space + 1 : Math.max(cut, start + 1);
                start = cut;
            }
            starts.add(start);
        }

    }

    /**
     * Height for the given width, limited by the maximum number of lines.
     */
    public float height(final float available) {

        if (available != width) {
            width = available;
            dirty = true;
        }
        layout();
        return Math.min(rows, starts.size()) * LINE;

    }

    public void scroll(final float amount) {

        scroll = Math.clamp(scroll - amount * LINE, 0, Math.max(0, starts.size() - rows) * LINE);

    }

    public void paint(
            final @NotNull Painter painter,
            final @NotNull Pointer pointer,
            final @NotNull Theme theme,
            final float x,
            final float y,
            final float available,
            final boolean focused,
            final @NotNull String hint,
            final @NotNull Runnable focus
    ) {

        final float height = height(available);
        final int active = line(caret);
        if (reveal) {
            reveal = false;
            touched = painter.now();
            scroll = Math.clamp(scroll, (active + 1) * LINE - height, active * LINE);
        }
        scroll = Math.clamp(scroll, 0, starts.size() * LINE - height);
        final Pointer.Drag gesture = (toX, toY) -> {
            final int row = Math.clamp((int) Math.floor((toY - y + scroll) / LINE), 0, starts.size() - 1);
            caret = nearest(row, toX - x);
            column = -1;
            touched = painter.now();
        };
        pointer.zone(painter, x - 6, y - 6, available + 12, height + 12, () -> {
            focus.run();
            gesture.move(pointer.unitX(), pointer.unitY());
            anchor = caret;
            pointer.drag(gesture);
        });
        painter.save();
        painter.clip(x - 1, y, available + 4, height);
        if (value.isEmpty()) {
            painter.clipped(Typeface.SANS, SIZE, hint, x + 2, y + LINE / 2, available - 2, theme.muted());
        }
        final int from = Math.min(caret, anchor);
        final int to = Math.max(caret, anchor);
        for (int line = 0; line < starts.size(); line++) {
            final float top = y + line * LINE - scroll;
            if (painter.hidden(top, LINE)) {
                continue;
            }
            final int start = starts.getInt(line);
            final int end = line + 1 < starts.size() ? starts.getInt(line + 1) : value.length();
            if (from < end && to > start) {
                final float before = Typeface.SANS.width(value, start, Math.max(start, from), SIZE);
                final float after = Typeface.SANS.width(value, start, Math.min(end, to), SIZE);
                painter.fill(x + before, top + 1, Math.max(3, after - before), LINE - 2, Shade.fade(theme.accent().color(), .35f));
            }
            line(painter, start, end, x, top + LINE / 2, theme.text());
        }
        if (focused && (painter.still() || (painter.now() - touched) / 500_000_000L % 2 == 0)) {
            final float before = Typeface.SANS.width(value, starts.getInt(active), caret, SIZE);
            painter.fill(x + before, y + active * LINE - scroll + 3, 1.5f, LINE - 6, theme.text());
        }
        painter.restore();

    }

    private void line(
            final @NotNull Painter painter,
            final int start,
            final int end,
            final float x,
            final float middle,
            final int normal
    ) {

        painter.text(Typeface.SANS, SIZE, value, start, end, x, middle, normal);

    }

}
