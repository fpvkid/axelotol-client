package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.ModuleStructure;
import axelotol.screens.clickgui.impl.v2.GuiLayout;

public interface SettingPreview {

    String title();

    float height(GuiLayout g);

    void render(DrawContext context, ModuleStructure module, float x, float y, float w, float h,
                float mouseX, float mouseY, int alpha, GuiLayout g);

    default void controls(float x, float y, float w, float h, float mouseX, float mouseY, int alpha, GuiLayout g) {}

    default boolean click(float mouseX, float mouseY, int button, float w, float h, GuiLayout g) {
        return false;
    }

    default void drag(float deltaX, float deltaY) {}

    default void release() {}
}
