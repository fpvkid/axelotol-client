package axelotol.screens.clickgui.impl.v2;

import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class Page {

    private Page() {
    }

    public static float height(GuiLayout g) {
        return g.scaled(24f);
    }

    public static void head(float x, float y, float w, float reserve, String title, String meta,
                            int alpha, GuiLayout g) {
        float top = y + g.scaled(1f);
        float room = Math.max(g.scaled(24f), w - reserve);
        Ui.boldClipRow(title, x, top, g.scaled(9.4f), room, g.headSize, UiTheme.text(alpha));
        Ui.textClipRow(meta, x, top + g.scaled(8.8f), g.scaled(7.6f), room, g.metaSize,
                UiTheme.textFaint((int) (alpha * 0.95f)));
    }
}
