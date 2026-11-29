package axelotol.screens.clickgui.impl.preview;

import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class PreviewStage {

    private PreviewStage() {
    }

    public static void scene(float x, float y, float w, float h, int alpha, GuiLayout g) {
        float radius = g.radiusRow;
        Ui.gradientV(x, y, w, h, radius, UiTheme.inset(alpha), UiTheme.raised(alpha));
        Ui.hairline(x, y, w, h, radius, UiTheme.lineSoft(alpha));
    }

    public static void shadow(float centerX, float floorY, float width, int alpha, GuiLayout g) {
        float h = g.scaled(5f);
        Render2D.shadow(centerX - width * 0.5f, floorY - h * 0.5f, width, h, UiTheme.sink((int) (alpha * 0.7f)), h * 0.5f, h * 1.2f);
    }
}
