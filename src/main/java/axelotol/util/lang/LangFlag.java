package axelotol.util.lang;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import axelotol.util.render.Render2D;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.EnumMap;

public final class LangFlag {
    private static final EnumMap<Language, Identifier> FLAGS = new EnumMap<>(Language.class);

    private LangFlag() {}

    public static void draw(Language language, float x, float y, float w, float h, float radius, int alpha) {
        if (w <= 0f || h <= 0f || alpha <= 2) return;
        float ratio = language == Language.EN ? 2f : language == Language.PL ? 1.6f : 1.5f;
        float fw = Math.min(w, h * ratio), fh = fw / ratio;
        float fx = x + (w - fw) * 0.5f, fy = y + (h - fh) * 0.5f;
        Identifier id = FLAGS.computeIfAbsent(language, LangFlag::bake);
        Render2D.textureSmooth(id, fx, fy, fw, fh, UiTheme.alpha(0xFFFFFFFF, alpha), radius);
        Ui.hairline(fx, fy, fw, fh, radius, UiTheme.sheen((int) (alpha * 0.18f)));
    }

    private static Identifier bake(Language language) {
        int w = 480, h = language == Language.EN ? 240 : language == Language.PL ? 300 : 320;
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (language == Language.EN) {
            g.setColor(new Color(0x012169));
            g.fillRect(0, 0, w, h);
            g.setStroke(new BasicStroke(h / 5f));
            g.setColor(Color.WHITE);
            g.drawLine(0, 0, w, h);
            g.drawLine(0, h, w, 0);
            g.setStroke(new BasicStroke(h / 15f));
            g.setColor(new Color(0xC8102E));
            g.drawLine(0, -4, w, h - 4);
            g.drawLine(0, h + 4, w, 4);
            g.setColor(Color.WHITE);
            g.fillRect(0, h / 3, w, h / 3);
            g.fillRect(w / 2 - h / 6, 0, h / 3, h);
            g.setColor(new Color(0xC8102E));
            g.fillRect(0, h * 2 / 5, w, h / 5);
            g.fillRect(w / 2 - h / 10, 0, h / 5, h);
        } else {
            int[] colors = switch (language) {
                case RU -> new int[]{0xFFFFFF, 0x0039A6, 0xD52B1E};
                case UA -> new int[]{0x0057B7, 0xFFD700};
                default -> new int[]{0xFFFFFF, 0xDC143C};
            };
            for (int i = 0; i < colors.length; i++) {
                g.setColor(new Color(colors[i]));
                int top = h * i / colors.length, bottom = h * (i + 1) / colors.length;
                g.fillRect(0, top, w, bottom - top);
            }
        }
        g.dispose();
        Identifier id = Identifier.of("axelotol", "flags/" + language.name().toLowerCase(java.util.Locale.ROOT));
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(image, "PNG", bytes);
            NativeImage nativeImage = NativeImage.read(new ByteArrayInputStream(bytes.toByteArray()));
            MinecraftClient.getInstance().getTextureManager().registerTexture(id,
                    new NativeImageBackedTexture(() -> "axelotol-language", nativeImage));
        } catch (IOException e) {
            throw new IllegalStateException("Could not create language flag", e);
        }
        return id;
    }
}
