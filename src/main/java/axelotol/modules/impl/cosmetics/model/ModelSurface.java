package axelotol.modules.impl.cosmetics.model;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

public final class ModelSurface {
    private static RenderLayer layer;

    private ModelSurface() {}

    public static RenderLayer layer() {
        if (layer == null) {
            Identifier texture = Identifier.of("axelotol", "cosmetics/white");
            NativeImage image = new NativeImage(1, 1, false);
            image.setColorArgb(0, 0, 0xFFFFFFFF);
            MinecraftClient.getInstance().getTextureManager().registerTexture(texture, new NativeImageBackedTexture(() -> "cosmetic material", image));
            layer = RenderLayers.entityCutoutNoCull(texture, false);
        }
        return layer;
    }
}
