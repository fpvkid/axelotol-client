package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.ModuleStructure;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.lang.Lang;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class AccessoryPreview extends TurnTable {

    public AccessoryPreview() {
        super(180f);
    }

    @Override
    public String title() {
        return "Как это выглядит";
    }

    @Override
    public float height(GuiLayout g) {
        return g.scaled(100f);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float x, float y, float w, float h,
                       float mouseX, float mouseY, int alpha, GuiLayout g) {
        PreviewStage.scene(x, y, w, h, alpha, g);
        update();
        float pad = g.scaled(6f);
        PlayerStage.Placement placement = PlayerStage.renderEntity(context, PlayerStage.demo(false), x + pad, y + pad,
                w - pad * 2f, h - pad * 2f - g.scaled(8f), yaw(), pitch(), 1.8f, 0.94f);

        if (placement == null) {
            Ui.textCentered("Зайди в мир, чтобы увидеть аксессуар", x + w * 0.5f, y + h * 0.5f - g.scaled(3f),
                    g.scaled(5.2f), UiTheme.textFaint((int) (alpha * 0.9f)));
            return;
        }

        String hint = Lang.t("preview.controls");
        Ui.textCentered(hint, x + w * 0.5f, y + h - g.scaled(9f), g.scaled(4.9f),
                UiTheme.textFaint((int) (alpha * 0.85f)));
    }
}
