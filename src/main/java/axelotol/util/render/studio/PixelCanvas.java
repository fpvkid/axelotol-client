package axelotol.util.render.studio;

import net.minecraft.client.texture.NativeImage;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

public final class PixelCanvas {
    public enum Symmetry {
        NONE("Нет"),
        X("X"),
        Y("Y"),
        XY("4x");

        public final String label;

        Symmetry(String label) {
            this.label = label;
        }

        public Symmetry next() {
            Symmetry[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    private static final int MAX_UNDO = 32;

    private int width;
    private int height;
    private int[] pixels;
    private final Deque<int[]> undoStack = new ArrayDeque<>();
    private final Deque<int[]> redoStack = new ArrayDeque<>();
    private boolean dirty;

    public PixelCanvas(int width, int height) {
        this.width = Math.max(1, Math.min(512, width));
        this.height = Math.max(1, Math.min(512, height));
        this.pixels = new int[this.width * this.height];
    }

    public PixelCanvas copy() {
        PixelCanvas clone = new PixelCanvas(width, height);
        System.arraycopy(pixels, 0, clone.pixels, 0, pixels.length);
        clone.dirty = this.dirty;
        return clone;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public boolean dirty() {
        return dirty;
    }

    public void clearDirty() {
        dirty = false;
    }

    public int get(int x, int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) return 0;
        return pixels[y * width + x];
    }

    public void setRaw(int x, int y, int argb) {
        if (x < 0 || y < 0 || x >= width || y >= height) return;
        pixels[y * width + x] = argb;
        dirty = true;
    }

    public void setPixel(int x, int y, int argb, Symmetry sym) {
        if (x < 0 || y < 0 || x >= width || y >= height) return;
        plot(x, y, argb);
        if (sym == Symmetry.X || sym == Symmetry.XY) {
            plot(width - 1 - x, y, argb);
        }
        if (sym == Symmetry.Y || sym == Symmetry.XY) {
            plot(x, height - 1 - y, argb);
        }
        if (sym == Symmetry.XY) {
            plot(width - 1 - x, height - 1 - y, argb);
        }
    }

    public void paintBrush(int cx, int cy, int brushSize, int argb, Symmetry sym) {
        if (brushSize <= 1) {
            setPixel(cx, cy, argb, sym);
            return;
        }
        int start = brushSize == 2 ? 0 : -(brushSize / 2);
        int end = start + brushSize - 1;
        for (int dy = start; dy <= end; dy++) {
            for (int dx = start; dx <= end; dx++) {
                setPixel(cx + dx, cy + dy, argb, sym);
            }
        }
    }

    public void drawBrushLine(int x0, int y0, int x1, int y1, int brushSize, int argb, Symmetry sym) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            paintBrush(x0, y0, brushSize, argb, sym);
            if (x0 == x1 && y0 == y1) break;
            int e2 = err * 2;
            if (e2 > -dy) {
                err -= dy;
                x0 += sx;
            }
            if (e2 < dx) {
                err += dx;
                y0 += sy;
            }
        }
    }

    private void plot(int x, int y, int argb) {
        if (x < 0 || y < 0 || x >= width || y >= height) return;
        int idx = y * width + x;
        if (pixels[idx] != argb) {
            pixels[idx] = argb;
            dirty = true;
        }
    }

    public void drawLine(int x0, int y0, int x1, int y1, int argb, Symmetry sym) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            setPixel(x0, y0, argb, sym);
            if (x0 == x1 && y0 == y1) break;
            int e2 = err * 2;
            if (e2 > -dy) {
                err -= dy;
                x0 += sx;
            }
            if (e2 < dx) {
                err += dx;
                y0 += sy;
            }
        }
    }

    public void floodFill(int startX, int startY, int replacement) {
        if (startX < 0 || startY < 0 || startX >= width || startY >= height) return;
        int target = get(startX, startY);
        if (target == replacement) return;
        pushUndo();
        int[] stackX = new int[width * height];
        int[] stackY = new int[width * height];
        int top = 0;
        stackX[top] = startX;
        stackY[top] = startY;
        top++;
        while (top > 0) {
            top--;
            int x = stackX[top];
            int y = stackY[top];
            if (x < 0 || y < 0 || x >= width || y >= height) continue;
            int idx = y * width + x;
            if (pixels[idx] != target) continue;
            pixels[idx] = replacement;
            dirty = true;
            if (x + 1 < width && pixels[idx + 1] == target && top < stackX.length) {
                stackX[top] = x + 1;
                stackY[top] = y;
                top++;
            }
            if (x - 1 >= 0 && pixels[idx - 1] == target && top < stackX.length) {
                stackX[top] = x - 1;
                stackY[top] = y;
                top++;
            }
            if (y + 1 < height && pixels[idx + width] == target && top < stackX.length) {
                stackX[top] = x;
                stackY[top] = y + 1;
                top++;
            }
            if (y - 1 >= 0 && pixels[idx - width] == target && top < stackX.length) {
                stackX[top] = x;
                stackY[top] = y - 1;
                top++;
            }
        }
    }

    public void addOutline(int outlineArgb) {
        pushUndo();
        int[] copy = pixels.clone();
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (((copy[y * width + x] >>> 24) & 0xFF) > 20) continue;
                boolean near = false;
                for (int[] d : dirs) {
                    int nx = x + d[0], ny = y + d[1];
                    if (nx >= 0 && ny >= 0 && nx < width && ny < height) {
                        if (((copy[ny * width + nx] >>> 24) & 0xFF) > 20) {
                            near = true;
                            break;
                        }
                    }
                }
                if (near) {
                    pixels[y * width + x] = outlineArgb;
                    dirty = true;
                }
            }
        }
    }

    public void adjustTint(int tintArgb, float strength) {
        pushUndo();
        float tr = ((tintArgb >> 16) & 0xFF) / 255f;
        float tg = ((tintArgb >> 8) & 0xFF) / 255f;
        float tb = (tintArgb & 0xFF) / 255f;
        float k = Math.max(0f, Math.min(1f, strength));
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            int a = (p >>> 24) & 0xFF;
            if (a == 0) continue;
            float r = ((p >> 16) & 0xFF) / 255f;
            float g = ((p >> 8) & 0xFF) / 255f;
            float b = (p & 0xFF) / 255f;
            float lum = 0.299f * r + 0.587f * g + 0.114f * b;
            float boost = Math.min(1.25f, lum * 1.15f + 0.08f);
            float nr = Math.min(1f, r * (1f - k) + tr * boost * k);
            float ng = Math.min(1f, g * (1f - k) + tg * boost * k);
            float nb = Math.min(1f, b * (1f - k) + tb * boost * k);
            pixels[i] = (a << 24) | ((int) (nr * 255f) << 16) | ((int) (ng * 255f) << 8) | (int) (nb * 255f);
        }
        dirty = true;
    }

    public void flipHorizontal() {
        pushUndo();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width / 2; x++) {
                int a = y * width + x;
                int b = y * width + (width - 1 - x);
                int tmp = pixels[a];
                pixels[a] = pixels[b];
                pixels[b] = tmp;
            }
        }
        dirty = true;
    }

    public void flipVertical() {
        pushUndo();
        for (int y = 0; y < height / 2; y++) {
            for (int x = 0; x < width; x++) {
                int a = y * width + x;
                int b = (height - 1 - y) * width + x;
                int tmp = pixels[a];
                pixels[a] = pixels[b];
                pixels[b] = tmp;
            }
        }
        dirty = true;
    }

    public void rotate90() {
        if (width != height) return;
        pushUndo();
        int[] next = new int[pixels.length];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                next[x * width + (width - 1 - y)] = pixels[y * width + x];
            }
        }
        pixels = next;
        dirty = true;
    }

    public void shift(int dx, int dy, boolean wrap) {
        if (dx == 0 && dy == 0) return;
        pushUndo();
        int[] next = new int[pixels.length];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int sx = x - dx;
                int sy = y - dy;
                if (wrap) {
                    sx = Math.floorMod(sx, width);
                    sy = Math.floorMod(sy, height);
                    next[y * width + x] = pixels[sy * width + sx];
                } else if (sx >= 0 && sy >= 0 && sx < width && sy < height) {
                    next[y * width + x] = pixels[sy * width + sx];
                }
            }
        }
        pixels = next;
        dirty = true;
    }

    public void clear() {
        pushUndo();
        Arrays.fill(pixels, 0);
        dirty = true;
    }

    public void resizeCentered(int newW, int newH) {
        int nw = Math.max(1, Math.min(512, newW));
        int nh = Math.max(1, Math.min(512, newH));
        if (nw == width && nh == height) return;
        int[] next = new int[nw * nh];
        int ox = (nw - width) / 2;
        int oy = (nh - height) / 2;
        for (int y = 0; y < height; y++) {
            int dy = y + oy;
            if (dy < 0 || dy >= nh) continue;
            for (int x = 0; x < width; x++) {
                int dx = x + ox;
                if (dx < 0 || dx >= nw) continue;
                next[dy * nw + dx] = pixels[y * width + x];
            }
        }
        undoStack.clear();
        redoStack.clear();
        width = nw;
        height = nh;
        pixels = next;
        dirty = true;
    }

    public void loadFrom(NativeImage img) {
        if (img == null) return;
        loadRegion(img, 0, 0, Math.min(512, img.getWidth()), Math.min(512, img.getHeight()));
    }

    public void loadRegion(NativeImage img, int srcX, int srcY, int regionW, int regionH) {
        if (img == null) return;
        int nw = Math.max(1, Math.min(512, regionW));
        int nh = Math.max(1, Math.min(512, regionH));
        this.width = nw;
        this.height = nh;
        this.pixels = new int[nw * nh];
        int imgW = img.getWidth();
        int imgH = img.getHeight();
        for (int y = 0; y < nh; y++) {
            int sy = srcY + y;
            if (sy < 0 || sy >= imgH) continue;
            for (int x = 0; x < nw; x++) {
                int sx = srcX + x;
                if (sx < 0 || sx >= imgW) continue;
                pixels[y * nw + x] = img.getColorArgb(sx, sy);
            }
        }
        undoStack.clear();
        redoStack.clear();
        dirty = false;
    }

    public void writeToImage(NativeImage dst, int dstX, int dstY) {
        if (dst == null) return;
        int dw = dst.getWidth();
        int dh = dst.getHeight();
        for (int y = 0; y < height; y++) {
            int ty = dstY + y;
            if (ty < 0 || ty >= dh) continue;
            for (int x = 0; x < width; x++) {
                int tx = dstX + x;
                if (tx < 0 || tx >= dw) continue;
                dst.setColorArgb(tx, ty, pixels[y * width + x]);
            }
        }
    }

    public NativeImage toNativeImage() {
        NativeImage img = new NativeImage(width, height, true);
        writeToImage(img, 0, 0);
        return img;
    }

    public void pushUndo() {
        undoStack.push(pixels.clone());
        while (undoStack.size() > MAX_UNDO) undoStack.removeLast();
        redoStack.clear();
    }

    public boolean undo() {
        if (undoStack.isEmpty()) return false;
        redoStack.push(pixels.clone());
        pixels = undoStack.pop();
        dirty = true;
        return true;
    }

    public boolean redo() {
        if (redoStack.isEmpty()) return false;
        undoStack.push(pixels.clone());
        pixels = redoStack.pop();
        dirty = true;
        return true;
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }
}
