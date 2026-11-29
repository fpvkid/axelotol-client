package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.ColorUtil;
import axelotol.util.render.Render2D;
import axelotol.util.render.font.Fonts;
import axelotol.util.render.item.ItemRender;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
public final class TntTimerPreview implements SettingPreview {

    private static final float CYCLE_MS = 4000f;

    @Override
    public String title() {
        return "Как это выглядит";
    }

    @Override
    public float height(GuiLayout g) {
        return g.scaled(92f);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float x, float y, float w, float h,
                       float mouseX, float mouseY, int alpha, GuiLayout g) {
        PreviewStage.scene(x, y, w, h, alpha, g);

        ColorSetting safe = SettingPreviews.color(module, "Начальный цвет");
        ColorSetting danger = SettingPreviews.color(module, "Опасный цвет");
        int safeColor = SettingPreviews.opaqueOf(safe, UiTheme.accent(255));
        int dangerColor = SettingPreviews.opaqueOf(danger, 0xFFFF5578);

        float phase = (System.currentTimeMillis() % (long) CYCLE_MS) / CYCLE_MS;
        float seconds = 4.0f * (1f - phase);
        float ratio = 1f - phase;
        float dangerMix = (1f - ratio) * (1f - ratio);
        int timerColor = ColorUtil.lerpColor(safeColor, dangerColor, dangerMix);

        float cube = Math.min(w * 0.3f, h * 0.34f);
        float cx = x + w * 0.5f - cube * 0.5f;
        float cy = y + h * 0.56f - cube * 0.5f;

        PreviewStage.shadow(cx + cube * 0.5f, cy + cube + g.scaled(6f), cube * 0.8f, alpha, g);
        ItemRender.drawBlockItem(context, new ItemStack(Items.TNT), cx, cy, cube / 16f, alpha / 255f);
        Render2D.flushBatches();

        String title = "TNT";
        String divider = " | ";
        String timer = String.format(java.util.Locale.ROOT, "%.2fс", seconds);

        float size = g.scaled(5.5f);
        float titleWidth = Fonts.MEDIUM.getWidth(title, size);
        float dividerWidth = Fonts.MEDIUM.getWidth(divider, size);
        float timerWidth = Fonts.MEDIUM.getWidth(timer, size);
        float totalWidth = titleWidth + dividerWidth + timerWidth;
        float textHeight = Fonts.MEDIUM.getHeight(size);

        float textX = x + w * 0.5f - totalWidth * 0.5f;
        float textY = cy - g.scaled(11f);
        float cardPadX = g.scaled(4f);
        float cardPadY = g.scaled(1.25f);

        int panel = UiTheme.alpha(0xFF0A0A0C, (int) (alpha * 0.82f));
        int edge = UiTheme.alpha(0xFFFFFFFF, (int) (alpha * 0.08f));
        Render2D.rect(textX - cardPadX, textY - cardPadY, totalWidth + cardPadX * 2f,
                textHeight + cardPadY * 2f, panel, g.scaled(2f));
        Render2D.outline(textX - cardPadX, textY - cardPadY, totalWidth + cardPadX * 2f,
                textHeight + cardPadY * 2f, 0.5f, edge, g.scaled(2f));

        Fonts.MEDIUM.draw(title, textX, textY, size, UiTheme.alpha(0xFFE0E0E0, alpha));
        Fonts.MEDIUM.draw(divider, textX + titleWidth, textY, size, UiTheme.alpha(0xFFFFFFFF, (int) (alpha * 0.33f)));
        Fonts.MEDIUM.draw(timer, textX + titleWidth + dividerWidth, textY, size,
                UiTheme.alpha(timerColor, alpha));

        Ui.textCentered("отсчёт до взрыва", x + w * 0.5f, y + h - g.scaled(9f), g.scaled(4.9f),
                UiTheme.textFaint((int) (alpha * 0.9f)));
    }
}
