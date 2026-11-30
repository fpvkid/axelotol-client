package axelotol.screens.hud;

import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import axelotol.util.config.impl.client.ClientConfig;
import axelotol.util.lang.LangDict;
import axelotol.util.render.Render2D;
import axelotol.util.render.font.Font;
import axelotol.util.render.font.Fonts;
import axelotol.util.render.icon.Icon;
import axelotol.util.render.shader.Scissor;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.Optional;

public final class HudKit {

    private static final Font FONT = Fonts.REGULAR;
    private static final Font MEDIUM = Fonts.MEDIUM;
    private static final Optional<Boolean> STOP = Optional.of(Boolean.TRUE);
    private static final String[] PERCENT = new String[101];
    private static Text lastRaw;
    private static Text lastClean;

    static {
        for (int i = 0; i <= 100; i++) PERCENT[i] = i + "%";
    }

    public static final float PAD = Ui.PAD;
    public static final float PAD_SM = Ui.PAD_SM;
    public static final float PAD_LG = Ui.PAD_LG;
    public static final float GAP = Ui.GAP;
    public static final float GAP_SM = Ui.GAP_SM;
    public static final float GAP_XS = Ui.GAP_XS;

    public static final float HEAD = 13f;
    public static final float ROW = Ui.ROW;
    public static final float ROW_SM = 10f;
    public static final float BAR = Ui.ROW;
    public static final float BADGE_H = Ui.ROW_SM;

    public static final float R = 5f;
    public static final float R_SM = 3f;
    public static final float R_LG = Ui.R_LG;

    public static final float LABEL = Ui.T_MICRO;
    public static final float META = Ui.T_META;
    public static final float TEXT = Ui.T_SM;

    public static final float ICON = Ui.ICON;
    public static final float ICON_SM = Ui.ICON_SM;

    public static final float MOVE = 18f;
    public static final float FADE = 13f;

    private HudKit() {}

    public static int fade(int alpha, float factor) {
        int value = (int) (alpha * factor);
        return value < 0 ? 0 : Math.min(value, 255);
    }

    public static float w(String value, float size) {
        String tr = LangDict.tr(value);
        return tr == null || tr.isEmpty() ? 0f : FONT.getWidth(tr, Ui.size(size));
    }

    public static float w(Text value, float size) {
        return value == null ? 0f : FONT.getWidth(clean(value), Ui.size(size));
    }

    public static float mw(String value, float size) {
        String tr = LangDict.tr(value);
        return tr == null || tr.isEmpty() ? 0f : MEDIUM.getWidth(tr, Ui.size(size));
    }

    public static float lineH(float size) {
        return FONT.getHeight(Ui.size(size));
    }

    public static float baseline(float boxY, float boxH, float size) {
        return boxY + (boxH - lineH(size)) * 0.5f;
    }

    public static float stagger(int index, float progress) {
        float offset = Math.min(0.3f, index * 0.022f);
        return Ease.outCubic(Ease.clamp01((progress - offset) / Math.max(0.2f, 1f - offset)));
    }

    public static void text(String value, float x, float y, float size, int color) {
        draw(FONT, value, x, y, size, color);
    }

    public static void text(Text value, float x, float y, float size, int color) {
        if (value == null || (color >>> 24) == 0) return;
        FONT.draw(clean(value), x, y, Ui.size(size), color);
    }

    public static void row(String value, float x, float boxY, float boxH, float size, int color) {
        draw(FONT, value, x, baseline(boxY, boxH, size), size, color);
    }

    public static void row(Text value, float x, float boxY, float boxH, float size, int color) {
        text(value, x, baseline(boxY, boxH, size), size, color);
    }

    public static void rightRow(String value, float right, float boxY, float boxH, float size, int color) {
        draw(FONT, value, right - w(value, size), baseline(boxY, boxH, size), size, color);
    }

    public static void centerRow(String value, float x, float w, float boxY, float boxH, float size, int color) {
        draw(FONT, value, x + (w - w(value, size)) * 0.5f, baseline(boxY, boxH, size), size, color);
    }

    public static void valueRow(String value, float x, float boxY, float boxH, float size, int color) {
        draw(MEDIUM, value, x, baseline(boxY, boxH, size), size, color);
    }

    public static void valueRight(String value, float right, float boxY, float boxH, float size, int color) {
        draw(MEDIUM, value, right - mw(value, size), baseline(boxY, boxH, size), size, color);
    }

    public static void caps(String value, float x, float boxY, float boxH, int alpha) {
        Ui.caps(LangDict.tr(value), x, boxY, boxH, LABEL, UiTheme.textGhost(fade(alpha, 0.95f)));
    }

    public static float capsWidth(String value) {
        return Ui.capsWidth(LangDict.tr(value), LABEL);
    }

    private static void draw(Font font, String value, float x, float y, float size, int color) {
        String tr = LangDict.tr(value);
        if (tr == null || tr.isEmpty() || (color >>> 24) == 0) return;
        font.draw(tr, x, y, Ui.size(size), color);
    }

    public static String clip(String value, float maxWidth, float size) {
        String tr = LangDict.tr(value);
        if (tr == null || tr.isEmpty() || maxWidth <= 0f) return "";
        return FONT.clip(tr, maxWidth, Ui.size(size), "…");
    }

    public static String percent(float ratio) {
        int value = Math.round(ratio * 100f);
        if (value < 0) return "0%";
        return value <= 100 ? PERCENT[value] : value + "%";
    }

    public static Text cleanTextFont(Text text) {
        return clean(text);
    }

    private static Text clean(Text text) {
        if (text == null) return null;
        if (text == lastRaw) return lastClean;
        Text result = strip(text);
        lastRaw = text;
        lastClean = result;
        return result;
    }

    private static Text strip(Text text) {
        if (isClean(text)) return text;
        MutableText result = Text.empty();
        text.visit((style, asString) -> {
            if (asString != null && !asString.isEmpty()) {
                Style plain = style.withFont(Style.EMPTY.getFont());
                StringBuilder builder = new StringBuilder();
                for (int i = 0; i < asString.length(); ) {
                    int point = asString.codePointAt(i);
                    i += Character.charCount(point);
                    if (point >= 0xE000 && point <= 0xF8FF) continue;
                    if (point >= 0xA000 && point <= 0xAFFF) continue;
                    builder.appendCodePoint(point);
                }
                if (builder.length() > 0) {
                    result.append(Text.literal(builder.toString()).setStyle(plain));
                }
            }
            return Optional.empty();
        }, Style.EMPTY);
        return result.getString().trim().isEmpty() ? Text.literal(text.getString()) : result;
    }

    private static boolean isClean(Text text) {
        var defaultFont = Style.EMPTY.getFont();
        boolean[] clean = {true};
        text.visit((style, asString) -> {
            if (!java.util.Objects.equals(defaultFont, style.getFont())) {
                clean[0] = false;
                return STOP;
            }
            for (int i = 0; i < asString.length(); ) {
                int point = asString.codePointAt(i);
                i += Character.charCount(point);
                if ((point >= 0xE000 && point <= 0xF8FF) || (point >= 0xA000 && point <= 0xAFFF)) {
                    clean[0] = false;
                    return STOP;
                }
            }
            return Optional.empty();
        }, Style.EMPTY);
        return clean[0];
    }

    public static void plate(float x, float y, float w, float h, int alpha) {
        plate(x, y, w, h, alpha, R);
    }

    public static void plate(float x, float y, float w, float h, int alpha, float radius) {
        if (alpha <= 1 || w <= 0f || h <= 0f) return;
        Ui.softShadow(x, y, w, h, radius, fade(alpha, 0.25f), 1f);
        if (Render2D.isBlurEnabled() && ClientConfig.getInstance().isHudBlur()) {
            Render2D.blur(x, y, w, h, 18f, radius, UiTheme.sheen(alpha));
            Ui.fill(x, y, w, h, radius, UiTheme.bg(fade(alpha, 0.82f)));
            Ui.fill(x, y, w, h, radius, UiTheme.lift(fade(alpha, 0.02f)));
            Ui.sheen(x, y, w, h, radius, alpha);
            return;
        }
        Ui.plate(x, y, w, h, radius, alpha);
    }

    public static void chip(float x, float y, float w, float h, int alpha, float accent) {
        if (alpha <= 2 || w <= 0f || h <= 0f) return;
        Ui.chip(x, y, w, h, Math.min(R_SM, h * 0.5f), alpha, accent);
    }

    public static float listHeight(float bodyH) {
        return HEAD + (bodyH > 0.4f ? bodyH + PAD_SM * 1.5f : 0f);
    }

    public static Panel beginPanel(float x, float y, float w, float bodyH, Icon icon,
                                   String title, String trailing, int alpha) {
        float totalH = listHeight(bodyH);
        plate(x, y, w, totalH, alpha);
        head(x, y, w, icon, title, trailing, alpha);
        if (bodyH <= 0.4f) return new Panel(-1f);
        Ui.divider(x + PAD, y + HEAD - 0.5f, w - PAD * 2f, alpha);
        clipStart(x, y + HEAD, w, bodyH + PAD_SM * 1.5f);
        return new Panel(y + HEAD + PAD_SM * 0.5f);
    }

    public static final class Panel {
        public final float rowY;

        Panel(float rowY) {
            this.rowY = rowY;
        }

        public boolean hasBody() {
            return rowY >= 0f;
        }

        public void end() {
            clipEnd();
        }
    }

    public static float rowStep(float fade) {
        return ROW_SM * fade;
    }

    public static int rowAlpha(int alpha, float fade) {
        return fade(alpha, Ease.outCubic(fade));
    }

    public static void meter(float x, float y, float w, float h, float progress, int tone, int alpha) {
        Ui.meter(x, y, w, h, progress, tone, alpha);
    }

    public static void ghostMeter(float x, float y, float w, float h, float progress, float ghost,
                                  int tone, int alpha) {
        Ui.ghostMeter(x, y, w, h, progress, ghost, tone, alpha);
    }

    public static void keycap(float x, float y, float w, float h, float pressed, int alpha) {
        Ui.keycap(x, y, w, h, Ui.R_SM, pressed, alpha);
    }

    public static float head(float x, float y, float w, Icon icon, String title, String trailing,
                             int alpha) {
        float cursor = x + PAD;
        if (icon != null) {
            icon.drawInRow(x + w - PAD - ICON_SM, y, HEAD, ICON_SM, UiTheme.accent(alpha));
        }
        String tail = LangDict.tr(trailing);
        float reserve = icon == null ? 0f : ICON_SM + GAP;
        if (tail != null && !tail.isEmpty()) {
            float tw = HudKit.w(tail, LABEL);
            rightRow(tail, x + w - PAD - reserve, y, HEAD, LABEL, UiTheme.textFaint(alpha));
            reserve += tw + GAP;
        }
        Ui.titleClipRow(title, cursor, y, HEAD, x + w - PAD - reserve - cursor, TEXT, UiTheme.text(alpha));
        return HEAD;
    }

    public static float headWidth(Icon icon, String title, String trailing) {
        float w = PAD * 2f + Ui.titleWidth(title, TEXT);
        if (icon != null) w += ICON_SM + GAP;
        String tail = LangDict.tr(trailing);
        return tail == null || tail.isEmpty() ? w : w + HudKit.w(tail, LABEL) + GAP;
    }

    public static float capsule(float x, float y, Icon icon, String value, int alpha) {
        float total = capsuleWidth(icon, value);
        plate(x, y, total, BAR, alpha, BAR * 0.5f);
        float cursor = x + PAD_LG;
        if (icon != null) {
            icon.drawInRow(cursor, y, BAR, ICON_SM, UiTheme.iconOn(alpha));
            cursor += ICON_SM + GAP_SM;
        }
        row(value, cursor, y, BAR, META, UiTheme.textDim(alpha));
        return total;
    }

    public static float capsuleWidth(Icon icon, String value) {
        float total = PAD_LG * 2f + w(value, META);
        if (icon != null) total += ICON_SM + GAP_SM;
        return total;
    }

    public static void clipStart(float x, float y, float w, float h) {
        Scissor.enable(x, y, Math.max(0f, w), Math.max(0f, h), Render2D.getFixedGuiScale());
    }

    public static void clipEnd() {
        Scissor.disable();
    }

    public static boolean hit(float mouseX, float mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    public static final class Flow {
        private static final int CAP = 24;
        private static final int ICON_KIND = 0, TEXT_KIND = 1, VALUE_KIND = 2, GAP_KIND = 3, DOT_KIND = 4;

        private final int[] kind = new int[CAP];
        private final float[] width = new float[CAP];
        private final float[] size = new float[CAP];
        private final int[] color = new int[CAP];
        private final Object[] payload = new Object[CAP];

        private int count;
        private float x, y, h, total;
        private boolean rtl;
        private int alpha;

        public Flow begin(float x, float y, float h, boolean rtl, int alpha) {
            this.x = x;
            this.y = y;
            this.h = h;
            this.rtl = rtl;
            this.alpha = alpha;
            this.count = 0;
            this.total = 0f;
            return this;
        }

        public Flow at(float x, float y) {
            this.x = x;
            this.y = y;
            return this;
        }

        private Flow push(int type, float w, float size, int color, Object payload) {
            if (count >= CAP || w <= 0f) return this;
            this.kind[count] = type;
            this.width[count] = w;
            this.size[count] = size;
            this.color[count] = color;
            this.payload[count] = payload;
            count++;
            total += w;
            return this;
        }

        public Flow icon(Icon icon, float size, int color) {
            return icon == null ? this : push(ICON_KIND, size, size, color, icon);
        }

        public Flow text(String value, float size, int color) {
            return push(TEXT_KIND, w(value, size), size, color, value);
        }

        public Flow value(String value, float size, int color) {
            return push(VALUE_KIND, mw(value, size), size, color, value);
        }

        public Flow gap(float amount) {
            return push(GAP_KIND, amount, 0f, 0, null);
        }

        public Flow dot() {
            return push(DOT_KIND, GAP * 2f + 1.2f, 0f, 0, null);
        }

        public float width() {
            return total;
        }

        public float end() {
            float cursor = rtl ? x - total : x;
            for (int i = 0; i < count; i++) {
                switch (kind[i]) {
                    case ICON_KIND -> ((Icon) payload[i]).drawInRow(cursor, y, h, size[i], color[i]);
                    case TEXT_KIND -> row((String) payload[i], cursor, y, h, size[i], color[i]);
                    case VALUE_KIND -> valueRow((String) payload[i], cursor, y, h, size[i], color[i]);
                    case DOT_KIND -> Ui.dot(cursor + width[i] * 0.5f, y + h * 0.5f, 1.2f,
                            UiTheme.textGhost(fade(alpha, 0.7f)));
                    default -> {
                    }
                }
                cursor += width[i];
            }
            return total;
        }
    }
}
