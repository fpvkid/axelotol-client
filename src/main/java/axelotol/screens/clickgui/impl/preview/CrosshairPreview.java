package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.impl.render.Crosshair;
import axelotol.modules.module.ModuleStructure;
import axelotol.screens.clickgui.impl.v2.GuiLayout;

public final class CrosshairPreview implements SettingPreview {
    private final PreviewTabs tabs = new PreviewTabs("preview.idle", "preview.moving", "preview.hit");

    @Override
    public String title() {
        return "Как это выглядит";
    }

    @Override
    public float height(GuiLayout g) {
        return g.scaled(100f);
    }

    @Override
    public boolean click(float mouseX, float mouseY, int button, float w, float h, GuiLayout g) {
        return tabs.click(mouseX, mouseY, button, w, h, g);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float x, float y, float w, float h,
                       float mouseX, float mouseY, int alpha, GuiLayout g) {
        PreviewStage.scene(x, y, w, h, alpha, g);
        float sceneH = h - tabs.height(g);
        ((Crosshair) module).preview(x + w * 0.5f, y + sceneH * 0.45f,
                Math.min(g.scaled(1.1f), sceneH / 96f), tabs.selected(), alpha);
        tabs.render(x, y, w, h, mouseX, mouseY, alpha, g);
    }
}
