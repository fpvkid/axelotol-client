package axelotol.util.ui;

import axelotol.util.ColorUtil;
import axelotol.util.theme.Palette;

public final class UiTheme {

    private static final int GOOD = 0xFF30D158;
    private static final int WARN = 0xFFFF9F0A;
    private static final int BAD = 0xFFFF453A;
    private static final int PURE = 0xFFFFFFFF;
    private static final int VOID_COLOR = 0xFF000000;

    private UiTheme() {}

    public static int accent(int alpha) {
        return ColorUtil.applyAlpha(Palette.accent(), alpha);
    }

    public static int accent(float alpha) {
        return ColorUtil.applyAlpha(Palette.accent(), alpha);
    }

    public static int accentSoft(int alpha) {
        return ColorUtil.applyAlpha(Palette.accentSoft(), alpha);
    }

    public static int accentDeep(int alpha) {
        return ColorUtil.applyAlpha(mix(Palette.accentSoft(), VOID_COLOR, 0.38f), alpha);
    }

    public static int accentLift(int alpha) {
        return ColorUtil.applyAlpha(mix(Palette.accent(), isLight() ? VOID_COLOR : PURE,
                isLight() ? 0.12f : 0.22f), alpha);
    }

    private static float luma(int color) {
        return (0.2126f * ((color >> 16) & 0xFF)
                + 0.7152f * ((color >> 8) & 0xFF)
                + 0.0722f * (color & 0xFF)) / 255f;
    }

    public static boolean isLight() {
        return luma(Palette.surface()) > 0.5f;
    }

    public static int lift(int alpha) {
        return ColorUtil.applyAlpha(isLight() ? mix(Palette.text(), VOID_COLOR, 0.1f) : PURE, alpha);
    }

    public static int sink(int alpha) {
        return ColorUtil.applyAlpha(isLight() ? mix(Palette.text(), VOID_COLOR, 0.25f) : VOID_COLOR, alpha);
    }

    public static int text(int alpha) {
        return label(alpha, 0.95f);
    }

    public static int textDim(int alpha) {
        return label(alpha, 0.74f);
    }

    public static int textFaint(int alpha) {
        return label(alpha, 0.62f);
    }

    public static int textGhost(int alpha) {
        return label(alpha, 0.44f);
    }

    private static int label(int alpha, float opacity) {
        return ColorUtil.applyAlpha(isLight() ? 0xFF121216 : PURE, Math.round(alpha * opacity));
    }

    public static int icon(int alpha) {
        return textFaint(alpha);
    }

    public static int iconOn(int alpha) {
        return textDim(alpha);
    }

    public static int base(int alpha) {
        return ColorUtil.applyAlpha(Palette.surface(), alpha);
    }

    public static int bg(int alpha) {
        return base(alpha);
    }

    public static int raised(int alpha) {
        return ColorUtil.applyAlpha(Palette.surfaceVariant(), alpha);
    }

    public static int raisedHi(int alpha) {
        int tone = mix(raised(255), isLight() ? VOID_COLOR : PURE, isLight() ? 0.04f : 0.06f);
        return ColorUtil.applyAlpha(tone, alpha);
    }

    public static int inset(int alpha) {
        return ColorUtil.applyAlpha(mix(base(255), VOID_COLOR, isLight() ? 0.07f : 0.14f), alpha);
    }

    public static int insetDeep(int alpha) {
        return ColorUtil.applyAlpha(mix(base(255), VOID_COLOR, isLight() ? 0.15f : 0.3f), alpha);
    }

    public static int line(int alpha) {
        return label(alpha, 0.14f);
    }

    public static int lineSoft(int alpha) {
        return label(alpha, 0.08f);
    }

    public static int sheen(int alpha) {
        return ColorUtil.applyAlpha(PURE, alpha);
    }

    public static int shade(int alpha) {
        return ColorUtil.applyAlpha(VOID_COLOR, alpha);
    }

    private static int tone(int base, int alpha) {
        return ColorUtil.applyAlpha(isLight() ? mix(base, VOID_COLOR, 0.25f) : base, alpha);
    }

    public static int good(int alpha) {
        return tone(GOOD, alpha);
    }

    public static int warn(int alpha) {
        return tone(WARN, alpha);
    }

    public static int bad(int alpha) {
        return tone(BAD, alpha);
    }

    public static int state(boolean ok, int alpha) {
        return ok ? good(alpha) : bad(alpha);
    }

    public static int gauge(float ratio, int alpha) {
        if (ratio >= 0.62f) return good(alpha);
        if (ratio >= 0.28f) return warn(alpha);
        return bad(alpha);
    }

    public static int accentWash(int alpha, float strength) {
        return ColorUtil.applyAlpha(Palette.accent(), (int) (alpha * strength));
    }

    public static int onAccent(int alpha) {
        return onColor(Palette.accent(), alpha);
    }

    public static int onColor(int color, int alpha) {
        return ColorUtil.applyAlpha(luma(color) > 0.52f ? 0xFF10121A : PURE, alpha);
    }

    public static int knob(int alpha) {
        return ColorUtil.applyAlpha(PURE, alpha);
    }

    public static int mix(int from, int to, float t) {
        return ColorUtil.interpolateColor(from, to, t);
    }

    public static int alpha(int color, int alpha) {
        return ColorUtil.applyAlpha(color, alpha);
    }

    public static int scale(int color, float factor) {
        return ColorUtil.applyAlpha(color, Ease.clamp01(factor));
    }
}
