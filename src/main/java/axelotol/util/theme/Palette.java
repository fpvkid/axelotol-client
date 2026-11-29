package axelotol.util.theme;

import axelotol.modules.impl.render.Hud;
import axelotol.util.ColorUtil;
import axelotol.util.render.Render2D;

public final class Palette {

    private static final int FALLBACK_ACCENT = 0xFF91B9EC;
    private static final int FALLBACK_ACCENT_SOFT = 0xFFB7CDF0;
    private static final int FALLBACK_SURFACE = 0xFF1C232D;
    private static final int FALLBACK_SURFACE_VAR = 0xFF293440;
    private static final int FALLBACK_OUTLINE = 0xFF6B7B90;
    private static final int FALLBACK_TEXT = 0xFFF2F5FA;
    private static final int FALLBACK_TEXT_MUTED = 0xFFB2BECE;
    private static int currentAccent = FALLBACK_ACCENT;
    private static int currentAccentSoft = FALLBACK_ACCENT_SOFT;
    private static int currentSurface = FALLBACK_SURFACE;
    private static int currentSurfaceVariant = FALLBACK_SURFACE_VAR;
    private static int currentOutline = FALLBACK_OUTLINE;
    private static int currentText = FALLBACK_TEXT;
    private static int currentTextMuted = FALLBACK_TEXT_MUTED;
    private static float currentCornerSize = 3f;
    private static float currentAccentMix;

    private Palette() {}

    public static void refresh() {
        Hud theme;
        try {
            theme = Hud.getInstance();
        } catch (Throwable ignored) {
            theme = null;
        }
        if (theme == null) {
            currentAccent = FALLBACK_ACCENT;
            currentAccentSoft = FALLBACK_ACCENT_SOFT;
            currentSurface = FALLBACK_SURFACE;
            currentSurfaceVariant = FALLBACK_SURFACE_VAR;
            currentOutline = FALLBACK_OUTLINE;
            currentText = FALLBACK_TEXT;
            currentTextMuted = FALLBACK_TEXT_MUTED;
            currentCornerSize = 3f;
            currentAccentMix = 0f;
            Render2D.setBlurAllowed(true);
            return;
        }
        Render2D.setBlurAllowed(theme.panelBlur.isValue());
        ThemePresets.Preset preset = theme.activePreset();
        currentAccent = opaque(preset != null ? preset.accent() : theme.accent.getColor());
        currentAccentSoft = opaque(preset != null ? preset.accentSoft() : theme.accentSoft.getColor());
        currentSurface = opaque(preset != null ? preset.surface() : theme.surface.getColor());
        currentSurfaceVariant = opaque(preset != null ? preset.surfaceVariant() : theme.surfaceVariant.getColor());
        currentOutline = opaque(preset != null ? preset.outline() : theme.outline.getColor());
        currentText = opaque(preset != null ? preset.textPrimary() : theme.textPrimary.getColor());
        currentTextMuted = opaque(preset != null ? preset.textMuted() : theme.textMuted.getColor());
        currentCornerSize = 3f;
        currentAccentMix = 0f;
    }

    private static int opaque(int color) {
        return color | 0xFF000000;
    }

    public static int accent() {
        return currentAccent;
    }

    public static int accentSoft() {
        return currentAccentSoft;
    }

    public static int surface() {
        return currentSurface;
    }

    public static int surfaceVariant() {
        return currentSurfaceVariant;
    }

    public static int outline() {
        return currentOutline;
    }

    public static int text() {
        return currentText;
    }

    public static int textMuted() {
        return currentTextMuted;
    }

    public static int accent(int alpha) {
        return ColorUtil.applyAlpha(accent(), alpha);
    }

    public static int accent(float alpha) {
        return ColorUtil.applyAlpha(accent(), alpha);
    }

    public static int accentSoft(int alpha) {
        return ColorUtil.applyAlpha(accentSoft(), alpha);
    }

    public static int accentSoft(float alpha) {
        return ColorUtil.applyAlpha(accentSoft(), alpha);
    }

    public static int surface(int alpha) {
        return ColorUtil.applyAlpha(surface(), alpha);
    }

    public static int surface(float alpha) {
        return ColorUtil.applyAlpha(surface(), alpha);
    }

    public static int surfaceVariant(int alpha) {
        return ColorUtil.applyAlpha(surfaceVariant(), alpha);
    }

    public static int surfaceVariant(float alpha) {
        return ColorUtil.applyAlpha(surfaceVariant(), alpha);
    }

    public static int outline(int alpha) {
        return ColorUtil.applyAlpha(outline(), alpha);
    }

    public static int outline(float alpha) {
        return ColorUtil.applyAlpha(outline(), alpha);
    }

    public static int text(int alpha) {
        return ColorUtil.applyAlpha(text(), alpha);
    }

    public static int text(float alpha) {
        return ColorUtil.applyAlpha(text(), alpha);
    }

    public static int textMuted(int alpha) {
        return ColorUtil.applyAlpha(textMuted(), alpha);
    }

    public static int textMuted(float alpha) {
        return ColorUtil.applyAlpha(textMuted(), alpha);
    }

    public static int surfaceTinted(float alpha) {
        float mix = currentAccentMix;
        int s = surface();
        int a = accent();
        int r = mix(s, a, mix);
        return ColorUtil.applyAlpha(r, alpha);
    }

    public static int surfaceTinted(int alpha) {
        return surfaceTinted(alpha / 255f);
    }

    public static int surfaceVariantTinted(float alpha) {
        float mix = currentAccentMix;
        int s = surfaceVariant();
        int a = accent();
        int r = mix(s, a, mix);
        return ColorUtil.applyAlpha(r, alpha);
    }

    public static float cornerSize() {
        return currentCornerSize;
    }

    public static void shape(float x, float y, float width, float height, int color, float corner) {
        Render2D.rect(x, y, width, height, color, corner);
    }

    public static void shape(float x, float y, float width, float height, int color,
                             float topLeft, float topRight, float bottomRight, float bottomLeft) {
        Render2D.rect(x, y, width, height, color, topLeft, topRight, bottomRight, bottomLeft);
    }

    public static void shapeGradient(float x, float y, float width, float height, int[] colors, float corner) {
        Render2D.gradientRect(x, y, width, height, colors, corner);
    }

    public static void shapeGradient(float x, float y, float width, float height, int[] colors,
                                     float topLeft, float topRight, float bottomRight, float bottomLeft) {
        Render2D.gradientRect(x, y, width, height, colors, topLeft, topRight, bottomRight, bottomLeft);
    }

    private static void shapeGradient(float x, float y, float width, float height,
                                      int topLeft, int topRight, int bottomRight, int bottomLeft,
                                      float corner) {
        Render2D.gradientRect(x, y, width, height, topLeft, topRight, bottomRight, bottomLeft, corner);
    }

    private static void shapeGradient(float x, float y, float width, float height,
                                      int topLeft, int topRight, int bottomRight, int bottomLeft,
                                      float radiusTopLeft, float radiusTopRight,
                                      float radiusBottomRight, float radiusBottomLeft) {
        Render2D.gradientRect(x, y, width, height, topLeft, topRight, bottomRight, bottomLeft,
                radiusTopLeft, radiusTopRight, radiusBottomRight, radiusBottomLeft);
    }

    public static void shapeOutline(float x, float y, float width, float height, float thickness, int color, float corner) {
        Render2D.outline(x, y, width, height, thickness, color, corner);
    }

    public static void shapeOutline(float x, float y, float width, float height, float thickness, int color,
                                    float topLeft, float topRight, float bottomRight, float bottomLeft) {
        Render2D.outline(x, y, width, height, thickness, color, topLeft, topRight, bottomRight, bottomLeft);
    }

    private static float luma(int color) {
        return (0.2126f * ((color >> 16) & 0xFF) + 0.7152f * ((color >> 8) & 0xFF) + 0.0722f * (color & 0xFF)) / 255f;
    }

    private static int mix(int a, int b, float t) {        int aa = (a >> 24) & 0xFF;
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int ba = (b >> 24) & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int rA = (int) (aa + (ba - aa) * t);
        int rR = (int) (ar + (br - ar) * t);
        int rG = (int) (ag + (bg - ag) * t);
        int rB = (int) (ab + (bb - ab) * t);
        return (rA << 24) | (rR << 16) | (rG << 8) | rB;
    }

    public static int withAlpha(int color, int alpha) {
        return ColorUtil.applyAlpha(color, alpha);
    }

    public static int withAlpha(int color, float alpha) {
        return ColorUtil.applyAlpha(color, alpha);
    }

    public static void panel(float x, float y, float w, float h, int alpha) {
        panel(x, y, w, h, alpha, cornerSize());
    }

    public static void panel(float x, float y, float w, float h, int alpha, float radius) {
        int a = clamp(alpha);
        if (a <= 0 || w <= 0 || h <= 0) return;

        boolean light = luma(surface()) > 0.5f;
        int shade = light ? 0xFF000000 : 0xFFFFFFFF;
        float shadeMix = light ? 0.035f : 0.07f;
        if (Render2D.isBlurEnabled()) {
            Render2D.blur(x, y, w, h, 12f, radius,
                    ColorUtil.applyAlpha(0xFFFFFFFF, Math.min(255, (int) (a * 0.97f))));
            int top = mix(surface(), mix(surfaceVariant(), shade, shadeMix), 0.5f);
            int bottom = mix(surface(), 0xFF000000, light ? 0.06f : 0.3f);
            shapeGradient(x, y, w, h,
                    ColorUtil.applyAlpha(top, (int) (a * 0.6f)),
                    ColorUtil.applyAlpha(top, (int) (a * 0.6f)),
                    ColorUtil.applyAlpha(bottom, (int) (a * 0.82f)),
                    ColorUtil.applyAlpha(bottom, (int) (a * 0.82f)),
                    radius);
        } else {
            int top = mix(surface(), mix(surfaceVariant(), shade, shadeMix), 0.62f);
            int bottom = mix(surface(), 0xFF000000, light ? 0.05f : 0.26f);
            shapeGradient(x, y, w, h,
                    ColorUtil.applyAlpha(top, a), ColorUtil.applyAlpha(top, a),
                    ColorUtil.applyAlpha(bottom, a), ColorUtil.applyAlpha(bottom, a),
                    radius);
        }

        float inset = Math.max(0.6f, radius * 0.85f);
        if (w > inset * 2f) {
            shape(x + inset, y + 0.45f, w - inset * 2f, 0.55f,
                    ColorUtil.applyAlpha(0xFFFFFFFF, (int) (a * (light ? 0.5f : 0.1f))), 0.3f);
        }
        shapeOutline(x, y, w, h, 0.5f, outline((int) (a * (light ? 0.4f : 0.24f))), radius);
    }

    public static void panelSolid(float x, float y, float w, float h, int alpha, float radius) {
        int a = clamp(alpha);
        if (a <= 0 || w <= 0 || h <= 0) return;

        int top = mix(surfaceVariant(), 0xFFFFFFFF, 0.07f);
        int bottom = surfaceVariant();
        shapeGradient(x, y, w, h,
                ColorUtil.applyAlpha(top, (int) (a * 0.92f)),
                ColorUtil.applyAlpha(top, (int) (a * 0.92f)),
                ColorUtil.applyAlpha(bottom, (int) (a * 0.7f)),
                ColorUtil.applyAlpha(bottom, (int) (a * 0.7f)),
                radius);
        shapeOutline(x, y, w, h, 0.5f, outline((int) (a * 0.2f)), radius);
    }

    public static int[] accentGradient(int alpha) {
        int a = clamp(alpha);
        return new int[]{
                ColorUtil.applyAlpha(accent(), a),
                ColorUtil.applyAlpha(accentSoft(), a),
                ColorUtil.applyAlpha(accentSoft(), a),
                ColorUtil.applyAlpha(accent(), a)
        };
    }

    public static void accentBar(float x, float y, float w, float h, int alpha, float radius) {
        int primary = ColorUtil.applyAlpha(accent(), clamp(alpha));
        int secondary = ColorUtil.applyAlpha(accentSoft(), clamp(alpha));
        shapeGradient(x, y, w, h, primary, secondary, secondary, primary, radius);
        if (w >= 3) {
            shape(x, y, w, Math.max(0.6f, h * 0.35f),
                    ColorUtil.applyAlpha(0xFFFFFFFF, (int) (alpha * 0.12f)), radius, radius, 0, 0);
        }
    }

    public static void badge(float x, float y, float w, float h, int alpha) {
        int a = clamp(alpha);
        shape(x, y, w, h, ColorUtil.applyAlpha(accent(), (int) (a * 0.18f)), Math.min(h * 0.5f, 3f));
        shapeOutline(x, y, w, h, 0.4f, ColorUtil.applyAlpha(accent(), (int) (a * 0.35f)), Math.min(h * 0.5f, 3f));
    }

    public static void divider(float x, float y, float w, float h, int alpha) {
        shape(x, y, w, h, outline(clamp((int) (alpha * 0.55f))), 0f);
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }
}
