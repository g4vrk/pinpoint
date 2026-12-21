package com.g4vrk.pinpoint.report;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * External captures must never inherit the full export payload.
 */
final class ExternalCaptureTest {

    @Test
    void stripsOptionalHistoryAndMasksTargets() {

        final Report report = new Report(Map.of("crosshair.name", "private"), List.of("mod"), List.of(), List.of("chat"), List.of("log"));
        final SessionInfo.Snapshot snapshot = new SessionInfo.Snapshot(report, Path.of("."), value -> value.replace("private", "hidden"), 1, "", false);
        final Report view = snapshot.redacted();
        assertEquals("hidden", view.context().get("crosshair.name"));
        assertTrue(view.mods().isEmpty());
        assertTrue(view.logs().isEmpty());
        assertTrue(view.chat().isEmpty());

    }

}
