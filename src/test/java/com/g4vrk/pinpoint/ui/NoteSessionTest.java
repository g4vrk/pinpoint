package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.target.Target;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises draft cancellation, note order and clearing across editor instances.
 */
final class NoteSessionTest {

    private final List<Note> notes = new ArrayList<>();
    private final NoteSession session = new NoteSession(notes);
    private final Target target = new Target("point", "area", 5, 5, 1, 1, Map.of(), null, "");
    private final Note draft = new Note(target, "box", 5, 5, 10, 10, 320, 240, "bug", 0, "", 0, 0);

    @Test
    void cancelDiscardsOnlyTheDraft() {

        session.edit(draft, 0);
        session.cancel();
        assertTrue(notes.isEmpty());
        session.edit(draft, 0);
        session.save("bug", 0, "first");
        session.edit(notes.getFirst(), 0);
        session.cancel();
        assertEquals("first", notes.getFirst().text());
        assertEquals(-1, session.editing());

    }

    @Test
    void undoRemovesTheLastAddedNoteEvenAfterAnEarlierEdit() {

        session.edit(draft, 0);
        session.save("bug", 0, "first");
        session.edit(draft, 1);
        session.save("bug", 0, "second");
        session.edit(notes.getFirst(), 0);
        session.save("idea", 1, "revised");
        assertTrue(session.undo());
        assertEquals(1, notes.size());
        assertEquals("revised", notes.getFirst().text());
        assertTrue(session.undo());
        assertFalse(session.undo());

    }

    @Test
    void clearingAlsoResetsDraftAndSelection() {

        notes.add(draft);
        session.edit(draft, 1);
        session.clear();
        assertEquals(-1, session.editing());
        assertTrue(notes.isEmpty());
        final NoteSession reopened = new NoteSession(notes);
        reopened.edit(draft, 0);
        reopened.save("bug", 0, "new");
        assertEquals(1, notes.size());
        reopened.edit(notes.getFirst(), 0);
        reopened.delete();
        assertTrue(notes.isEmpty());
        assertEquals(-1, reopened.editing());

    }

}
