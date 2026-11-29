package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.impl.cosmetics.Pets;
import axelotol.modules.module.ModuleStructure;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.lang.Lang;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class CosmeticPreview extends TurnTable {
    public CosmeticPreview() {
        super(155);
    }

    @Override
    public String title() {
        return "Как это выглядит";
    }

    @Override
    public float height(GuiLayout layout) {
        return layout.scaled(134);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float left, float top, float width, float height,
                       float mouseX, float mouseY, int alpha, GuiLayout layout) {
        PreviewStage.scene(left, top, width, height, alpha, layout);
        update();
        float padding = layout.scaled(6);
        float viewport = module instanceof Pets pets ? Math.max(3.3f, pets.distance.getValue() * 2 + 1.2f) : 3.3f;
        PlayerStage.Placement placement = PlayerStage.renderEntity(context, PlayerStage.demo(false), left + padding, top + padding,
                width - padding * 2, height - padding * 2 - layout.scaled(10), yaw(), pitch(), viewport, 0.58f);
        if (placement == null) {
            Ui.textCentered("3D-превью доступно в мире", left + width / 2, top + height / 2,
                    layout.scaled(5.2f), UiTheme.textFaint(alpha));
        }
        Ui.textCentered(Lang.t("preview.controls"), left + width / 2, top + height - layout.scaled(10),
                layout.scaled(4.9f), UiTheme.textFaint(alpha));
    }
}
