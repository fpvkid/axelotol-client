package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.gui.DrawContext;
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

public final class BlockOverlayPreview implements SettingPreview {

    @Override
    public String title() {
        return "Как это выглядит";
    }

    @Override
    public float height(GuiLayout g) {
        return g.scaled(96f);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float x, float y, float w, float h,
                       float mouseX, float mouseY, int alpha, GuiLayout g) {
        PreviewStage.scene(x, y, w, h, alpha, g);

        SelectSetting mode = SettingPreviews.select(module, "Стиль");
        ColorSetting color = SettingPreviews.color(module, "Цвет");
        ColorSetting pattern = SettingPreviews.color(module, "Узор");
        SliderSettings alphaSetting = SettingPreviews.slider(module, "Плотность");
        if (alphaSetting == null) alphaSetting = SettingPreviews.slider(module, "Прозрачность");
        SliderSettings speed = SettingPreviews.slider(module, "Скорость");
        if (speed == null) speed = SettingPreviews.slider(module, "Анимация");

        int main = SettingPreviews.opaqueOf(color, UiTheme.accent(255));
        int patternColor = SettingPreviews.opaqueOf(pattern, UiTheme.sheen(255));
        float density = SettingPreviews.value(alphaSetting, 0.5f);
        float rate = Math.max(0.1f, SettingPreviews.value(speed, 1f));
        boolean tesla = SettingPreviews.selected(mode, "Плазма");
        float cube = Math.min(w * 0.42f, h * 0.6f);
        float cx = x + w * 0.5f - cube * 0.5f;
        float cy = y + h * 0.5f - cube * 0.5f - g.scaled(4f);

        PreviewStage.shadow(cx + cube * 0.5f, cy + cube * 0.86f, cube * 0.8f, alpha, g);
        ItemRender.drawBlockItem(context, new ItemStack(Items.BEDROCK), cx, cy, cube / 16f, alpha / 255f);
        Render2D.flushBatches();
        float time = (System.currentTimeMillis() % 1_000_000L) / 1000f * rate;
        ShaderCube.render(cx + cube * 0.5f, cy + cube * 0.5f, cube * 0.625f, main, patternColor,
                density * (alpha / 255f), time, 1.0f, tesla ? "Cyber" : "Aurora");

        Ui.textCentered(tesla ? "Плазма" : "Аврора", x + w * 0.5f, y + h - g.scaled(9f), g.scaled(4.9f),
                UiTheme.textFaint((int) (alpha * 0.9f)));
    }
}
