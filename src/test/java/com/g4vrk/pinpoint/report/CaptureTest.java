package com.g4vrk.pinpoint.report;

import com.g4vrk.pinpoint.target.GuiCapture;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks which asynchronous outcomes may notify the editor after export.
 */
final class CaptureTest {

    private final List<String> outcomes = new ArrayList<>();

    @Test
    void ignoresLateCallbacksAfterTheEditorCloses() {

        final Capture capture = capture();
        capture.cancel();
        capture.finish(new Packet(Path.of("."), "", "saved"));
        capture.finish(null);
        assertEquals(List.of(), outcomes);

    }

    @Test
    void cancellationCannotReleaseAnotherCaptureMask() {

        final Capture first = capture();
        first.cancel();
        final Capture second = capture();
        try {
            first.cancel();
            assertTrue(GuiCapture.capturing());
        } finally {
            second.cancel();
        }

    }

    @Test
    void distinguishesWriteFailureFromASavedLocalCopy() {

        final Capture failed = capture();
        failed.finish(null);
        failed.cancel();
        for (final String status : List.of("saved", "uploaded", "offline")) {
            final Capture capture = capture();
            capture.finish(new Packet(Path.of("."), "", status));
            capture.cancel();
        }
        assertEquals(List.of("failed", "saved", "uploaded", "offline"), outcomes);

    }

    private @NotNull Capture capture() {

        final Report report = new Report(Map.of(), List.of(), List.of(), List.of(), List.of());
        final SessionInfo.Snapshot data = new SessionInfo.Snapshot(report, Path.of("."), UnaryOperator.identity(), 0, "", false);
        return new Capture(data, packet -> outcomes.add(packet.status()), () -> outcomes.add("failed"));

    }

}
