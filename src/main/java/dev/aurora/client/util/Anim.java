package dev.aurora.client.util;

/** Frame-rate independent easing helpers. */
public final class Anim {
    private Anim() {}

    /** Exponential approach: speed ~ how many "e-folds" per second. */
    public static float approach(float current, float target, float speed, float dtSeconds) {
        float k = 1f - (float) Math.exp(-speed * dtSeconds);
        float v = current + (target - current) * k;
        return Math.abs(target - v) < 0.001f ? target : v;
    }

    public static float easeOutCubic(float t) {
        t = Math.max(0, Math.min(1, t));
        float f = 1 - t;
        return 1 - f * f * f;
    }

    public static float easeOutBack(float t) {
        t = Math.max(0, Math.min(1, t));
        float c1 = 1.70158f, c3 = c1 + 1;
        return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
    }

    /** Simple per-consumer delta timer. */
    public static final class Timer {
        private long last = System.nanoTime();
        public float tick() {
            long now = System.nanoTime();
            float dt = (now - last) / 1_000_000_000f;
            last = now;
            return Math.min(dt, 0.1f);
        }
    }
}
