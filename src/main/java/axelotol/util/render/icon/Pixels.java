package axelotol.util.render.icon;

import java.awt.image.BufferedImage;

public final class Pixels {

    private Pixels() {}

    public static BufferedImage box(BufferedImage source, int target) {
        int sw = source.getWidth();
        int sh = source.getHeight();
        if (sw == target && sh == target) return source;
        int[] pixels = source.getRGB(0, 0, sw, sh, null, 0, sw);
        BufferedImage result = new BufferedImage(target, target, BufferedImage.TYPE_INT_ARGB);
        int[] row = new int[target];
        double dx = sw / (double) target;
        double dy = sh / (double) target;
        for (int y = 0; y < target; y++) {
            double top = y * dy;
            double bottom = (y + 1) * dy;
            for (int x = 0; x < target; x++) {
                double left = x * dx;
                double right = (x + 1) * dx;
                double weight = 0d, red = 0d, green = 0d, blue = 0d;
                for (int sy = (int) top; sy < Math.min(sh, (int) Math.ceil(bottom)); sy++) {
                    int base = sy * sw;
                    double coverageY = Math.min(bottom, sy + 1d) - Math.max(top, sy);
                    for (int sx = (int) left; sx < Math.min(sw, (int) Math.ceil(right)); sx++) {
                        int pixel = pixels[base + sx];
                        double coverageX = Math.min(right, sx + 1d) - Math.max(left, sx);
                        double a = (pixel >>> 24) * coverageX * coverageY;
                        weight += a;
                        red += ((pixel >> 16) & 0xFF) * a;
                        green += ((pixel >> 8) & 0xFF) * a;
                        blue += (pixel & 0xFF) * a;
                    }
                }
                if (weight == 0d) {
                    row[x] = 0;
                    continue;
                }
                row[x] = ((int) Math.round(weight / (dx * dy)) << 24)
                        | ((int) Math.round(red / weight) << 16)
                        | ((int) Math.round(green / weight) << 8)
                        | (int) Math.round(blue / weight);
            }
            result.setRGB(0, y, target, 1, row, 0, target);
        }
        return result;
    }

    public static BufferedImage cropSquare(BufferedImage source, float margin) {
        int w = source.getWidth();
        int h = source.getHeight();
        int[] pixels = source.getRGB(0, 0, w, h, null, 0, w);
        int minX = w;
        int minY = h;
        int maxX = -1;
        int maxY = -1;
        for (int y = 0; y < h; y++) {
            int base = y * w;
            for (int x = 0; x < w; x++) {
                if ((pixels[base + x] >>> 24) <= 10) continue;
                if (x < minX) minX = x;
                if (x > maxX) maxX = x;
                if (y < minY) minY = y;
                if (y > maxY) maxY = y;
            }
        }
        if (maxX < minX || maxY < minY) return source;

        int side = Math.round(Math.max(maxX - minX + 1, maxY - minY + 1) * (1f + margin * 2f));
        BufferedImage result = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        int offX = Math.floorDiv(minX + maxX + 1 - side, 2);
        int offY = Math.floorDiv(minY + maxY + 1 - side, 2);
        int[] row = new int[side];
        for (int y = 0; y < side; y++) {
            int sy = offY + y;
            if (sy < 0 || sy >= h) {
                result.setRGB(0, y, side, 1, new int[side], 0, side);
                continue;
            }
            int base = sy * w;
            for (int x = 0; x < side; x++) {
                int sx = offX + x;
                row[x] = sx < 0 || sx >= w ? 0 : pixels[base + sx];
            }
            result.setRGB(0, y, side, 1, row, 0, side);
        }
        return result;
    }
}
