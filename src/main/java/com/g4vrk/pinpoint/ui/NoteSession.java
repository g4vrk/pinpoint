package com.g4vrk.pinpoint.ui;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Each editor owns its draft. Only committed notes survive closing the editor.
 */
final class NoteSession {

    private final List<Note> notes;
    private @Nullable Note draft;
    private int editing = -1;

    NoteSession(final @NotNull List<Note> notes) {

        this.notes = notes;

    }

    void edit(final @NotNull Note note, final int index) {

        draft = note;
        editing = index;

    }

    @NotNull Note draft() {

        if (draft == null) {
            throw new IllegalStateException("No active note");
        }
        return draft;

    }

    int editing() {

        return editing;

    }

    void save(final @NotNull String kind, final int tint, final @NotNull String text) {

        final Note note = draft().edited(kind, tint, text);
        if (editing == notes.size()) {
            notes.add(note);
        } else {
            notes.set(editing, note);
        }
        cancel();

    }

    void cancel() {

        draft = null;
        editing = -1;

    }

    void delete() {

        notes.remove(editing);
        cancel();

    }

    boolean undo() {

        if (notes.isEmpty()) {
            return false;
        }
        notes.removeLast();
        cancel();
        return true;

    }

    void clear() {

        cancel();
        notes.clear();

    }

}
