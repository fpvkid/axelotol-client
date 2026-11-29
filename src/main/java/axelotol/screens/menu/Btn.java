package axelotol.screens.menu;

import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

final class Btn {

    private Btn() {}

    static void primary(float x, float y, float w, float h, float r, int a, float lift) {
        Ui.fill(x, y, w, h, r, UiTheme.accent(a));
        Ui.hover(x, y, w, h, r, a, lift);
    }

    static void ghost(float x, float y, float w, float h, float r, int a, float lift) {
        Ui.card(x, y, w, h, r, a);
        Ui.hover(x, y, w, h, r, a, lift);
    }

    static void ring(float x, float y, float w, float h, float r, int a) {
        Ui.outline(x - 1.5f, y - 1.5f, w + 3f, h + 3f, r + 1.5f, 1f, UiTheme.accent((int) (a * 0.55f)));
    }
}
