package com.g4vrk.pinpoint.report;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that drafts keep notes locally and never publish a packet or touch latest.txt.
 */
final class DraftTest {

    @TempDir
    Path root;

    @Test
    void saveWritesLocalDraftWithoutPublishing() throws IOException {

        Draft.save(snapshot(), "[{\"text\":\"first\"}]");
        assertEquals("[{\"text\":\"first\"}]", Draft.notes(root));
        assertTrue(Files.exists(root.resolve("pinpoint/_draft/report.md")));
        assertFalse(Files.exists(root.resolve("pinpoint/latest.txt")));

    }

    @Test
    void clearRemovesDraftAndIsSafeWhenMissing() {

        Draft.save(snapshot(), "[]");
        Draft.clear(root);
        assertNull(Draft.notes(root));
        assertFalse(Files.exists(root.resolve("pinpoint/_draft")));
        Draft.clear(root);

    }

    private SessionInfo.Snapshot snapshot() {

        final Report report = new Report(Map.of(), List.of(), List.of(), List.of(), List.of());
        return new SessionInfo.Snapshot(report, root, UnaryOperator.identity(), 0, "", false);

    }

}
