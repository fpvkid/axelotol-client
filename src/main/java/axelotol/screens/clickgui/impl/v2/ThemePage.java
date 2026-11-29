package axelotol.screens.clickgui.impl.v2;

import axelotol.modules.impl.render.Hud;
import axelotol.util.lang.Lang;
import axelotol.util.render.icon.Icon;
import axelotol.util.theme.ThemePresets;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.List;

public final class ThemePage {

    private static final List<List<Integer>> GROUPS = groups();

    private final Zones zones = new Zones();

    private static List<List<Integer>> groups() {
        List<Integer> dark = new ArrayList<>();
        List<Integer> light = new ArrayList<>();
        String[] names = ThemePresets.names();
        for (int i = 0; i < names.length; i++) {
            ThemePresets.Preset preset = ThemePresets.get(names[i]);
            if (preset != null) (preset.isLight() ? light : dark).add(i);
        }
        return List.of(dark, light);
    }

    public float render(float x, float y, float w, float h, float scroll, float mx, float my,
                        float reveal, int alpha, float delta, GuiLayout g) {
        Zones.Zone hovered = zones.at(mx, my);
        zones.begin(y, y + h);
        String[] names = ThemePresets.names();
        Hud hud = Hud.getInstance();
        String selected = hud == null ? "" : hud.preset.getSelected();

        float top = y - scroll;
        Page.head(x, top, w, 0f, Lang.t("page.themes"), Lang.t("page.themes.hint"), alpha, g);

        float gap = g.scaled(5f);
        int columns = Math.clamp((int) ((w + gap) / (g.scaled(120f) + gap)), 2, 4);
        float colW = g.track(w, columns, gap);
        float tileH = g.scaled(61f);
        float step = tileH + gap;
        float cursor = top + Page.height(g);

        for (int group = 0; group < GROUPS.size(); group++) {
            List<Integer> ids = GROUPS.get(group);
            if (ids.isEmpty()) continue;
            float headH = g.scaled(12f);
            Ui.caps(Lang.t(group == 0 ? "theme.group.dark" : "theme.group.light"), x + g.scaled(1f), cursor, headH,
                    g.microSize, UiTheme.textGhost(alpha));
            cursor += headH + g.scaled(1f);
            for (int n = 0; n < ids.size(); n++) {
                int i = ids.get(n);
                float rx = x + (n % columns) * (colW + gap);
                float ry = cursor + (n / columns) * step;
                zones.add("theme", i, rx, ry, colW, tileH);
                if (ry + tileH < y - step || ry > y + h + step) continue;
                boolean over = zones.over(hovered, "theme", i);
                float hover = zones.hover("theme" + i, over, delta);
                float in = g.staggerIn(i, reveal);
                tile(names[i], rx, ry + (1f - in) * g.scaled(2f), colW, tileH, names[i].equals(selected),
                        hover, (int) (alpha * in), g);
            }
            cursor += (ids.size() + columns - 1) / columns * step + g.scaled(3f);
        }
        float customH = g.scaled(23f);
        int custom = java.util.Arrays.asList(names).indexOf(ThemePresets.CUSTOM);
        zones.add("theme", custom, x, cursor, w, customH);
        float hover = zones.hover("custom", zones.over(hovered, "theme", custom), delta);
        Ui.card(x, cursor, w, customH, g.radiusControl, alpha);
        Ui.hover(x, cursor, w, customH, g.radiusControl, alpha, hover);
        Icon.PALETTE.drawInRow(x + g.scaled(6f), cursor, customH, g.iconSm, UiTheme.icon(alpha));
        Ui.textRow(Lang.t("theme.custom"), x + g.scaled(21f), cursor, customH, g.settingValueSize, UiTheme.textDim(alpha));
        (ThemePresets.CUSTOM.equals(selected) ? Icon.CHECK : Icon.CHEVRON_RIGHT)
                .drawInRow(x + w - g.scaled(17f), cursor, customH, g.iconSm, UiTheme.iconOn(alpha));
        return cursor - top + customH;
    }

    public String click(float mx, float my) {
        Zones.Zone zone = zones.at(mx, my);
        return zone == null ? null : ThemePresets.names()[zone.arg()];
    }

    private static void tile(String name, float x, float y, float w, float h, boolean active,
                             float hover, int alpha, GuiLayout g) {
        Ui.card(x, y, w, h, g.radiusControl, alpha);
        if (active) Ui.fill(x, y, w, h, g.radiusControl, UiTheme.accentWash(alpha, 0.12f));
        Ui.hover(x, y, w, h, g.radiusControl, alpha, hover);
        float pad = g.scaled(3f);
        float labelH = g.scaled(23f);
        float px = x + pad;
        float py = y + pad;
        float pw = w - pad * 2f;
        float ph = h - labelH - pad - g.scaled(1f);
        ThemePresets.Preset preset = ThemePresets.get(name);
        preview(px, py, pw, ph, g, preset, alpha);
        float rowY = y + h - labelH;
        float right = x + w - g.scaled(5f);
        if (active) {
            Icon.CHECK.drawInRow(right - g.iconSm, rowY, g.scaled(12f), g.iconSm, UiTheme.accent(alpha));
            right -= g.iconSm + g.scaled(3f);
        }
        int nameColor = active ? UiTheme.text(alpha)
                : UiTheme.mix(UiTheme.textDim(alpha), UiTheme.text(alpha), hover);
        float textX = x + g.scaled(5f);
        Ui.titleClipRow(name, textX, rowY, g.scaled(12f), Math.max(0f, right - textX), g.settingValueSize, nameColor);
        Ui.textClipRow(Lang.t("theme.note." + name), textX, rowY + g.scaled(11f), g.scaled(10f),
                w - g.scaled(10f), g.microSize, UiTheme.textFaint(alpha));
        if (active) Ui.hairline(x, y, w, h, g.radiusControl, UiTheme.textFaint((int) (alpha * 0.65f)));
    }

    private static void preview(float x, float y, float w, float h, GuiLayout g,
                                ThemePresets.Preset p, int alpha) {
        float r = g.scaled(2.5f);
        float pad = g.scaled(2.5f);
        int surface = UiTheme.alpha(p.surface() | 0xFF000000, alpha);
        int card = UiTheme.alpha(p.surfaceVariant() | 0xFF000000, alpha);
        int text = UiTheme.alpha(p.textPrimary() | 0xFF000000, (int) (alpha * 0.85f));
        int muted = UiTheme.alpha(p.textMuted() | 0xFF000000, alpha);
        Ui.fill(x, y, w, h, r, surface);
        float sideW = w * 0.2f;
        Ui.fill(x + pad, y + pad, sideW, h - pad * 2f, r * 0.6f, card);
        float sideX = x + pad * 1.6f;
        float sideRowH = (h - pad * 4f) / 3f;
        for (int row = 0; row < 3; row++) {
            float rowY = y + pad * 1.6f + row * (sideRowH + pad * 0.4f);
            if (row == 0) Ui.fill(sideX, rowY, sideW - pad * 1.2f, sideRowH, g.scaled(1f),
                    UiTheme.alpha(p.accent(), (int) (alpha * 0.15f)));
            Ui.fill(sideX + pad * 0.7f, rowY + sideRowH * 0.4f, sideW * 0.55f, g.scaled(1.2f), 0.2f, row == 0 ? text : muted);
        }
        float cx = x + pad * 2f + sideW;
        float cw = w - (cx - x) - pad;
        float hudH = g.scaled(7f);
        float ch = (h - pad * 4f - hudH) * 0.5f;
        for (int row = 0; row < 2; row++) {
            float cy = y + pad + row * (ch + pad);
            Ui.fill(cx, cy, cw, ch, r * 0.6f, row == 0 ? UiTheme.mix(card, text, 0.06f) : card);
            Ui.fill(cx + pad, cy + (ch - g.scaled(1.4f)) * 0.5f, cw * 0.4f, g.scaled(1.4f), 0.4f, row == 0 ? text : muted);
            float chip = Math.min(ch - g.scaled(2f), g.scaled(5f));
            float chipX = cx + cw - pad - chip;
            float chipY = cy + (ch - chip) * 0.5f;
            if (row == 0) {
                Ui.fill(chipX, chipY, chip, chip, g.scaled(0.8f), UiTheme.alpha(p.accent(), alpha));
                Icon.CHECK.drawInBox(chipX, chipY, chip, chip, chip * 0.8f, UiTheme.onColor(p.accent(), alpha));
            } else {
                Ui.hairline(chipX, chipY, chip, chip, g.scaled(0.8f), muted);
            }
        }
        float hy = y + h - pad - hudH;
        Ui.fill(cx, hy, cw, hudH, g.scaled(1f), card);
        Icon.KEYBOARD.drawInRow(cx + pad, hy, hudH, g.scaled(4f), UiTheme.alpha(p.accent(), alpha));
        Ui.fill(cx + pad * 2f + g.scaled(4f), hy + hudH * 0.4f, cw * 0.33f, g.scaled(1.2f), 0.2f, text);
        Ui.fill(cx + cw * 0.76f, hy + hudH * 0.4f, cw * 0.16f, g.scaled(1.2f), 0.2f, muted);
        Ui.hairline(x, y, w, h, r, UiTheme.alpha(p.outline(), (int) (alpha * 0.4f)));
    }
}
