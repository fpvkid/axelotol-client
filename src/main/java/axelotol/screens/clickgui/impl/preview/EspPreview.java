package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.gui.DrawContext;
import axelotol.modules.impl.render.Esp;
import axelotol.modules.module.ModuleStructure;
import axelotol.screens.clickgui.impl.v2.GuiLayout;

public final class EspPreview extends TurnTable {
    private net.minecraft.client.render.entity.state.PlayerEntityRenderState player;
    public EspPreview() {
        super(180f);
    }

    @Override
    public String title() {
        return "Как это выглядит";
    }

    @Override
    public float height(GuiLayout g) {
        return g.scaled(132f);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float x, float y, float w, float h,
                       float mouseX, float mouseY, int alpha, GuiLayout g) {
        PreviewStage.scene(x, y, w, h, alpha, g);
        update();
        float top = Math.min(g.scaled(28f), h * 0.24f);
        float bottom = g.scaled(8f);
        if (player == null) player = PlayerStage.player(false);
        PlayerStage.Placement placement = PlayerStage.renderPlayer(context, player, x + g.scaled(6f), y + top,
                w - g.scaled(12f), h - top - bottom, yaw(), pitch());
        float bw = 0.6f * placement.pxPerBlock();
        float bh = placement.heightBlocks() * placement.pxPerBlock();
        float bx = placement.centerX() - bw * 0.5f;
        float by = placement.feetY() - bh;
        context.createNewRootLayer();
        ((Esp) module).preview(context, bx, by, bw, bh, g.scaled(0.9f), alpha, w - g.scaled(12f));
    }
}
