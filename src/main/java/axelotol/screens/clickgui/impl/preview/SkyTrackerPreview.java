package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.impl.render.SkyTracker;
import axelotol.modules.module.ModuleStructure;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.ui.Ui;

public final class SkyTrackerPreview implements SettingPreview {
    private final PreviewTabs tabs = new PreviewTabs("preview.solo", "preview.group", "preview.above");

    @Override
    public String title() {
        return "Как это выглядит";
    }

    @Override
    public float height(GuiLayout g) {
        return g.scaled(190f);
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
        Ui.clipStart(x + g.scaled(2f), y + g.scaled(2f), w - g.scaled(4f), sceneH - g.scaled(2f));
        ((SkyTracker) module).preview(x + g.scaled(4f), y + g.scaled(4f), w - g.scaled(8f),
                sceneH - g.scaled(8f), g.scaled(0.9f), tabs.selected(), alpha);
        Ui.clipEnd();
        tabs.render(x, y, w, h, mouseX, mouseY, alpha, g);
    }
}
