package com.g4vrk.pinpoint.ui.kit;

import org.jetbrains.annotations.NotNull;

/**
 * Every colour a kit widget may use. All values are ARGB.
 */
public record Theme(
        boolean dark,
        float opacity,
        int text,
        int muted,
        int line,
        int hover,
        int field,
        int slot,
        int track,
        int dot,
        int good,
        int warn,
        int bad,
        int added,
        int removed,
        int special,
        @NotNull Accent accent
) {

    public static @NotNull Theme dark(final @NotNull Accent accent) {

        return new Theme(true, .93f, 0xfff2f0eb, 0xffbab6ae, 0x1affffff, 0x12ffffff, 0x0effffff, 0x47000000, 0x1cffffff, 0x57ffffff,
                0xff5cc08a, 0xffe0a84c, 0xfff0716b, 0x2b4ab474, 0x29eb5c56, 0xffc3a2ff, accent);

    }

    public static @NotNull Theme light(final @NotNull Accent accent) {

        return new Theme(false, .95f, 0xff23211f, 0xff57534d, 0x1f1e1914, 0x0f1e1914, 0x9effffff, 0x171e1914, 0x1a1e1914, 0x471e1914,
                0xff1f9a5f, 0xffa96a12, 0xffcc3d37, 0x2428a55a, 0x1fdc3c37, 0xff7c3aed, accent);

    }

}
