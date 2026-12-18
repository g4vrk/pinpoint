package com.g4vrk.pinpoint.report;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * A snapshot detached from the live game before file or network I/O.
 */
public record Report(
        @NotNull Map<String, String> context,
        @NotNull List<String> mods,
        @NotNull List<Entry> notes,
        @NotNull List<String> chat,
        @NotNull List<String> logs
) {

}
