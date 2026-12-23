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

    void save(final @NotNull String kind, final @NotNull String text) {

        final Note note = draft().edited(kind, text);
        if (editing == notes.size()) {
            notes.add(note);
        } else {
            notes.set(editing, note);
        }
        cancel();

    }

    void move(final int from, final int to) {

        if (from != to && from >= 0 && from < notes.size() && to >= 0 && to < notes.size()) {
            notes.add(to, notes.remove(from));
        }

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
        int newest = notes.size() - 1;
        for (int i = newest - 1; i >= 0; i--) {
            if (notes.get(i).created() > notes.get(newest).created()) {
                newest = i;
            }
        }
        notes.remove(newest);
        cancel();
        return true;

    }

    void clear() {

        cancel();
        notes.clear();

    }

}
