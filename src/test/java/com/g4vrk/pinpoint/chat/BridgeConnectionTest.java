package com.g4vrk.pinpoint.chat;

import com.g4vrk.pinpoint.chat.BridgeConnection.Event;
import com.g4vrk.pinpoint.report.Entry;
import com.g4vrk.pinpoint.report.Report;
import com.g4vrk.pinpoint.report.SessionInfo;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Protocol validation and live chat isolation from optional export data.
 */
final class BridgeConnectionTest {

    @Test
    void parsesQuestionAndStreamIdentity() {

        final Event question = BridgeConnection.decode("""
                {"type":"question","id":8,"text":"Where?","options":["A","B"],"approval":false}
                """);
        assertEquals(8, question.id());
        assertEquals(List.of("A", "B"), question.options());
        final Event plan = BridgeConnection.decode("""
                {"type":"plan","item":"step","text":"Check"}
                """);
        assertEquals("step", plan.item());
        assertEquals("Check", plan.text());

    }

    @Test
    void rejectsInvalidBoxes() {

        final String line = """
                {"type":"region","dimension":"overworld","min":[0,-60,0],"max":[3,2,1]}
                """;
        assertEquals(new Region("overworld", List.of(0, -60, 0), List.of(3, 2, 1)), BridgeConnection.decode(line).region());
        assertThrows(RuntimeException.class, () -> BridgeConnection.decode(line.replace("[3,2,1]", "[-1,0,0]")));
        assertThrows(RuntimeException.class, () -> BridgeConnection.decode(line.replace("[3,2,1]", "[1,2]")));

    }

    @Test
    void sendsOnlyRedactedGameData() {

        final Entry note = new Entry(1, "pin", "orange", "name", Map.of());
        final Report report = new Report(Map.of("crosshair.label", "name"), List.of("mod"), List.of(note), List.of("chat"), List.of("log"));
        final SessionInfo.Snapshot snapshot = new SessionInfo.Snapshot(report, Path.of("."), value -> value.replace("name", "masked"), 100, "", true);
        final Report chat = snapshot.forChat();
        assertEquals("masked", chat.notes().getFirst().comment());
        assertEquals(Map.of("crosshair.label", "masked"), chat.context());
        assertEquals(List.of(), chat.mods());
        assertEquals(List.of(), chat.chat());
        assertEquals(List.of(), chat.logs());

    }

}
