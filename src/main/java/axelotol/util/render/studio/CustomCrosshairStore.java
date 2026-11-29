package axelotol.util.render.studio;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import axelotol.util.config.storage.AxelotolPaths;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class CustomCrosshairStore {
    public static final Identifier TEXTURE_ID = Identifier.of("axelotol", "studio/custom_crosshair");
    public static final String[] PRESET_NAMES = {"Крест", "Точка", "Ромб", "X-прицел", "Кольцо", "Сердце", "Пусто"};

    private static PixelCanvas canvas;
    private static NativeImageBackedTexture gpuTexture;
    private static boolean loaded;

    private CustomCrosshairStore() {}

    public static PixelCanvas canvas() {
        ensureLoaded();
        return canvas;
    }

    public static void ensureLoaded() {
        if (loaded && canvas != null) return;
        loaded = true;
        canvas = new PixelCanvas(21, 21);
        Path file = AxelotolPaths.customCrosshair();
        if (Files.isRegularFile(file)) {
            try (InputStream in = Files.newInputStream(file); NativeImage img = NativeImage.read(in)) {
                canvas.loadFrom(img);
                upload();
                return;
            } catch (Exception ignored) {
            }
        }
        applyPreset(canvas, 0);
        canvas.clearDirty();
        upload();
    }

    public static void ensureUploaded() {
        ensureLoaded();
        if (gpuTexture == null || gpuTexture.getGlTexture() == null || gpuTexture.getGlTexture().isClosed()) {
            upload();
        }
    }

    public static void upload() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getTextureManager() == null || canvas == null) return;
        try {
            NativeImage img = canvas.toNativeImage();
            if (gpuTexture != null && gpuTexture.getImage() != null
                    && gpuTexture.getImage().getWidth() == img.getWidth()
                    && gpuTexture.getImage().getHeight() == img.getHeight()) {
                gpuTexture.setImage(img);
                gpuTexture.upload();
            } else {
                if (gpuTexture != null) {
                    try {
                        gpuTexture.close();
                    } catch (Exception ignored) {
                    }
                }
                gpuTexture = new NativeImageBackedTexture(() -> "axelotol:custom_crosshair", img);
                gpuTexture.upload();
                mc.getTextureManager().registerTexture(TEXTURE_ID, gpuTexture);
            }
        } catch (Exception ignored) {
        }
    }

    public static boolean save() {
        ensureLoaded();
        upload();
        Path file = AxelotolPaths.customCrosshair();
        AxelotolPaths.ensureDirectory(file.getParent());
        try (NativeImage img = canvas.toNativeImage()) {
            img.writeTo(file);
            canvas.clearDirty();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void applyPreset(PixelCanvas target, int presetIndex) {
        if (target == null) return;
        target.clear();
        int w = target.width();
        int h = target.height();
        int cx = w / 2;
        int cy = h / 2;
        int white = 0xFFFFFFFF;
        int accent = 0xFFE8E8ED;
        int rose = 0xFFFF6B81;
        int dark = 0xCC0C0C0E;
        int idx = Math.floorMod(presetIndex, PRESET_NAMES.length);
        switch (idx) {
            case 0 -> {
                int len = Math.max(3, w / 4);
                int gap = Math.max(2, w / 8);
                for (int i = gap; i < gap + len; i++) {
                    target.setRaw(cx + i, cy, white);
                    target.setRaw(cx - i, cy, white);
                    target.setRaw(cx, cy + i, white);
                    target.setRaw(cx, cy - i, white);
                }
                target.setRaw(cx, cy, white);
                target.addOutline(dark);
            }
            case 1 -> {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (Math.abs(dx) + Math.abs(dy) <= 1) target.setRaw(cx + dx, cy + dy, white);
                    }
                }
                target.addOutline(dark);
            }
            case 2 -> {
                int r = Math.max(3, w / 4);
                for (int i = 0; i <= r; i++) {
                    target.setRaw(cx + i, cy - r + i, accent);
                    target.setRaw(cx - i, cy - r + i, accent);
                    target.setRaw(cx + i, cy + r - i, accent);
                    target.setRaw(cx - i, cy + r - i, accent);
                }
                target.setRaw(cx, cy, white);
                target.addOutline(dark);
            }
            case 3 -> {
                int len = Math.max(3, w / 4);
                for (int i = 2; i <= len + 1; i++) {
                    target.setRaw(cx + i, cy + i, white);
                    target.setRaw(cx - i, cy + i, white);
                    target.setRaw(cx + i, cy - i, white);
                    target.setRaw(cx - i, cy - i, white);
                }
                target.setRaw(cx, cy, white);
                target.addOutline(dark);
            }
            case 4 -> {
                double r = Math.max(4.0, w * 0.27);
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        double d = Math.hypot(x - cx, y - cy);
                        if (Math.abs(d - r) < 0.6) target.setRaw(x, y, white);
                    }
                }
                target.setRaw(cx, cy, white);
                target.addOutline(dark);
            }
            case 5 -> {
                String[] heart = {
                        ".XX.XX.",
                        "XXXXXXX",
                        "XXXXXXX",
                        ".XXXXX.",
                        "..XXX..",
                        "...X..."
                };
                int ox = cx - 3;
                int oy = cy - 3;
                for (int r = 0; r < heart.length; r++) {
                    for (int c = 0; c < heart[r].length(); c++) {
                        if (heart[r].charAt(c) == 'X') target.setRaw(ox + c, oy + r, rose);
                    }
                }
                target.addOutline(dark);
            }
            default -> {
            }
        }
    }
}
