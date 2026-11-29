package axelotol.screens.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import axelotol.util.ColorUtil;
import axelotol.util.render.Render2D;
import axelotol.util.render.icon.Pixels;
import axelotol.util.ui.Ease;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Brand {

    public static final String WORDMARK = "Axelotol";

    private static final String SOURCE = "/assets/axelotol/icon-f.png";
    private static final float MARGIN = 0.11f;

    private static final Identifier MICROSOFT = Identifier.of("axelotol", "textures/brands/microsoft.png");

    private static final Map<Integer, Identifier> BAKED = new ConcurrentHashMap<>();
    private static final Map<Integer, byte[]> READY_PNG = new ConcurrentHashMap<>();
    private static final Set<Integer> PENDING = ConcurrentHashMap.newKeySet();
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "axelotol-brand-mark");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY);
        return thread;
    });

    private static volatile BufferedImage master;

    private Brand() {}

    public static void mark(float x, float y, float size, float alpha) {
        float a = Ease.clamp01(alpha);
        if (a <= 0.004f || size <= 1f) return;

        float gs = Render2D.getFixedGuiScale();
        int pixels = Math.max(8, Math.round(size * gs));

        byte[] ready = READY_PNG.remove(pixels);
        if (ready != null) {
            registerNow(pixels, ready);
        }

        int tint = UiTheme.mix(UiTheme.accentLift(Math.round(a * 255f)), ColorUtil.applyAlpha(0xFFFFFFFF, a), 0.32f);
        Identifier id = BAKED.get(pixels);
        if (id == null) {
            bake(pixels);
            Identifier fallbackId = nearestBaked(pixels);
            if (fallbackId != null) {
                Render2D.textureSmooth(fallbackId, Ui.snap(x), Ui.snap(y), size, size, tint);
            } else {
                fallbackMark(x, y, size, Math.round(a * 255f));
            }
            return;
        }
        float drawn = pixels / gs;
        Render2D.textureSmooth(id, Ui.snap(x + (size - drawn) * 0.5f), Ui.snap(y + (size - drawn) * 0.5f),
                drawn, drawn, tint);
    }

    private static Identifier nearestBaked(int targetPixels) {
        Identifier best = null;
        int bestDiff = Integer.MAX_VALUE;
        for (Map.Entry<Integer, Identifier> entry : BAKED.entrySet()) {
            int diff = Math.abs(entry.getKey() - targetPixels);
            if (diff < bestDiff) {
                bestDiff = diff;
                best = entry.getValue();
            }
        }
        return best;
    }

    private static void fallbackMark(float x, float y, float size, int alpha) {
        if (alpha <= 2) return;
        float pad = size * 0.16f;
        float ix = x + pad;
        float iy = y + pad;
        float iw = size - pad * 2f;
        float ih = size - pad * 2f;
        float barW = Math.max(1.5f, iw * 0.22f);
        int col = UiTheme.accent(alpha);
        int colSoft = UiTheme.accentLift(alpha);
        Ui.fill(ix, iy, barW, ih, 1f, col);
        Ui.fill(ix + iw - barW, iy, barW, ih, 1f, col);
        int steps = 5;
        for (int i = 0; i < steps; i++) {
            float t = i / (float) (steps - 1);
            float sx = ix + barW * 0.6f + t * (iw - barW * 2.2f);
            float sy = iy + t * (ih - barW);
            Ui.fill(sx, sy, barW * 1.05f, barW, 0.8f, colSoft);
        }
    }

    public static void microsoftLogo(float x, float y, float size, int alpha) {
        if (alpha <= 2 || size <= 1f) return;
        float gs = Render2D.getFixedGuiScale();
        float drawn = Math.max(2f, Math.round(size * gs * 0.5f) * 2f) / gs;
        Render2D.textureSmooth(MICROSOFT, Ui.snap(x + (size - drawn) * 0.5f), Ui.snap(y + (size - drawn) * 0.5f),
                drawn, drawn, 0f, 0f, 46f / 216f, 1f, ColorUtil.applyAlpha(0xFFFFFFFF, alpha));
    }

    public static void microsoftLogoInRow(float x, float rowY, float rowHeight, float size, int alpha) {
        microsoftLogo(x, rowY + (rowHeight - size) * 0.5f, size, alpha);
    }

    public static void microsoftLogoInBox(float boxX, float boxY, float boxW, float boxH, float size, int alpha) {
        microsoftLogo(boxX + (boxW - size) * 0.5f, boxY + (boxH - size) * 0.5f, size, alpha);
    }

    private static void bake(int pixels) {
        if (!PENDING.add(pixels)) return;
        POOL.execute(() -> {
            try {
                BufferedImage source = master();
                if (source == null) return;
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                ImageIO.write(Pixels.box(source, pixels), "PNG", out);
                byte[] bytes = out.toByteArray();
                READY_PNG.put(pixels, bytes);
                upload(pixels, bytes);
            } catch (Exception failed) {
                PENDING.remove(pixels);
                System.out.println("[Axelotol] Логотип не подготовлен для " + pixels + "px: " + failed);
            }
        });
    }

    private static BufferedImage master() throws Exception {
        BufferedImage cached = master;
        if (cached != null) return cached;
        try (InputStream in = Brand.class.getResourceAsStream(SOURCE)) {
            if (in == null) return null;
            BufferedImage decoded = ImageIO.read(in);
            if (decoded == null) return null;
            BufferedImage argb = new BufferedImage(decoded.getWidth(), decoded.getHeight(),
                    BufferedImage.TYPE_INT_ARGB);
            Graphics2D convert = argb.createGraphics();
            convert.drawImage(decoded, 0, 0, null);
            convert.dispose();
            toLuminanceMask(argb);
            master = Pixels.cropSquare(argb, MARGIN);
            return master;
        }
    }

    private static void toLuminanceMask(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = image.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                if (a == 0) continue;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = argb & 0xFF;
                float luma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f;
                if (luma < 0.06f) {
                    image.setRGB(x, y, 0);
                    continue;
                }
                float boosted = Math.min(1.0f, (float) Math.pow((luma - 0.06f) / 0.94f, 0.58));
                int outA = Math.min(255, Math.round(a * Math.min(1.0f, boosted * 1.35f)));
                int v = Math.min(255, Math.round(boosted * 255f));
                image.setRGB(x, y, (outA << 24) | (v << 16) | (v << 8) | v);
            }
        }
    }

    private static void registerNow(int pixels, byte[] png) {
        if (BAKED.containsKey(pixels)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getTextureManager() == null) return;
        try (InputStream in = new ByteArrayInputStream(png)) {
            NativeImage image = NativeImage.read(in);
            Identifier id = Identifier.of("axelotol", "brand/mark_" + pixels);
            client.getTextureManager().registerTexture(id,
                    new NativeImageBackedTexture(() -> "axelotol-mark-" + pixels, image));
            BAKED.put(pixels, id);
        } catch (Exception failed) {
            PENDING.remove(pixels);
        }
    }

    private static void upload(int pixels, byte[] png) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        client.execute(() -> {
            READY_PNG.remove(pixels);
            registerNow(pixels, png);
        });
    }
}
