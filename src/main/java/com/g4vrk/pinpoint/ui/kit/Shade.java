package com.g4vrk.pinpoint.ui.kit;

/**
 * ARGB colour arithmetic.
 */
public final class Shade {

    private Shade() {

    }

    /**
     * Multiplies the alpha of a colour.
     */
    public static int fade(final int color, final float factor) {

        return Math.round((color >>> 24) * Math.clamp(factor, 0f, 1f)) << 24 | color & 0xffffff;

    }

    /**
     * Linear blend of two colours, 0 keeps the first one.
     */
    public static int mix(final int first, final int second, final float amount) {

        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            final int from = first >>> shift & 255;
            final int to = second >>> shift & 255;
            result |= Math.round(from + (to - from) * Math.clamp(amount, 0f, 1f)) << shift;
        }
        return result;

    }

}
