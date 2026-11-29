package axelotol.screens.clickgui.impl.preview;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import axelotol.modules.impl.render.Cape;
import axelotol.modules.module.ModuleStructure;
import axelotol.screens.clickgui.impl.v2.GuiLayout;
import axelotol.screens.menu.account.Profiles;
import axelotol.util.lang.Lang;
import axelotol.util.render.PreviewHook;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.function.Supplier;

public final class CapePreview extends TurnTable {
    private static final AssetInfo.TextureAssetInfo CAPE = new AssetInfo.TextureAssetInfo(Identifier.of("axelotol", "capes/cape"));
    private final long started = System.nanoTime();
    private final Supplier<AssetInfo.TextureAssetInfo> asset;

    public CapePreview() {
        this(() -> Cape.isCapeSelected() ? CAPE : null);
    }

    public CapePreview(Supplier<AssetInfo.TextureAssetInfo> asset) {
        super(24f);
        this.asset = asset;
    }

    @Override
    public String title() {
        return "Как это выглядит";
    }

    @Override
    public float height(GuiLayout g) {
        return g.scaled(104f);
    }

    @Override
    public void render(DrawContext context, ModuleStructure module, float x, float y, float w, float h,
                       float mouseX, float mouseY, int alpha, GuiLayout g) {
        PreviewStage.scene(x, y, w, h, alpha, g);
        update();
        MinecraftClient mc = MinecraftClient.getInstance();
        SkinTextures skin = mc.player == null ? Profiles.activeSkin() : mc.player.getSkin();
        PlayerEntityRenderState state = new PlayerEntityRenderState();
        state.entityType = EntityType.PLAYER;
        state.id = -0x4E58;
        state.height = 1.8f;
        state.width = 0.6f;
        state.standingEyeHeight = 1.62f;
        state.age = (System.nanoTime() - started) / 50_000_000f;
        state.bodyYaw = yaw();
        state.light = LightmapTextureManager.MAX_LIGHT_COORDINATE;
        state.skinTextures = new SkinTextures(skin.body(), asset.get(), null, skin.model(), skin.secure());
        PreviewHook.stage(state);
        float pad = g.scaled(5f), bottom = y + h - g.scaled(15f);
        float mul = Render2D.getScaleMultiplier();
        float scale = Math.min((bottom - y - pad) / 2.05f, w / 1.35f);
        Render2D.flushBatches();
        context.addEntity(state, scale * mul * Render2D.zoom(), new Vector3f(0f, 0.93f, 0f),
                new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(pitch())), new Quaternionf(),
                (int) Math.floor(Render2D.tx(x + pad) * mul), (int) Math.floor(Render2D.ty(y + pad) * mul),
                (int) Math.ceil(Render2D.tx(x + w - pad) * mul), (int) Math.ceil(Render2D.ty(bottom) * mul));
        String hint = !Cape.isCapeSelected() ? Lang.t("preview.cape.none")
                : Cape.isCapeEnabled() ? Lang.t("preview.controls") : Lang.t("preview.cape.disabled");
        Ui.textCentered(hint,
                x + w * 0.5f, y + h - g.scaled(9f), g.scaled(4.9f), UiTheme.textFaint((int) (alpha * 0.85f)));
    }
}
