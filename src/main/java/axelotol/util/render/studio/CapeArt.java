package axelotol.util.render.studio;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;

public final class CapeArt {
    public static final int W = 40, H = 64, SCALE = 4;

    private CapeArt() {}

    public static BufferedImage read(Path file) throws IOException {
        if (Files.size(file) > 16L * 1024 * 1024) throw new IOException("PNG больше 16 МБ");
        try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
            if (in == null) throw new IOException("Не удалось открыть PNG");
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw new IOException("Файл не является PNG");
            ImageReader reader = readers.next();
            try {
                if (!reader.getFormatName().equalsIgnoreCase("png")) throw new IOException("Выбери файл PNG");
                reader.setInput(in, true, true);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (w < 1 || h < 1 || w > 4096 || h > 4096) throw new IOException("Размер PNG должен быть до 4096 × 4096");
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    public static BufferedImage crop(BufferedImage image, int x, int y, int w, int h) {
        if (w < 1 || h < 1 || x < 0 || y < 0 || x > image.getWidth() - w || y > image.getHeight() - h) {
            throw new IllegalArgumentException("Область выходит за границы изображения");
        }
        BufferedImage out = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        if (w == W && h == H) {
            int[] pixels = image.getRGB(x, y, w, h, null, 0, w);
            out.setRGB(0, 0, W, H, pixels, 0, W);
            return out;
        }
        Graphics2D g = out.createGraphics();
        g.setComposite(java.awt.AlphaComposite.Src);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(image, 0, 0, W, H, x, y, x + w, y + h, null);
        g.dispose();
        return out;
    }

    public static BufferedImage preview(BufferedImage image) {
        float scale = Math.min(1f, 1024f / Math.max(image.getWidth(), image.getHeight()));
        if (scale == 1f) return image;
        BufferedImage out = new BufferedImage(Math.max(1, Math.round(image.getWidth() * scale)),
                Math.max(1, Math.round(image.getHeight() * scale)), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image, 0, 0, out.getWidth(), out.getHeight(), null);
        g.dispose();
        return out;
    }

    public static BufferedImage atlas(BufferedImage front, BufferedImage back) {
        if (front.getWidth() != W || front.getHeight() != H || back.getWidth() != W || back.getHeight() != H) {
            throw new IllegalArgumentException("Размер стороны плаща должен быть 40 × 64");
        }
        BufferedImage out = new BufferedImage(64 * SCALE, 32 * SCALE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                out.setRGB(SCALE + x, SCALE + y, front.getRGB(x, y));
                out.setRGB(12 * SCALE + x, SCALE + y, back.getRGB(x, y));
            }
            for (int d = 0; d < SCALE; d++) {
                out.setRGB(d, SCALE + y, front.getRGB(0, y));
                out.setRGB(11 * SCALE + d, SCALE + y, front.getRGB(W - 1, y));
            }
        }
        for (int x = 0; x < W; x++) for (int d = 0; d < SCALE; d++) {
            out.setRGB(SCALE + x, d, front.getRGB(x, H - 1));
            out.setRGB(11 * SCALE + x, d, front.getRGB(x, 0));
        }
        return out;
    }

    public static BufferedImage face(BufferedImage atlas, boolean back) {
        int scale = atlas.getWidth() / 64;
        if (scale < 1 || atlas.getWidth() != 64 * scale || atlas.getHeight() != 32 * scale) {
            throw new IllegalArgumentException("Неверный размер текстуры плаща");
        }
        return crop(atlas, (back ? 12 : 1) * scale, scale, 10 * scale, 16 * scale);
    }
}
