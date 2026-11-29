package axelotol.modules.impl.cosmetics.model;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.render.Render2D;
import axelotol.util.ui.UiTheme;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class ModelCards {
    private static final int SIZE = 128, PIXELS = 32, SCALE = SIZE / PIXELS, OUTLINE = 0xFF141A26;
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();

    private ModelCards() {}

    public static String[] options(List<Look> models, String... existing) {
        return Stream.concat(Stream.of(existing), models.stream().map(Look::name)).toArray(String[]::new);
    }

    public static void bind(SelectSetting setting, List<Look> models) {
        for (Look model : models) setting.art(model.name(), (left, top, width, height, alpha) -> {
            Identifier texture = TEXTURES.computeIfAbsent(model.id(), key -> upload(model));
            float size = Math.min(width, height);
            Render2D.texture(texture, left + (width - size) / 2, top + (height - size) / 2, size, size, UiTheme.sheen(alpha));
        });
    }

    private static Identifier upload(Look model) {
        int[] low = IconRaster.renderFront(model.icon(), PIXELS);
        int[] edge = low.clone();
        for (int row = 0; row < PIXELS; row++) {
            for (int column = 0; column < PIXELS; column++) {
                if ((low[row * PIXELS + column] >>> 24) != 0) continue;
                boolean near = false;
                for (int dy = -1; dy <= 1 && !near; dy++) for (int dx = -1; dx <= 1 && !near; dx++) {
                    int r = row + dy, c = column + dx;
                    if ((dx == 0) != (dy == 0) && r >= 0 && c >= 0 && r < PIXELS && c < PIXELS && (low[r * PIXELS + c] >>> 24) != 0) near = true;
                }
                if (near) edge[row * PIXELS + column] = OUTLINE;
            }
        }
        NativeImage image = new NativeImage(SIZE, SIZE, false);
        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column++) image.setColorArgb(column, row, edge[row / SCALE * PIXELS + column / SCALE]);
        }        Identifier id = Identifier.of("axelotol", "cosmetic_icons/" + model.id());
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> model.id(), image));
        return id;
    }
}
