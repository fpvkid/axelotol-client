package axelotol.screens.clickgui.impl.v2;

import axelotol.util.ui.Ease;
import axelotol.util.ui.Ui;

public final class GuiLayout {

    public static final GuiLayout INSTANCE = new GuiLayout();

    public float s = 1f;
    public float ts = 1f;

    public float windowX;
    public float windowY;
    public float windowW;
    public float windowH;

    public float pad;
    public float headerH;

    public float radiusWindow;
    public float radiusCard;
    public float radiusRow;
    public float radiusChip;
    public float radiusControl;

    public float moduleRowH;
    public float moduleRowGap;
    public float moduleColGap;
    public float moduleColMin;
    public float moduleColMax;

    public float railW;
    public float railRowH;
    public float railGap;
    public float railPad;

    public float panelW;

    public float settingHeight;
    public float settingGap;
    public float rowPad;
    public float controlBarHeight;
    public float controlW;
    public float optionHeight;

    public float tabSize;
    public float headSize;
    public float moduleNameSize;
    public float settingNameSize;
    public float settingValueSize;
    public float metaSize;
    public float microSize;

    public float iconChip;
    public float iconSm;
    public float iconLg;

    public float scrollStep;

    private GuiLayout() {
        update(960f, 540f);
    }

    public static GuiLayout preview() {
        GuiLayout layout = new GuiLayout();
        layout.windowX = 0f;
        layout.windowY = 0f;
        return layout;
    }

    public void update(float viewportW, float viewportH) {
        s = Math.max(0.7f, Math.min(1f, Math.min(viewportW / 660f, viewportH / 400f)));
        ts = 1f;

        windowW = Math.min(viewportW - 12f * s, 600f * s);
        windowH = Math.min(viewportH - 14f * s, 320f * s);
        windowX = (viewportW - windowW) * 0.5f;
        windowY = (viewportH - windowH) * 0.5f;

        pad = Ui.PAD_LG * s;
        headerH = 26f * s;

        radiusWindow = Ui.R_XL * s;
        radiusCard = Ui.R * s;
        radiusRow = Ui.R * s;
        radiusChip = Ui.R_SM * s;
        radiusControl = Ui.R_SM * s;

        moduleRowH = Math.max(28f, 30f * s);
        moduleRowGap = 5f * s;
        moduleColGap = 5f * s;
        moduleColMin = Math.max(136f, 148f * s);
        moduleColMax = 320f * s;

        railW = 74f * s;
        railRowH = 16f * s;
        railGap = 2f * s;
        railPad = 2f * s;

        panelW = 190f * s;

        settingHeight = 20f * s;
        settingGap = 3f * s;
        rowPad = Ui.PAD_LG * s;
        controlBarHeight = 9.4f * s;
        controlW = 62f * s;
        optionHeight = 11.4f * s;

        tabSize = Ui.T_SM * ts;
        headSize = Ui.T_LG * ts;
        moduleNameSize = Ui.T * ts;
        settingNameSize = Ui.T_SM * ts;
        settingValueSize = Ui.T_SM * ts;
        metaSize = Ui.T_META * ts;
        microSize = Ui.T_MICRO * ts;

        iconChip = Ui.ICON * ts;
        iconSm = Ui.ICON_SM * ts;
        iconLg = Ui.ICON_LG * ts;

        scrollStep = 30f * s;
    }

    public float scaled(float value) {
        return value * s;
    }

    public float bodyY() {
        return windowY + headerH;
    }

    public float bodyH() {
        return windowH - headerH - pad;
    }

    public float contentRight() {
        return windowX + windowW - pad;
    }

    public int columnsFor(float available) {
        int columns = (int) ((available + moduleColGap) / (moduleColMin + moduleColGap));
        return Math.max(1, Math.min(4, columns));
    }

    public float columnWidth(float available, int columns) {
        float raw = (available - moduleColGap * (columns - 1)) / Math.max(1, columns);
        return Math.min(moduleColMax, raw);
    }

    public float track(float available, int count, float gapSize) {
        return (available - gapSize * Math.max(0, count - 1)) / Math.max(1, count);
    }

    public float staggerIn(int index, float progress) {
        float offset = Math.min(0.3f, index * 0.022f);
        float span = Math.max(0.2f, 1f - offset);
        return Ease.outCubic(Ease.clamp01((progress - offset) / span));
    }
}
