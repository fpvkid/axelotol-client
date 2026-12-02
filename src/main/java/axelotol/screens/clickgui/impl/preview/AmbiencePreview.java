package axelotol.screens.clickgui.impl.preview;

import axelotol.modules.module.ModuleStructure;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.util.render.Render2D;
import axelotol.util.render.item.ItemRender;
import axelotol.util.render.shader.AtmosphereRenderer;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public final class AmbiencePreview implements SettingPreview {
    private PlayerEntityRenderState player;

    @Override
    public String title() {
        return "Превью мира";
    }

    @Override
    public float height(GuiLayout g) {
        return g.scaled(118f);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float x, float y, float w, float h,
                       float mouseX, float mouseY, int alpha, GuiLayout g) {
        PreviewStage.scene(x, y, w, h, alpha, g);
        float pad = g.scaled(2f);
        float sx = x + pad;
        float sy = y + pad;
        float sw = w - pad * 2f;
        float sh = h - pad * 2f;

        AtmosphereRenderer.getInstance().requestPreviewCapture();
        GpuTexture worldTex = AtmosphereRenderer.getInstance().getPreviewTexture();
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc != null && mc.world != null && worldTex != null) {
            Render2D.drawGpuTexture(worldTex, sx, sy, sw, sh, g.radiusControl, alpha);
            Render2D.flushBatches();
            return;
        }

        // Fallback in main menu: real Minecraft blocks & player model
        Ui.clipStart(sx, sy, sw, sh);
        if (player == null) player = PlayerStage.player(false);
        float blockScale = g.scaled(1.45f);
        float groundY = sy + sh - g.scaled(22f);
        for (int i = 0; i < 6; i++) {
            ItemRender.drawBlockItem(context, new ItemStack(Items.GRASS_BLOCK),
                    sx + g.scaled(6f) + i * g.scaled(22f), groundY, blockScale, alpha / 255f);
        }
        PlayerStage.renderPlayer(context, player, sx + sw * 0.25f, sy + g.scaled(8f),
                sw * 0.5f, sh - g.scaled(16f), 28f, -6f);
        Ui.textCentered("Откройте мир для живого превью", x + w * 0.5f, sy + g.scaled(7f),
                g.scaled(4.7f), UiTheme.textFaint(alpha));
        Ui.clipEnd();
    }
}
