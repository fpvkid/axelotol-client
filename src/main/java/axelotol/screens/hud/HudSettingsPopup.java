package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import axelotol.util.render.icon.Icon;
import axelotol.util.lang.LangDict;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class HudSettingsPopup {

    private static final float PAD = HudKit.PAD;
    private static final float ROW = HudKit.ROW;
    private static final float SECTION = 9f;
    private static final float GRID_CELL = 6.4f;
    private static final float GRID_GAP = 1.4f;
    private static final float GRID_H = GRID_CELL * 3f + GRID_GAP * 2f;
    private static final float ANCHOR_ROW = GRID_H + 3.4f;
    private static final float CHECK = 7.5f;
    private static final float TRACK_H = 2.6f;
    private static final float MIN_W = 118f;
    private static final float MAX_W = 172f;
    private static final float EDGE = 6f;

    private HudElement target, shown;
    private final Spring cellX = new Spring(0f, 24f), cellY = new Spring(0f, 24f);
    private float originX, originY;
    private float panelW = MIN_W;
    private float panelH;
    private List<HudSetting> settings = List.of();
    private long lastUpdate = System.currentTimeMillis();
    private HudSetting heldSlider;

    private final Spring reveal = new Spring(0f, 20f);
    private final Map<String, Spring> toggles = new HashMap<>();
    private final Map<String, Spring> hovers = new HashMap<>();
    private final float[] bounds = new float[4];
    private final List<HudSetting> layout = new java.util.ArrayList<>(3);

    public boolean isVisible() {
        return target != null || reveal.get() > 0.005f;
    }

    public HudElement target() {
        return target;
    }

    public void open(HudElement element, float x, float y) {
        this.target = shown = element;
        cellX.snap(element.anchor().col());
        cellY.snap(element.anchor().row());
        this.originX = x;
        this.originY = y;
        this.settings = element.getSettings();
        buildLayout(element);
        this.panelW = measure(element);
        this.panelH = height();
        toggles.clear();
        hovers.clear();
        heldSlider = null;
        reveal.snap(0f).set(1f);
    }

    public void close() {
        this.target = null;
        heldSlider = null;
        reveal.set(0f);
    }

    private void buildLayout(HudElement element) {
        layout.clear();
        if (!element.draggable()) return;
        layout.add(HudSetting.slider("Раскладка", "Масштаб", AbstractHudElement.MIN_SCALE,
                AbstractHudElement.MAX_SCALE, 0.05f, element::scale, element::scale));
        layout.add(HudSetting.percent("Раскладка", "Прозрачность", AbstractHudElement.MIN_OPACITY, 0.05f,
                element::opacity, element::opacity));
        layout.add(HudSetting.action("Раскладка", "Сбросить положение", Icon.SYNC, () -> {
            element.resetLayout();
            Drag.saveLayout();
        }));
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (target == null) return false;
        float[] box = bounds();
        if (!HudKit.hit((float) mouseX, (float) mouseY, box[0], box[1], box[2], box[3])) {
            close();
            return true;
        }
        if (button != 0 && button != 1) return true;

        float rowY = box[1] + HudKit.HEAD;
        if (!layout.isEmpty()) {
            rowY += SECTION;
            if (mouseY >= rowY && mouseY <= rowY + ANCHOR_ROW) {
                pickAnchor((float) mouseX, (float) mouseY, box, rowY);
                return true;
            }
            rowY += ANCHOR_ROW;
        }

        for (int i = 0; i < layout.size(); i++) {
            if (mouseY >= rowY && mouseY <= rowY + ROW) {
                apply(layout.get(i), i, button, (float) mouseX, box);
                return true;
            }
            rowY += ROW;
        }

        String category = null;
        for (HudSetting setting : settings) {
            if (setting.category() != null && !setting.category().equals(category)) {
                category = setting.category();
                rowY += SECTION;
            } else if (category == null) {
                category = "";
                rowY += SECTION;
            }
            if (mouseY >= rowY && mouseY <= rowY + ROW) {
                apply(setting, -1, button, (float) mouseX, box);
                return true;
            }
            rowY += ROW;
        }
        return true;
    }

    private void apply(HudSetting setting, int layoutIndex, int button, float mouseX, float[] box) {
        switch (setting.type()) {
            case SLIDER -> {
                heldSlider = setting;
                dragSlider(setting, mouseX, box);
            }
            case SELECT -> setting.cycle(button == 1 ? -1 : 1);
            default -> {
                setting.toggle();
                spring(toggles, setting.label(), setting.value() ? 1f : 0f)
                        .set(setting.value() ? 1f : 0f);
                if (setting.type() == HudSetting.Type.ACTION) close();
            }
        }
    }

    private void dragSlider(HudSetting setting, float mouseX, float[] box) {
        float trackX = box[0] + PAD;
        float trackW = box[2] - PAD * 2f;
        setting.progress((mouseX - trackX) / Math.max(1f, trackW));
    }

    private void pickAnchor(float mouseX, float mouseY, float[] box, float rowY) {
        float gridX = box[0] + PAD;
        float gridY = rowY + 1.7f;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                float cx = gridX + col * (GRID_CELL + GRID_GAP);
                float cy = gridY + row * (GRID_CELL + GRID_GAP);
                if (HudKit.hit(mouseX, mouseY, cx, cy, GRID_CELL, GRID_CELL)) {
                    dock(target, Anchor.of(col, row));
                    Drag.saveLayout();
                    return;
                }
            }
        }
    }

    private static void dock(HudElement element, Anchor anchor) {
        float sw = Render2D.getFixedScaledWidth();
        float sh = Render2D.getFixedScaledHeight();
        float x = switch (anchor.col()) {
            case 0 -> EDGE;
            case 2 -> sw - element.getWidth() - EDGE;
            default -> (sw - element.getWidth()) * 0.5f;
        };
        float y = switch (anchor.row()) {
            case 0 -> EDGE;
            case 2 -> sh - element.getHeight() - EDGE;
            default -> (sh - element.getHeight()) * 0.5f;
        };
        element.anchor(anchor);
        element.setX(Math.round(x));
        element.setY(Math.round(y));
    }

    public boolean mouseDragged(double mouseX, double mouseY) {
        if (target == null || heldSlider == null) return false;
        dragSlider(heldSlider, (float) mouseX, bounds());
        return true;
    }

    public void mouseReleased() {
        if (heldSlider != null) Drag.saveLayout();
        heldSlider = null;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (target == null || amount == 0d) return false;
        float[] box = bounds();
        if (!HudKit.hit((float) mouseX, (float) mouseY, box[0], box[1], box[2], box[3])) return false;

        int direction = amount > 0d ? 1 : -1;
        float rowY = box[1] + HudKit.HEAD + (layout.isEmpty() ? 0f : SECTION + ANCHOR_ROW);
        for (HudSetting setting : layout) {
            if (mouseY >= rowY && mouseY <= rowY + ROW) {
                if (setting.type() == HudSetting.Type.SLIDER) {
                    setting.nudge(direction);
                    Drag.saveLayout();
                }
                return true;
            }
            rowY += ROW;
        }
        String category = null;
        for (HudSetting setting : settings) {
            if (setting.category() != null && !setting.category().equals(category)) {
                category = setting.category();
                rowY += SECTION;
            } else if (category == null) {
                category = "";
                rowY += SECTION;
            }
            if (mouseY >= rowY && mouseY <= rowY + ROW) {
                if (setting.type() == HudSetting.Type.SELECT) setting.cycle(direction);
                else if (setting.type() == HudSetting.Type.SLIDER) setting.nudge(direction);
                return true;
            }
            rowY += ROW;
        }
        return true;
    }

    public void render(DrawContext context, float mouseX, float mouseY) {
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - lastUpdate) / 1000f);
        lastUpdate = now;

        float raw = reveal.set(target != null ? 1f : 0f).update(dt);
        float anim = Ease.outCubic(Ease.clamp01(raw));
        HudElement element = target != null ? target : shown;
        if (element == null || (target == null && anim <= 0.01f)) return;

        this.panelH = height();
        float[] box = bounds();
        float sx = box[0], sy = box[1], sw = box[2], sh = box[3];
        float pop = target != null && Ui.motion() ? 0.9f + 0.1f * Ease.outBackSoft(Ease.clamp01(raw)) : 0.94f + 0.06f * anim;
        int alpha = (int) (255 * anim);
        Render2D.pushTransform(0f, (1f - anim) * -3f, Math.min(originX, sx + sw), Math.min(originY, sy + sh), pop);

        HudKit.plate(sx, sy, sw, sh, alpha, HudKit.R_LG);
        HudKit.head(sx, sy, sw, Icon.SETTINGS, element.getDisplayName(), null, alpha);

        int index = 0;
        float rowY = sy + HudKit.HEAD;
        if (!layout.isEmpty()) {
            HudKit.caps("Раскладка", sx + PAD, rowY, SECTION, alpha);
            rowY += SECTION;
            anchorGrid(element, sx, rowY, sw, mouseX, mouseY, dt, HudKit.rowAlpha(alpha, HudKit.stagger(index++, anim)));
            rowY += ANCHOR_ROW;
        }

        for (HudSetting setting : layout) {
            drawRow(setting, sx, rowY, sw, mouseX, mouseY, dt, HudKit.rowAlpha(alpha, HudKit.stagger(index++, anim)));
            rowY += ROW;
        }

        String category = null;
        for (HudSetting setting : settings) {
            int rowA = HudKit.rowAlpha(alpha, HudKit.stagger(index++, anim));
            if (setting.category() != null && !setting.category().equals(category)) {
                category = setting.category();
                HudKit.caps(category, sx + PAD, rowY, SECTION, rowA);
                rowY += SECTION;
            } else if (category == null) {
                category = "";
                HudKit.caps(element.getDisplayName(), sx + PAD, rowY, SECTION, rowA);
                rowY += SECTION;
            }
            drawRow(setting, sx, rowY, sw, mouseX, mouseY, dt, rowA);
            rowY += ROW;
        }
        Render2D.flushBatches();
        Render2D.popTransform();
    }

    private void anchorGrid(HudElement element, float sx, float rowY, float sw,
                            float mouseX, float mouseY, float dt, int alpha) {
        float gridX = sx + PAD;
        float gridY = rowY + 1.7f;
        Anchor active = element.anchor();
        float step = GRID_CELL + GRID_GAP;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                float cx = gridX + col * step;
                float cy = gridY + row * step;
                boolean hover = HudKit.hit(mouseX, mouseY, cx, cy, GRID_CELL, GRID_CELL);
                Render2D.rect(cx, cy, GRID_CELL, GRID_CELL, UiTheme.inset(HudKit.fade(alpha, hover ? 0.95f : 0.7f)), HudKit.R_SM * 0.8f);
                float d = GRID_CELL * (hover ? 0.4f : 0.28f);
                Render2D.rect(cx + (GRID_CELL - d) * 0.5f, cy + (GRID_CELL - d) * 0.5f, d, d,
                        UiTheme.textGhost(HudKit.fade(alpha, hover ? 0.9f : 0.5f)), d * 0.5f);
            }
        }
        float px = gridX + cellX.set(active.col()).update(dt) * step, py = gridY + cellY.set(active.row()).update(dt) * step;
        Render2D.rect(px, py, GRID_CELL, GRID_CELL, UiTheme.accent(alpha), HudKit.R_SM * 0.8f);
        float textX = gridX + GRID_CELL * 3f + GRID_GAP * 2f + HudKit.GAP;
        float right = sx + sw - PAD;
        HudKit.text(LangDict.tr(label(active)), textX, rowY + 2.6f, HudKit.META, UiTheme.text(alpha));
        HudKit.text(LangDict.tr("край экрана"), textX, rowY + 2.6f + HudKit.lineH(HudKit.META) + 1.4f, HudKit.LABEL,
                UiTheme.textFaint(HudKit.fade(alpha, 0.85f)));
        Icon.PIN.draw(right - HudKit.ICON, rowY + 2.4f, HudKit.ICON,
                UiTheme.accent(HudKit.fade(alpha, 0.5f)));
    }

    private static String label(Anchor anchor) {
        return switch (anchor) {
            case TOP_LEFT -> "Слева сверху";
            case TOP -> "Сверху";
            case TOP_RIGHT -> "Справа сверху";
            case LEFT -> "Слева";
            case CENTER -> "Центр";
            case RIGHT -> "Справа";
            case BOTTOM_LEFT -> "Слева снизу";
            case BOTTOM -> "Снизу";
            case BOTTOM_RIGHT -> "Справа снизу";
        };
    }

    private void drawRow(HudSetting setting, float sx, float rowY, float sw,
                         float mouseX, float mouseY, float dt, int alpha) {
        String key = setting.label();
        boolean hovered = target != null && HudKit.hit(mouseX, mouseY, sx, rowY, sw, ROW);
        float emphasis = spring(hovers, key, 0f).toward(hovered).update(dt);
        if (emphasis > 0.005f) {
            Ui.hover(sx + 1.6f, rowY, sw - 3.2f, ROW, HudKit.R_SM, alpha, emphasis);
        }

        switch (setting.type()) {
            case SLIDER -> {
                float trackX = sx + PAD;
                float trackW = sw - PAD * 2f;
                HudKit.row(key, trackX, rowY, ROW - TRACK_H - 1f, HudKit.META, UiTheme.textDim(alpha));
                HudKit.rightRow(setting.readout(), trackX + trackW, rowY, ROW - TRACK_H - 1f,
                        HudKit.META, UiTheme.text(alpha));
                float ty = rowY + ROW - TRACK_H - 1.2f;
                HudKit.meter(trackX, ty, trackW, TRACK_H, setting.progress(), UiTheme.accent(255), alpha);
                float knobX = trackX + trackW * Ease.clamp01(setting.progress());
                Ui.sliderKnob(knobX, ty + TRACK_H * 0.5f, TRACK_H + 1.8f, alpha, emphasis);
            }
            case SELECT -> {
                HudKit.row(key, sx + PAD, rowY, ROW, HudKit.META, UiTheme.textDim(alpha));
                float right = sx + sw - PAD;
                Icon.EXPAND_MORE.drawInRow(right - HudKit.ICON_SM, rowY, ROW, HudKit.ICON_SM,
                        UiTheme.icon(alpha));
                HudKit.rightRow(axelotol.util.lang.LangDict.tr(setting.selectValue()),
                        right - HudKit.ICON_SM - HudKit.GAP_XS, rowY, ROW, HudKit.LABEL,
                        UiTheme.accentLift(alpha));
            }
            case ACTION -> {
                float cursor = sx + PAD;
                if (setting.icon() != null) {
                    setting.icon().drawInRow(cursor, rowY, ROW, HudKit.ICON_SM,
                            UiTheme.iconOn(HudKit.fade(alpha, 0.9f)));
                    cursor += HudKit.ICON_SM + HudKit.GAP_SM;
                }
                HudKit.row(key, cursor, rowY, ROW, HudKit.META,
                        UiTheme.mix(UiTheme.textDim(alpha), UiTheme.text(alpha), emphasis));
            }
            default -> {
                Spring toggle = spring(toggles, key, setting.value() ? 1f : 0f);
                float amount = toggle.set(setting.value() ? 1f : 0f).update(dt);
                Ui.checkBox(sx + PAD, rowY + (ROW - CHECK) * 0.5f, CHECK, amount, alpha);
                float textX = sx + PAD + CHECK + HudKit.GAP;
                HudKit.row(HudKit.clip(key, sx + sw - PAD - textX, HudKit.META), textX, rowY, ROW, HudKit.META,
                        UiTheme.mix(UiTheme.textDim(alpha), UiTheme.text(alpha), 0.3f + 0.7f * amount));
            }
        }
    }

    private static Spring spring(Map<String, Spring> pool, String key, float initial) {
        Spring existing = pool.get(key);
        if (existing != null) return existing;
        Spring created = new Spring(initial, 20f);
        pool.put(key, created);
        return created;
    }

    private float measure(HudElement element) {
        float widest = HudKit.headWidth(Icon.SETTINGS, element.getDisplayName(), null);
        if (!layout.isEmpty()) widest = Math.max(widest, GRID_CELL * 3f + GRID_GAP * 2f + HudKit.GAP + 52f);
        for (HudSetting setting : layout) {
            widest = Math.max(widest, HudKit.w(setting.label(), HudKit.META) + 40f);
        }
        for (HudSetting setting : settings) {
            float labelW = HudKit.w(setting.label(), HudKit.META);
            if (setting.category() != null) {
                widest = Math.max(widest, HudKit.capsWidth(setting.category()));
            }
            if (setting.type() == HudSetting.Type.SELECT) {
                float valueW = 0f;
                for (String option : setting.options()) {
                    valueW = Math.max(valueW, HudKit.w(axelotol.util.lang.LangDict.tr(option), HudKit.LABEL));
                }
                widest = Math.max(widest, labelW + valueW + HudKit.ICON_SM + HudKit.GAP * 2f);
            } else {
                widest = Math.max(widest, labelW + CHECK + HudKit.GAP * 2f);
            }
        }
        return Math.min(MAX_W, Math.max(MIN_W, widest + PAD * 2f));
    }

    private float height() {
        float total = HudKit.HEAD + layout.size() * ROW + 2.4f;
        if (!layout.isEmpty()) total += SECTION + ANCHOR_ROW;
        String category = null;
        boolean opened = false;
        for (HudSetting setting : settings) {
            if (setting.category() != null && !setting.category().equals(category)) {
                category = setting.category();
                total += SECTION;
            } else if (!opened) {
                total += SECTION;
            }
            opened = true;
            total += ROW;
        }
        return total;
    }

    public float[] bounds() {
        if (target == null && shown == null) {
            bounds[0] = bounds[1] = bounds[2] = bounds[3] = 0f;
            return bounds;
        }
        float sw = Render2D.getFixedScaledWidth();
        float sh = Render2D.getFixedScaledHeight();
        bounds[0] = Math.max(2f, Math.min(originX, sw - panelW - 2f));
        bounds[1] = Math.max(2f, Math.min(originY, sh - panelH - 2f));
        bounds[2] = panelW;
        bounds[3] = panelH;
        return bounds;
    }
}
