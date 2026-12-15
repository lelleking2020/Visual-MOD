package dev.aurora.client.util;

public final class ColorUtil {
    private ColorUtil() {}

    public static int alpha(int c) { return (c >>> 24) & 0xFF; }
    public static int red(int c) { return (c >> 16) & 0xFF; }
    public static int green(int c) { return (c >> 8) & 0xFF; }
    public static int blue(int c) { return c & 0xFF; }

    public static int argb(int a, int r, int g, int b) {
        return (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    public static int withAlpha(int c, int a) { return (clamp(a) << 24) | (c & 0xFFFFFF); }

    /** Multiplies the existing alpha by f (0..1). */
    public static int fade(int c, float f) { return withAlpha(c, Math.round(alpha(c) * Math.max(0, Math.min(1, f)))); }

    public static int lerp(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        return argb(
                Math.round(alpha(a) + (alpha(b) - alpha(a)) * t),
                Math.round(red(a) + (red(b) - red(a)) * t),
                Math.round(green(a) + (green(b) - green(a)) * t),
                Math.round(blue(a) + (blue(b) - blue(a)) * t));
    }

    public static int hsb(float h, float s, float b) {
        return 0xFF000000 | (java.awt.Color.HSBtoRGB(h, s, b) & 0xFFFFFF);
    }

    public static float[] toHsb(int c) {
        return java.awt.Color.RGBtoHSB(red(c), green(c), blue(c), null);
    }

    /** Smooth animated rainbow; offsetMs shifts the phase (for per-character waves). */
    public static int rainbow(long offsetMs, float saturation, float brightness) {
        double speedMs = 4000.0;
        float hue = (float) (((System.currentTimeMillis() + offsetMs) % (long) speedMs) / speedMs);
        return hsb(hue, saturation, brightness);
    }

    /** Ping-pong gradient between two colours over time. */
    public static int wave(int a, int b, long offsetMs, double periodMs) {
        double t = ((System.currentTimeMillis() + offsetMs) % (long) periodMs) / periodMs;
        float k = (float) (0.5 - 0.5 * Math.cos(t * Math.PI * 2));
        return lerp(a, b, k);
    }

    public static int brighten(int c, float amount) {
        return lerp(c, withAlpha(0xFFFFFF, alpha(c)), amount);
    }
}
