package axelotol.screens.menu;

import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.List;

public final class Notice {
    private Notice() {}

    public static float height(String text, float w, float size, float scale) {
        return Math.max(28f * scale, Ui.wrap(text, w - 48f * scale, size, 3).size() * 10f * scale + 14f * scale);
    }

    public static void draw(String text, int tone, boolean busy, float x, float y, float w, float h,
                            float size, float scale, int alpha) {
        Ui.fill(x, y, w, h, 6f * scale, UiTheme.inset(alpha));
        Ui.hairline(x, y, w, h, 5f * scale, UiTheme.lineSoft(alpha));
        int color = tone < 0 ? UiTheme.bad(alpha) : UiTheme.accentLift(alpha);
        float badge = 16f * scale, bx = x + 8f * scale, by = y + (h - badge) * 0.5f;
        Icon icon = tone < 0 ? Icon.WARNING : tone > 0 ? Icon.CHECK : Icon.INFO;
        if (busy) Icon.LOADER.drawSpinning(bx + badge * 0.5f, by + badge * 0.5f, 8f * scale,
                color, Ui.motion() ? System.currentTimeMillis() % 1200L * 0.3f : 0f);
        else icon.drawInBox(bx, by, badge, badge, 8f * scale, color);
        List<String> lines = Ui.wrap(text, w - 48f * scale, size, 3);
        float lineH = 10f * scale, ty = y + (h - lines.size() * lineH) * 0.5f;
        for (String line : lines) {
            Ui.textRow(line, x + 32f * scale, ty, lineH, size, UiTheme.text(alpha));
            ty += lineH;
        }
    }
}
