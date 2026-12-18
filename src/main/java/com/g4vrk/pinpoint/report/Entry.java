package com.g4vrk.pinpoint.report;

import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * One numbered annotation in both export formats.
 */
public record Entry(
        int number,
        @NotNull String type,
        @NotNull String color,
        @NotNull String comment,
        @NotNull Map<String, String> target
) {

}
