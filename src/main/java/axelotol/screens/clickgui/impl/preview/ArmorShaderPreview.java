package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class ArmorShaderPreview extends TurnTable {
    private net.minecraft.client.render.entity.state.PlayerEntityRenderState player;

    public ArmorShaderPreview() {
        super(180f);
    }

    @Override
    public String title() {
        return "Как это выглядит";
    }

    @Override
    public float height(GuiLayout g) {
        return g.scaled(108f);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float x, float y, float w, float h,
                       float mouseX, float mouseY, int alpha, GuiLayout g) {
        PreviewStage.scene(x, y, w, h, alpha, g);
        update();
        float pad = g.scaled(6f);
        if (player == null) player = PlayerStage.player(true);
        PlayerStage.renderPlayer(context, player, x + pad, y + pad,
                w - pad * 2f, h - pad * 2f - g.scaled(8f), yaw(), pitch());

        SelectSetting mode = SettingPreviews.select(module, "Шейдер");
        String shader = mode == null ? "" : mode.getSelected();

        String hint = shader.isEmpty() ? "незеритовый сет" : shader.toLowerCase() + " · незеритовый сет";

        Ui.textCentered(hint, x + w * 0.5f, y + h - g.scaled(9f), g.scaled(4.9f),
                UiTheme.textFaint((int) (alpha * 0.9f)));
    }
}
