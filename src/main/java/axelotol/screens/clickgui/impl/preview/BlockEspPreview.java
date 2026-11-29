package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.render.Render2D;
import axelotol.util.render.item.ItemRender;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class BlockEspPreview implements SettingPreview {

    private static final Item[] SAMPLES = {Items.DIAMOND_ORE, Items.GOLD_ORE, Items.ANCIENT_DEBRIS};

    @Override
    public String title() {
        return "Как это выглядит";
    }

    @Override
    public float height(GuiLayout g) {
        return g.scaled(90f);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float x, float y, float w, float h,
                       float mouseX, float mouseY, int alpha, GuiLayout g) {
        PreviewStage.scene(x, y, w, h, alpha, g);

        SelectSetting style = SettingPreviews.select(module, "Стиль");
        ColorSetting color = SettingPreviews.color(module, "Цвет");
        ColorSetting pattern = SettingPreviews.color(module, "Цвет узора");
        SliderSettings alphaSetting = SettingPreviews.slider(module, "Прозрачность");
        SliderSettings speed = SettingPreviews.slider(module, "Анимация");

        int main = SettingPreviews.opaqueOf(color, UiTheme.accent(255));
        int patternColor = SettingPreviews.opaqueOf(pattern, UiTheme.sheen(255));
        float density = SettingPreviews.value(alphaSetting, 0.42f);
        float rate = Math.max(0.2f, SettingPreviews.value(speed, 0.8f));

        boolean outlineOnly = SettingPreviews.selected(style, "Контур");
        boolean hologram = SettingPreviews.selected(style, "Голограмма");

        float cube = Math.min((w - g.scaled(30f)) / 3f, h * 0.4f);
        float gap = g.scaled(9f);
        float total = cube * 3f + gap * 2f;
        float cursor = x + (w - total) * 0.5f;
        float cy = y + (h - cube) * 0.5f - g.scaled(4f);
        float time = (System.currentTimeMillis() % 1_000_000L) / 1000f * rate;

        boolean shaderOk = true;
        for (int i = 0; i < SAMPLES.length; i++) {
            float cx = cursor + i * (cube + gap);

            PreviewStage.shadow(cx + cube * 0.5f, cy + cube + g.scaled(7f), cube * 0.75f, alpha, g);
            ItemRender.drawBlockItem(context, new ItemStack(SAMPLES[i]), cx, cy, cube / 16f,
                    alpha / 255f);
            Render2D.flushBatches();

            if (hologram) {
                boolean rendered = ShaderCube.render(cx + cube * 0.5f, cy + cube * 0.5f, cube * 0.625f,
                        main, patternColor, density * (alpha / 255f), time + i * 0.35f, 0.72f, "Hologram");
                if (!rendered) shaderOk = false;
                if (rendered) continue;
            }

            float centerX = cx + cube * 0.5f;
            float centerY = cy + cube * 0.5f;
            float size = cube * 0.645f;
            if (!outlineOnly) {
                IsoCube.fill(centerX, centerY, size,
                        UiTheme.alpha(main, (int) (alpha * Math.min(1f, density) * 0.55f)));
            }
            IsoCube.outline(centerX, centerY, size, UiTheme.alpha(main, alpha),
                    outlineOnly ? g.scaled(1f) : g.scaled(0.8f));
        }

        String label = outlineOnly ? "Контур" : hologram ? "Голограмма" : "Заливка";
        if (hologram && !shaderOk) label += " (без шейдера)";
        Ui.textCentered(label, x + w * 0.5f, y + h - g.scaled(9f), g.scaled(4.9f),
                UiTheme.textFaint((int) (alpha * 0.9f)));
    }
}
