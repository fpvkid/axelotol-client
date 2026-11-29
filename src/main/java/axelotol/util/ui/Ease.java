package axelotol.util.ui;

public final class Ease {

    private Ease() {}

    public static float clamp01(float value) {
        return value < 0f ? 0f : (value > 1f ? 1f : value);
    }

    public static float clamp(float value, float min, float max) {
        return value < min ? min : (value > max ? max : value);
    }

    public static float mix(float from, float to, float t) {
        return from + (to - from) * t;
    }

    public static float ramp(float value, float start, float end) {
        if (end <= start) return value >= end ? 1f : 0f;
        return clamp01((value - start) / (end - start));
    }

    public static float damp(float current, float target, float delta, float rate) {
        float step = 1f - (float) Math.exp(-Math.max(0f, rate) * Math.max(0f, delta));
        float next = current + (target - current) * step;
        return Math.abs(target - next) < 0.0008f ? target : next;
    }

    public static float outCubic(float t) {
        float inv = 1f - clamp01(t);
        return 1f - inv * inv * inv;
    }

    public static float outBackSoft(float t) {
        t = clamp01(t);
        float overshoot = 0.78f;
        float inv = t - 1f;
        return 1f + (overshoot + 1f) * inv * inv * inv + overshoot * inv * inv;
    }

    public static float smoothStep(float t) {
        t = clamp01(t);
        return t * t * (3f - 2f * t);
    }

    public static float pulse(long periodMs, long seed) {
        long span = Math.max(1L, periodMs);
        float phase = ((System.currentTimeMillis() + seed) % span) / (float) span;
        return 0.5f + 0.5f * (float) Math.sin(phase * Math.PI * 2f);
    }

    public static float sweep(long periodMs, long seed) {
        long span = Math.max(1L, periodMs);
        return ((System.currentTimeMillis() + seed) % span) / (float) span;
    }

    public static float wave(float position, float span, long periodMs, long seed) {
        float phase = sweep(periodMs, seed);
        float u = span <= 0f ? 0f : position / span;
        return 0.5f + 0.5f * (float) Math.sin((u - phase) * Math.PI * 2f);
    }
}
