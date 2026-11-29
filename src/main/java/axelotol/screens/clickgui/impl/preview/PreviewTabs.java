package axelotol.screens.clickgui.impl.preview;

import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.lang.Lang;
import axelotol.util.ui.Spring;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

final class PreviewTabs {
    private final String[] labels;
    private final Spring pill = new Spring(0f, 24f);
    private int selected;
    private long lastUpdate = System.nanoTime();

    PreviewTabs(String... labels) {
        this.labels = labels;
    }

    int selected() {
        return selected;
    }

    float height(GuiLayout g) {
        return g.scaled(20f);
    }

    boolean click(float mouseX, float mouseY, int button, float w, float h, GuiLayout g) {
        if (button != 0) return false;
        int next = at(mouseX, mouseY, w, h, g);
        if (next < 0) return false;
        selected = next;
        return true;
    }

    void render(float x, float y, float w, float h, float mouseX, float mouseY, int alpha, GuiLayout g) {
        long now = System.nanoTime();
        float delta = Math.min(0.08f, (now - lastUpdate) / 1_000_000_000f);
        lastUpdate = now;
        if (Ui.motion()) pill.set(selected).update(delta);
        else pill.snap(selected);
        float pad = g.scaled(2f), cell = w / labels.length;
        float top = y + h - height(g) + g.scaled(3f), rowH = height(g) - g.scaled(6f);
        Ui.inset(x + pad, top, w - pad * 2f, rowH, g.radiusControl, alpha);
        Ui.selection(x + cell * pill.get() + pad, top, cell - pad * 2f, rowH, g.radiusControl, alpha);
        int hovered = at(mouseX - x, mouseY - y, w, h, g);
        for (int i = 0; i < labels.length; i++) {
            float bx = x + cell * i + pad;
            if (i == hovered && i != selected) Ui.hover(bx, top, cell - pad * 2f, rowH, g.radiusControl, alpha, 1f);
            String label = Ui.clipTitle(Lang.t(labels[i]), cell - pad * 4f, g.microSize);
            Ui.titleCenteredRow(label, bx, top, cell - pad * 2f, rowH, g.microSize,
                    i == selected ? UiTheme.text(alpha) : UiTheme.textDim(alpha));
        }
    }

    private int at(float mouseX, float mouseY, float w, float h, GuiLayout g) {
        if (mouseX < 0f || mouseX >= w || mouseY < h - height(g) + g.scaled(3f) || mouseY > h - g.scaled(3f)) return -1;
        float cell = w / labels.length, pad = g.scaled(2f);
        int index = (int) (mouseX / cell);
        float localX = mouseX - cell * index;
        return localX >= pad && localX <= cell - pad ? index : -1;
    }
}
