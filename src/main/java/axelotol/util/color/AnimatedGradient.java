package axelotol.util.color;

import axelotol.util.theme.Palette;

public final class AnimatedGradient {

    private static final double FLOW_SPEED = 2600.0;
    private static final double FLOW_OFFSET = 0.105;
    private static final double BREATH_SPEED = 5200.0;
    private static final double SHINE_SPEED = 4200.0;
    private static final double SHINE_OFFSET = 0.16;

    private AnimatedGradient() {}

    public static int colorRgb(int charIndex) {
        return colorRgb(charIndex, frameTimeMillis());
    }

    public static long frameTimeMillis() {
        return System.nanoTime() / 1_000_000L;
    }

    public static int colorRgb(int charIndex, long timeMillis) {
        int primary = Palette.accent();
        int secondary = Palette.accentSoft();
        return colorRgb(charIndex, timeMillis, primary, secondary);
    }

    public static int colorRgb(int charIndex, long timeMillis, int primary, int secondary) {
        double flow = timeMillis / FLOW_SPEED - charIndex * FLOW_OFFSET;
        double wave = 0.5 + 0.5 * Math.sin(flow * Math.PI * 2.0);
        int base = interpolateRgb(primary, secondary, smoothStep(wave));
        double breath = 0.5 + 0.5 * Math.sin(timeMillis / BREATH_SPEED * Math.PI * 2.0 + charIndex * 0.22);
        int lifted = interpolateRgb(base, brighten(base, 1.16), breath * 0.08);
        double shineWave = Math.max(0.0, Math.sin((timeMillis / SHINE_SPEED - charIndex * SHINE_OFFSET) * Math.PI * 2.0));
        double shine = Math.pow(shineWave, 8.0) * 0.16;
        return interpolateRgb(lifted, brighten(lifted, 1.26), shine);
    }

    private static double smoothStep(double t) {
        t = Math.max(0.0, Math.min(1.0, t));
        return t * t * (3.0 - 2.0 * t);
    }

    private static int interpolateRgb(int a, int b, double t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = clamp((int) (ar + (br - ar) * t));
        int g = clamp((int) (ag + (bg - ag) * t));
        int bl = clamp((int) (ab + (bb - ab) * t));
        return (r << 16) | (g << 8) | bl;
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static int brighten(int color, double factor) {
        int r = clamp((int) (((color >> 16) & 0xFF) * factor));
        int g = clamp((int) (((color >> 8) & 0xFF) * factor));
        int b = clamp((int) ((color & 0xFF) * factor));
        return (r << 16) | (g << 8) | b;
    }
}
