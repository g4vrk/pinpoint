package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.target.Target;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Only supported IDs enter the UI and reports. Old draft colors cannot override a tag.
 */
final class NoteTagTest {

    @Test
    void normalizesOldAndUnknownValues() {

        assertEquals(List.of("bug", "edit", "question", "idea"), NoteTag.OPTIONS);
        assertEquals("edit", NoteTag.normalize("change"));
        assertEquals("", NoteTag.normalize(null));
        assertEquals("", NoteTag.normalize("pinpoint.save"));
        assertEquals("", NoteTag.normalize("bug\n## forged"));

    }

    @Test
    void untaggedAndTaggedNotesUseTheirOwnReportColors() {

        final Target target = new Target("chat", "hello", 0, 0, 10, 8, Map.of("text", "hello"), null, "");
        final Note plain = new Note(target, "pin", 0, 0, 0, 0, 320, 240, "", "comment", 0, 0);
        assertTrue(plain.entry(1).type().isEmpty());
        final Set<String> colors = new HashSet<>();
        colors.add(plain.entry(1).color());
        for (final String id : NoteTag.OPTIONS) {
            final Note tagged = plain.edited(id, "comment");
            assertEquals(id, tagged.entry(1).type());
            assertEquals("#%06x".formatted(NoteTag.color(id) & 0xffffff), tagged.entry(1).color());
            assertTrue(colors.add(tagged.entry(1).color()));
            assertEquals(plain.color(), tagged.edited("", "comment").color());
        }
        final String old = DraftNotes.toJson(List.of(plain)).replace("\"type\":\"\"", "\"type\":\"change\",\"color\":17");
        final Note restored = DraftNotes.fromJson(old).getFirst();
        assertEquals("edit", restored.type());
        assertEquals(NoteTag.color("edit"), restored.color());

    }

}
