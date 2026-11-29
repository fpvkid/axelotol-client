package axelotol.util.ui;

import net.minecraft.util.Identifier;
import axelotol.util.config.impl.client.ClientConfig;
import axelotol.util.lang.LangDict;
import axelotol.util.render.Render2D;
import axelotol.util.render.font.Font;
import axelotol.util.render.font.Fonts;
import axelotol.util.render.icon.Icon;
import axelotol.util.render.shader.Scissor;

import java.util.ArrayList;
import java.util.List;

public final class Ui {

    public static final Font FONT = Fonts.REGULAR;
    public static final Font TITLE_FONT = Fonts.MEDIUM;
    public static final Font BOLD_FONT = Fonts.BOLD;

    public static final float R_SM = 2f;
    public static final float R = 3f;
    public static final float R_LG = 4f;
    public static final float R_XL = 6f;

    public static final float PAD_SM = 2f;
    public static final float PAD = 4f;
    public static final float PAD_LG = 6f;

    public static final float GAP_XS = 1f;
    public static final float GAP_SM = 2f;
    public static final float GAP = 3f;

    public static final float T_MICRO = 5.5f;
    public static final float T_META = 6f;
    public static final float T_SM = 6.5f;
    public static final float T = 7f;
    public static final float T_LG = 8f;

    public static final float ROW_SM = 10f;
    public static final float ROW = 12f;

    public static final float ICON_SM = 7f;
    public static final float ICON = 8f;
    public static final float ICON_LG = 12f;

    private static final String ELLIPSIS = "…";
    private static final float HAIRLINE = 0.5f;
    private static final int[] NINE = new int[9];

    private Ui() {}

    public static boolean motion() {
        return !ClientConfig.getInstance().isReducedMotion();
    }

    public static float size(float value) {
        float gs = Render2D.getFixedGuiScale();
        float snapped = gs > 0f ? Math.round(value * gs) / gs : value;
        return Math.max(T_MICRO, snapped);
    }

    public static float snap(float value) {
        float gs = Render2D.getFixedGuiScale();
        return gs > 0f ? Math.round(value * gs) / gs : value;
    }

    private static int fade(int alpha, float factor) {
        int value = (int) (alpha * factor);
        return value < 0 ? 0 : Math.min(value, 255);
    }

    public static void clipStart(float x, float y, float w, float h) {
        Scissor.enable(x, y, Math.max(0f, w), Math.max(0f, h), Render2D.getFixedGuiScale());
    }

    public static void clipEnd() {
        Scissor.disable();
    }

    public static void fill(float x, float y, float w, float h, float radius, int color) {
        if (w <= 0f || h <= 0f || (color >>> 24) == 0) return;
        Render2D.rect(x, y, w, h, color, radius);
    }

    public static void gradientV(float x, float y, float w, float h, float radius, int top, int bottom) {
        if (w <= 0f || h <= 0f) return;
        Render2D.gradientRect(x, y, w, h, top, top, bottom, bottom, radius);
    }

    public static void radial(float x, float y, float w, float h, float radius,
                              int center, int edge, float softness) {
        if (w <= 0f || h <= 0f) return;
        int mid = UiTheme.mix(edge, center, 0.45f);
        NINE[0] = edge;
        NINE[1] = mid;
        NINE[2] = edge;
        NINE[3] = mid;
        NINE[4] = center;
        NINE[5] = mid;
        NINE[6] = edge;
        NINE[7] = mid;
        NINE[8] = edge;
        Render2D.gradientRect9(x, y, w, h, NINE, radius, Math.max(0f, softness));
    }

    public static void hairline(float x, float y, float w, float h, float radius, int color) {
        if (w <= 0f || h <= 0f || (color >>> 24) == 0) return;
        Render2D.outline(x, y, w, h, HAIRLINE, color, radius);
    }

    public static void outline(float x, float y, float w, float h, float radius, float thickness, int color) {
        if (w <= 0f || h <= 0f || (color >>> 24) == 0) return;
        Render2D.outline(x, y, w, h, thickness, color, radius);
    }

    public static void softShadow(float x, float y, float w, float h, float radius, int alpha, float spread) {
        if (alpha <= 4 || w <= 0f || h <= 0f || !ClientConfig.getInstance().isShadows()) return;
        float blur = spread * 3f;
        int tone = UiTheme.shade(fade(alpha, UiTheme.isLight() ? 0.2f : 0.42f));
        Render2D.shadow(x, y + spread * 1.3f, w, h, tone, radius, blur);
    }

    public static void shadow(float x, float y, float w, float h, float radius, int alpha) {
        softShadow(x, y, w, h, radius, alpha, 2f);
    }

    public static void sheen(float x, float y, float w, float h, float radius, int alpha) {
        if (alpha <= 2 || w <= 0f || h <= 1f) return;
        hairline(x, y, w, h, radius, UiTheme.lineSoft(alpha));
    }

    public static void glass(float x, float y, float w, float h, float radius, int alpha) {
        if (alpha <= 0 || w <= 0f || h <= 0f) return;
        if (Render2D.isBlurEnabled() && ClientConfig.getInstance().isGuiBlur()) {
            Render2D.blur(x, y, w, h, 24f, radius, UiTheme.sheen(alpha));
            fill(x, y, w, h, radius, UiTheme.bg(fade(alpha, 0.93f)));
        } else {
            fill(x, y, w, h, radius, UiTheme.bg(alpha));
        }
        fill(x, y, w, h, radius, UiTheme.sink(fade(alpha, 0.22f)));
        outline(x, y, w, h, radius, 0.85f, UiTheme.mix(UiTheme.lineSoft(alpha), UiTheme.accent(fade(alpha, 0.55f)), 0.42f));
    }

    public static void plate(float x, float y, float w, float h, float radius, int alpha) {
        if (alpha <= 0 || w <= 0f || h <= 0f) return;
        fill(x, y, w, h, radius, UiTheme.raised(fade(alpha, 0.97f)));
        sheen(x, y, w, h, radius, alpha);
    }

    public static void card(float x, float y, float w, float h, float radius, int alpha) {
        if (alpha <= 0 || w <= 0f || h <= 0f) return;
        fill(x, y, w, h, radius, UiTheme.lift(fade(alpha, UiTheme.isLight() ? 0.035f : 0.045f)));
        hairline(x, y, w, h, radius, UiTheme.lift(fade(alpha, 0.05f)));
    }

    public static void surface(float x, float y, float w, float h, float radius, int alpha, float level) {
        if (alpha <= 0 || w <= 0f || h <= 0f) return;
        float lift = Ease.clamp01(level);
        fill(x, y, w, h, radius, UiTheme.alpha(UiTheme.mix(UiTheme.raised(255), UiTheme.raisedHi(255), lift),
                fade(alpha, 0.55f + 0.45f * lift)));
    }

    public static void inset(float x, float y, float w, float h, float radius, int alpha) {
        if (alpha <= 0 || w <= 0f || h <= 0f) return;
        fill(x, y, w, h, radius, UiTheme.inset(fade(alpha, 0.9f)));
    }

    public static void sunken(float x, float y, float w, float h, float radius, int alpha) {
        if (alpha <= 0 || w <= 0f || h <= 0f) return;
        fill(x, y, w, h, radius, UiTheme.insetDeep(fade(alpha, 0.8f)));
    }

    public static void row(float x, float y, float w, float h, float radius, int alpha,
                           float hovered, float selected) {
        float pick = Ease.clamp01(selected);
        float lift = Ease.clamp01(hovered) * (1f - pick);
        if (lift > 0.01f) fill(x, y, w, h, radius, UiTheme.lift(fade(alpha, 0.045f * lift)));
        if (pick <= 0.01f) return;
        fill(x, y, w, h, radius, UiTheme.lift(fade(alpha, 0.06f * pick)));
        hairline(x, y, w, h, radius, UiTheme.lineSoft(fade(alpha, pick)));
    }

    public static void hover(float x, float y, float w, float h, float radius, int alpha, float amount) {
        float t = Ease.clamp01(amount);
        if (t <= 0.01f) return;
        fill(x, y, w, h, radius, UiTheme.lift(fade(alpha, 0.05f * t)));
        hairline(x, y, w, h, radius, UiTheme.lift(fade(alpha, 0.04f * t)));
    }

    public static void selection(float x, float y, float w, float h, float radius, int alpha) {
        if (alpha <= 0 || w <= 0f || h <= 0f) return;
        fill(x, y, w, h, radius, UiTheme.raisedHi(alpha));
        fill(x, y, w, h, radius, UiTheme.accentWash(alpha, 0.06f));
    }

    public static void nav(float x, float y, float w, float h, float radius, int alpha) {
        fill(x, y, w, h, radius, UiTheme.lift(fade(alpha, UiTheme.isLight() ? 0.1f : 0.075f)));
    }

    public static void activeFill(float x, float y, float w, float h, float radius, int alpha) {
        if (alpha <= 0 || w <= 0f || h <= 0f) return;
        fill(x, y, w, h, radius, UiTheme.accent(alpha));
        sheen(x, y, w, h, radius, alpha);
    }

    public static void glow(float x, float y, float w, float h, float radius, int color, float strength) {
        softShadow(x, y, w, h, radius, fade(color >>> 24, Ease.clamp01(strength)), 2f);
    }

    public static void chip(float x, float y, float w, float h, float radius, int alpha, float accentAmount) {
        if (alpha <= 2 || w <= 0f || h <= 0f) return;
        float t = Ease.clamp01(accentAmount);
        fill(x, y, w, h, radius, UiTheme.sink(fade(alpha, 0.35f)));
        hairline(x, y, w, h, radius, UiTheme.mix(UiTheme.textGhost(alpha), UiTheme.accent(alpha), t * 0.75f));
        if (t > 0.01f) fill(x, y, w, h, radius, UiTheme.accentWash(fade(alpha, t), 0.24f));
    }

    public static void field(float x, float y, float w, float h, float radius, int alpha,
                             float focus, boolean hovered) {
        if (alpha <= 2 || w <= 0f || h <= 0f) return;
        float t = Ease.clamp01(focus);
        fill(x, y, w, h, radius, UiTheme.sink(fade(alpha, 0.22f)));
        if (hovered || t > 0.01f) fill(x, y, w, h, radius, UiTheme.lift(fade(alpha, 0.03f + 0.03f * t)));
        hairline(x, y, w, h, radius, UiTheme.lineSoft(fade(alpha, 0.5f + 0.5f * t)));
        if (t > 0.01f) outline(x, y, w, h, radius, 0.75f, UiTheme.accent(fade(alpha, 0.7f * t)));
    }

    public static void caret(float x, float rowY, float rowHeight, float textSize, int alpha) {
        float h = textHeight(textSize) * 0.86f;
        Render2D.rect(x, rowY + (rowHeight - h) * 0.5f, 0.7f, h, UiTheme.accent(fade(alpha, 0.95f)), 0.35f);
    }

    public static void divider(float x, float y, float w, int alpha) {
        if (w <= 0f) return;
        fill(x, snap(y), w, 0.5f, 0f, UiTheme.lift(fade(alpha, 0.07f)));
    }

    public static void checkBox(float x, float y, float size, float amount, int alpha) {
        float t = Ease.clamp01(amount);
        float radius = Math.min(R_SM, size * 0.3f);
        fill(x, y, size, size, radius, UiTheme.mix(UiTheme.raisedHi(alpha), UiTheme.accent(alpha), t));
        hairline(x, y, size, size, radius, UiTheme.textFaint(fade(alpha, 0.65f * (1f - t))));
        if (t > 0.3f) {
            Icon.CHECK.drawInBox(x, y, size, size, size * 0.72f, UiTheme.onAccent(fade(alpha, (t - 0.3f) / 0.7f)));
        }
    }

    public static void toggle(float x, float y, float w, float h, float amount, int alpha) {
        float t = Ease.clamp01(amount);
        float radius = h * 0.5f;
        fill(x, y, w, h, radius, UiTheme.mix(UiTheme.lift(fade(alpha, 0.05f)), UiTheme.accent(alpha), t));
        hairline(x, y, w, h, radius, UiTheme.textDim(fade(alpha, 0.8f * (1f - t))));
        float inset = Math.max(1.2f, h * 0.19f);
        float knob = h - inset * 2f;
        float knobX = x + inset + (w - inset * 2f - knob) * t;
        fill(knobX, y + inset, knob, knob, knob * 0.5f, UiTheme.mix(UiTheme.textDim(alpha), UiTheme.onAccent(alpha), t));
    }

    public static void sliderTrack(float x, float y, float w, float h, float progress, int alpha) {
        float radius = h * 0.5f;
        fill(x, y, w, h, radius, UiTheme.sink(fade(alpha, 0.45f)));
        float filled = Math.max(0f, Math.min(w, w * Ease.clamp01(progress)));
        if (filled > 0.4f) fill(x, y, Math.max(h, filled), h, radius, UiTheme.accentLift(alpha));
    }

    public static void sliderKnob(float centerX, float centerY, float diameter, int alpha, float lift) {
        float size = diameter;
        float half = size * 0.5f;
        Render2D.shadow(centerX - half, centerY - half + 0.4f, size, size, UiTheme.accent(fade(alpha, 0.45f)), half, 1.8f);
        Render2D.rect(centerX - half, centerY - half, size, size, UiTheme.accentLift(alpha), half);
    }

    public static void progressBar(float x, float y, float w, float h, float progress, int alpha) {
        sliderTrack(x, y, w, h, progress, alpha);
    }

    public static void meter(float x, float y, float w, float h, float progress, int color, int alpha) {
        if (w <= 0f || h <= 0f || alpha <= 1) return;
        float radius = h * 0.5f;
        fill(x, y, w, h, radius, UiTheme.lift(fade(alpha, UiTheme.isLight() ? 0.12f : 0.09f)));
        float filled = Math.min(w, w * Ease.clamp01(progress));
        if (filled > 0.4f) fill(x, y, Math.max(h, filled), h, radius, UiTheme.alpha(color, alpha));
    }

    public static void ghostMeter(float x, float y, float w, float h, float progress, float ghost,
                                  int color, int alpha) {
        if (w <= 0f || h <= 0f || alpha <= 1) return;
        float radius = h * 0.5f;
        fill(x, y, w, h, radius, UiTheme.lift(fade(alpha, UiTheme.isLight() ? 0.12f : 0.09f)));
        float live = Ease.clamp01(progress);
        float trail = Ease.clamp01(ghost);
        if (trail > live + 0.003f) {
            Render2D.rect(x, y, Math.max(h, w * trail), h, UiTheme.alpha(UiTheme.mix(color, 0xFFFFFFFF, 0.55f),
                    fade(alpha, 0.5f)), radius);
        }
        if (w * live > 0.4f) fill(x, y, Math.max(h, w * live), h, radius, UiTheme.alpha(color, alpha));
    }

    public static void scrollbar(float right, float top, float viewportHeight,
                                 float contentHeight, float offset, float width, int alpha) {
        if (contentHeight <= viewportHeight + 0.5f || alpha <= 2) return;
        float ratio = viewportHeight / contentHeight;
        float thumbHeight = Math.max(viewportHeight * 0.1f, viewportHeight * ratio);
        float maxOffset = Math.max(0.0001f, contentHeight - viewportHeight);
        float travel = viewportHeight - thumbHeight;
        float thumbY = top + travel * Ease.clamp01(offset / maxOffset);
        Render2D.rect(right - width, thumbY, width, thumbHeight, UiTheme.textGhost(fade(alpha, 0.55f)), width * 0.5f);
    }

    public static void dot(float centerX, float centerY, float diameter, int color) {
        float half = diameter * 0.5f;
        Render2D.rect(centerX - half, centerY - half, diameter, diameter, color, half);
    }

    public static void statusDot(float centerX, float centerY, float diameter, int color,
                                 int alpha, float pulse) {
        dot(centerX, centerY, diameter, UiTheme.alpha(color, alpha));
    }

    public static void keycap(float x, float y, float w, float h, float radius, float pressed, int alpha) {
        if (alpha <= 1 || w <= 0f || h <= 0f) return;
        float t = Ease.clamp01(pressed);
        int active = UiTheme.isLight() ? UiTheme.accent(alpha) : UiTheme.sheen(fade(alpha, 0.92f));
        fill(x, y, w, h, radius, UiTheme.mix(UiTheme.raisedHi(fade(alpha, 0.76f)), active, t));
        sheen(x, y, w, h, radius, alpha);
    }

    public static void head(Identifier skin, float x, float y, float size, float radius, int alpha) {
        if (skin == null) return;
        int tint = UiTheme.sheen(alpha);
        Render2D.texture(skin, x, y, size, size, 8f / 64f, 8f / 64f, 16f / 64f, 16f / 64f,
                tint, 1f, radius);
        float hat = size * 1.08f;
        float offset = (hat - size) * 0.5f;
        Render2D.texture(skin, x - offset, y - offset, hat, hat,
                40f / 64f, 8f / 64f, 48f / 64f, 16f / 64f, tint, 1f, radius);
    }

    public static float head(float x, float y, float w, float h, float scale,
                             Icon glyph, String title, String trailing, int alpha) {
        float pad = (PAD + 1f) * scale;
        float cursor = x + pad;
        if (glyph != null) {
            float size = ICON_SM * scale;
            glyph.drawInRow(cursor, y, h, size, UiTheme.iconOn(alpha));
            cursor += size + GAP * scale;
        }
        float reserve = 0f;
        if (trailing != null && !trailing.isEmpty()) {
            float badge = T_MICRO * scale;
            reserve = titleWidth(trailing, badge) + PAD * scale;
            titleRightRow(trailing, x + w - pad, y, h, badge, UiTheme.textGhost(alpha));
        }
        float size = T_SM * scale;
        titleRow(clipTitle(title, w - (cursor - x) - pad - reserve, size), cursor, y, h, size, UiTheme.text(alpha));
        return h;
    }

    public static float headWidth(float scale, Icon glyph, String title, String trailing) {
        float w = (PAD + 1f) * scale * 2f;
        if (glyph != null) w += ICON_SM * scale + GAP * scale;
        w += titleWidth(title, T_SM * scale);
        if (trailing != null && !trailing.isEmpty()) w += PAD * scale + titleWidth(trailing, T_MICRO * scale);
        return w;
    }

    private static String tr(String value) {
        return LangDict.tr(value);
    }

    public static float textWidth(String value, float size) {
        String tr = tr(value);
        return tr == null || tr.isEmpty() ? 0f : FONT.getWidth(tr, size(size));
    }

    public static float textHeight(float size) {
        return FONT.getHeight(size(size));
    }

    public static void text(String value, float x, float y, float size, int color) {
        String tr = tr(value);
        if (tr == null || tr.isEmpty() || (color >>> 24) == 0) return;
        FONT.draw(tr, x, y, size(size), color);
    }

    public static void textRow(String value, float x, float rowY, float rowHeight, float size, int color) {
        text(value, x, rowY + (rowHeight - textHeight(size)) * 0.5f, size, color);
    }

    public static void textCentered(String value, float centerX, float y, float size, int color) {
        text(value, centerX - textWidth(value, size) * 0.5f, y, size, color);
    }

    public static void textCenteredRow(String value, float x, float rowY, float w, float rowHeight,
                                       float size, int color) {
        textRow(value, x + (w - textWidth(value, size)) * 0.5f, rowY, rowHeight, size, color);
    }

    public static void textRight(String value, float right, float y, float size, int color) {
        text(value, right - textWidth(value, size), y, size, color);
    }

    public static void textRightRow(String value, float right, float rowY, float rowHeight,
                                    float size, int color) {
        textRow(value, right - textWidth(value, size), rowY, rowHeight, size, color);
    }

    public static String clip(String value, float maxWidth, float size) {
        String tr = tr(value);
        if (tr == null || tr.isEmpty() || maxWidth <= 0f) return "";
        return FONT.clip(tr, maxWidth, size(size), ELLIPSIS);
    }

    public static List<String> wrap(String value, float maxWidth, float size, int limit) {
        String text = tr(value);
        if (text == null || text.isBlank() || maxWidth <= 0f || limit <= 0) return List.of();
        float fontSize = size(size);
        if (FONT.getWidth(ELLIPSIS, fontSize) > maxWidth) return List.of();
        String rest = text.strip().replace("\r\n", "\n").replace('\r', '\n').replace('\t', ' ');
        List<String> lines = new ArrayList<>();
        while (!rest.isEmpty()) {
            if (lines.size() == limit - 1) {
                lines.add(FONT.clip(rest.replace('\n', ' '), maxWidth, fontSize, ELLIPSIS));
                break;
            }
            int newline = rest.indexOf('\n');
            String part = newline < 0 ? rest : rest.substring(0, newline);
            String fit = FONT.clip(part, maxWidth, fontSize, "");
            int end = fit.length();
            if (end < part.length()) {
                if (end == 0) {
                    lines.add(FONT.clip(rest.replace('\n', ' '), maxWidth, fontSize, ELLIPSIS));
                    break;
                }
                int space = fit.lastIndexOf(' ');
                if (!Character.isWhitespace(part.charAt(end)) && space > 0) end = space;
                lines.add(part.substring(0, end).stripTrailing());
                rest = rest.substring(end).stripLeading();
            } else {
                lines.add(part.stripTrailing());
                rest = newline < 0 ? "" : rest.substring(newline + 1).stripLeading();
            }
        }
        return lines;
    }

    public static void textClipRow(String value, float x, float rowY, float rowHeight,
                                   float maxWidth, float size, int color) {
        textRow(clip(value, maxWidth, size), x, rowY, rowHeight, size, color);
    }

    public static float titleWidth(String value, float size) {
        String tr = tr(value);
        return tr == null || tr.isEmpty() ? 0f : TITLE_FONT.getWidth(tr, size(size));
    }

    public static float titleHeight(float size) {
        return TITLE_FONT.getHeight(size(size));
    }

    public static void title(String value, float x, float y, float size, int color) {
        String tr = tr(value);
        if (tr == null || tr.isEmpty() || (color >>> 24) == 0) return;
        TITLE_FONT.draw(tr, x, y, size(size), color);
    }

    public static void titleRow(String value, float x, float rowY, float rowHeight, float size, int color) {
        title(value, x, rowY + (rowHeight - titleHeight(size)) * 0.5f, size, color);
    }

    public static void titleCentered(String value, float centerX, float y, float size, int color) {
        title(value, centerX - titleWidth(value, size) * 0.5f, y, size, color);
    }

    public static void titleCenteredRow(String value, float x, float rowY, float w, float rowHeight,
                                        float size, int color) {
        titleRow(value, x + (w - titleWidth(value, size)) * 0.5f, rowY, rowHeight, size, color);
    }

    public static void titleRightRow(String value, float right, float rowY, float rowHeight,
                                     float size, int color) {
        titleRow(value, right - titleWidth(value, size), rowY, rowHeight, size, color);
    }

    public static String clipTitle(String value, float maxWidth, float size) {
        String tr = tr(value);
        if (tr == null || tr.isEmpty() || maxWidth <= 0f) return "";
        return TITLE_FONT.clip(tr, maxWidth, size(size), ELLIPSIS);
    }

    public static void titleClipRow(String value, float x, float rowY, float rowHeight,
                                    float maxWidth, float size, int color) {
        titleRow(clipTitle(value, maxWidth, size), x, rowY, rowHeight, size, color);
    }

    public static float boldWidth(String value, float size) {
        String tr = tr(value);
        return tr == null || tr.isEmpty() ? 0f : BOLD_FONT.getWidth(tr, size(size));
    }

    public static void boldRow(String value, float x, float rowY, float rowHeight, float size, int color) {
        String tr = tr(value);
        if (tr == null || tr.isEmpty() || (color >>> 24) == 0) return;
        BOLD_FONT.draw(tr, x, rowY + (rowHeight - BOLD_FONT.getHeight(size(size))) * 0.5f, size(size), color);
    }

    public static void boldClipRow(String value, float x, float rowY, float rowHeight,
                                   float maxWidth, float size, int color) {
        String tr = tr(value);
        if (tr == null || tr.isEmpty() || maxWidth <= 0f) return;
        boldRow(BOLD_FONT.clip(tr, maxWidth, size(size), ELLIPSIS), x, rowY, rowHeight, size, color);
    }

    public static void boldCentered(String value, float centerX, float y, float size, int color) {
        String tr = tr(value);
        if (tr == null || tr.isEmpty() || (color >>> 24) == 0) return;
        BOLD_FONT.draw(tr, centerX - BOLD_FONT.getWidth(tr, size(size)) * 0.5f, y, size(size), color);
    }

    public static void boldCenteredRow(String value, float x, float rowY, float w, float rowHeight,
                                       float size, int color) {
        boldRow(value, x + (w - boldWidth(value, size)) * 0.5f, rowY, rowHeight, size, color);
    }

    public static float capsWidth(String value, float size) {
        return titleWidth(value, size);
    }

    public static void caps(String value, float x, float rowY, float rowHeight, float size, int color) {
        titleRow(value, x, rowY, rowHeight, size, color);
    }

    public static float iconLabel(Icon icon, String label, float x, float rowY, float rowHeight,
                                  float iconSize, float textSize, float gap,
                                  int iconColor, int textColor) {
        float cursor = x;
        if (icon != null) {
            icon.drawInRow(cursor, rowY, rowHeight, iconSize, iconColor);
            cursor += iconSize + gap;
        }
        if (label != null && !label.isEmpty()) {
            textRow(label, cursor, rowY, rowHeight, textSize, textColor);
            cursor += textWidth(label, textSize);
        }
        return cursor - x;
    }

    public static float iconLabelWidth(Icon icon, String label, float iconSize, float textSize, float gap) {
        float width = 0f;
        if (icon != null) width += iconSize + gap;
        if (label != null && !label.isEmpty()) width += textWidth(label, textSize);
        return width;
    }

    public static boolean hit(float mouseX, float mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }
}
