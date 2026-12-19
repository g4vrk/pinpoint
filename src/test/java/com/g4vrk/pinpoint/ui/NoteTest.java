package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.target.Point;
import com.g4vrk.pinpoint.target.Target;
import com.g4vrk.pinpoint.target.WorldView;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercise visibility and export without opening a client window.
 */
final class NoteTest {

    @Test
    void keepsHiddenDrawingsInTheReportWithoutRevivingThemOnEdit() {

        final Note note = note("point", "box", Map.of(), WorldView.revision() - 1).edited("idea", 123, "bridge");
        assertTrue(note.previousView());
        assertNull(note.location(null, 640, 480));
        assertEquals("previous view", note.entry(1).target().get("visibility"));
        assertEquals("bridge", note.entry(1).comment());
        assertEquals("20,30,41,51", note.entry(1).target().get("bounds"));

    }

    @Test
    void limitsExpiryToFreeScreenDrawingsInTheWorld() {

        final long now = WorldView.revision();
        assertEquals(new Point(40, 60, -1), note("point", "arrow", Map.of(), now).location(null, 640, 480));
        assertTrue(note("point", "pin", Map.of(), now - 1).previousView());
        assertTrue(note("point", "comment", Map.of(), now - 1).previousView());
        assertFalse(note("point", "box", Map.of("screen", "Inventory"), now - 1).previousView());
        assertFalse(note("hotbar", "pin", Map.of(), now - 1).previousView());

    }

    private static @NotNull Note note(
            final @NotNull String kind,
            final @NotNull String tool,
            final @NotNull Map<String, String> details,
            final long revision
    ) {

        final Target target = new Target(kind, "area", 20, 30, 1, 1, details, null, "");
        return new Note(target, tool, 20, 30, 60, 80, 320, 240, "bug", 0, "", 0, revision);

    }

}
