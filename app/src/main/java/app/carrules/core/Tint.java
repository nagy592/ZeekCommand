package app.carrules.core;

/** Colour arithmetic for the user's own colour scheme. Colours are ARGB ints, as Android uses them. */
public final class Tint {
    public static final int WHITE = 0xFFFFFFFF;
    public static final int BLACK = 0xFF000000;

    private Tint() {}

    /** Mixes {@code amount} (0..1) of {@code over} into {@code base}. The result is opaque. */
    public static int mix(int base, int over, float amount) {
        float a = Math.max(0f, Math.min(1f, amount));
        int r = Math.round(((base >> 16) & 0xFF) * (1 - a) + ((over >> 16) & 0xFF) * a);
        int g = Math.round(((base >> 8) & 0xFF) * (1 - a) + ((over >> 8) & 0xFF) * a);
        int b = Math.round((base & 0xFF) * (1 - a) + (over & 0xFF) * a);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Contrast ratio between two colours, from 1 (same) to 21 (black on white). */
    public static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(int c) {
        return 0.2126 * channel((c >> 16) & 0xFF) + 0.7152 * channel((c >> 8) & 0xFF) + 0.0722 * channel(c & 0xFF);
    }

    private static double channel(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    /**
     * Moves {@code colour} towards white or black (whichever stands out on {@code background}) until it
     * reaches the wanted contrast. A colour that is already readable is returned unchanged.
     */
    public static int readableOn(int colour, int background, double wanted) {
        int toward = contrast(WHITE, background) > contrast(BLACK, background) ? WHITE : BLACK;
        int result = 0xFF000000 | colour;
        for (int step = 1; step <= 20 && contrast(result, background) < wanted; step++) {
            result = mix(colour, toward, step / 20f);
        }
        return result;
    }

    /** Black-ish or white text, whichever reads better on the colour. */
    public static int inkFor(int colour) {
        int dark = 0xFF0B1012;
        return contrast(dark, colour) >= contrast(WHITE, colour) ? dark : WHITE;
    }
}
