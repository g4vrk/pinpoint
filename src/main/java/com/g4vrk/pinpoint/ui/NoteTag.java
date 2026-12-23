package com.g4vrk.pinpoint.ui;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Stable report IDs and the marker palette. An empty ID means no tag.
 */
final class NoteTag {

    static final List<String> OPTIONS = List.of("bug", "edit", "question", "idea");

    private NoteTag() {

    }

    static @NotNull String normalize(final @Nullable String value) {

        if ("change".equals(value)) {
            return "edit";
        }
        return value != null && OPTIONS.contains(value) ? value : "";

    }

    static int color(final @NotNull String tag) {

        return switch (tag) {
            case "bug" -> 0xffff5c20;
            case "edit" -> 0xffffad36;
            case "question" -> 0xff7bcaff;
            case "idea" -> 0xffc3a2ff;
            default -> Canvas.MINT;
        };

    }

}
