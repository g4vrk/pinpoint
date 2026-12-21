package com.g4vrk.pinpoint.ui;

import com.g4vrk.pinpoint.target.Target;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that recovered notes keep their anchors and that broken draft files are ignored.
 */
final class DraftNotesTest {

    @Test
    void notesSurviveJsonRoundTrip() {

        final Target target = new Target("point", "area", 5, 5, 1, 1, Map.of("k", "v"), new Vec3(1, 2, 3), "minecraft:overworld", new AABB(0, 0, 0, 1, 1, 1));
        final Note note = new Note(target, "box", 5, 5, 10, 10, 320, 240, "bug", 0xff0000, "hello", 0, 7);
        final Note restored = DraftNotes.fromJson(DraftNotes.toJson(List.of(note))).getFirst();
        assertEquals("hello", restored.text());
        assertEquals("box", restored.tool());
        assertEquals(7, restored.revision());
        assertEquals(target.world(), restored.target().world());
        assertEquals(target.volume(), restored.target().volume());
        assertEquals(Map.of("k", "v"), restored.target().details());

    }

    @Test
    void incompatibleDataIsIgnored() {

        assertTrue(DraftNotes.fromJson("{not json").isEmpty());
        assertTrue(DraftNotes.fromJson(null).isEmpty());

    }

}
