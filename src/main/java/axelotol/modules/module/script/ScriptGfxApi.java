package axelotol.modules.module.script;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import axelotol.util.render.Render2D;
import axelotol.util.render.Render3D;
import axelotol.util.render.font.Fonts;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ScriptGfxApi {
    private static final Map<String, double[]> SERIES = new HashMap<>();
    private static final Map<String, Integer> SERIES_HEAD = new HashMap<>();
    private static final int SERIES_SIZE = 256;

    public void rect(double x, double y, double w, double h, double color) {
        Ui.fill((float) x, (float) y, (float) w, (float) h, 0f, rgb(color));
    }

    public void round(double x, double y, double w, double h, double radius, double color) {
        Ui.fill((float) x, (float) y, (float) w, (float) h, (float) radius, rgb(color));
    }

    public void outline(double x, double y, double w, double h, double radius, double thickness, double color) {
        Ui.outline((float) x, (float) y, (float) w, (float) h, (float) radius, (float) thickness, rgb(color));
    }

    public void hairline(double x, double y, double w, double h, double radius, double color) {
        Ui.hairline((float) x, (float) y, (float) w, (float) h, (float) radius, rgb(color));
    }

    public void gradient(double x, double y, double w, double h, double radius, double top, double bottom) {
        Ui.gradientV((float) x, (float) y, (float) w, (float) h, (float) radius, rgb(top), rgb(bottom));
    }

    public void shadow(double x, double y, double w, double h, double radius, int alpha) {
        Ui.shadow((float) x, (float) y, (float) w, (float) h, (float) radius, alpha);
    }

    public void softShadow(double x, double y, double w, double h, double radius, int alpha, double spread) {
        Ui.softShadow((float) x, (float) y, (float) w, (float) h, (float) radius, alpha, (float) spread);
    }

    public void glow(double x, double y, double w, double h, double radius, double color, double strength) {
        Ui.glow((float) x, (float) y, (float) w, (float) h, (float) radius, rgb(color), (float) strength);
    }

    public void card(double x, double y, double w, double h, double radius, int alpha) {
        Ui.card((float) x, (float) y, (float) w, (float) h, (float) radius, alpha);
    }

    public void plate(double x, double y, double w, double h, double radius, int alpha) {
        Ui.plate((float) x, (float) y, (float) w, (float) h, (float) radius, alpha);
    }

    public void inset(double x, double y, double w, double h, double radius, int alpha) {
        Ui.inset((float) x, (float) y, (float) w, (float) h, (float) radius, alpha);
    }

    public void glass(double x, double y, double w, double h, double radius, int alpha) {
        Ui.glass((float) x, (float) y, (float) w, (float) h, (float) radius, alpha);
    }

    public void chip(double x, double y, double w, double h, double radius, int alpha, double accent) {
        Ui.chip((float) x, (float) y, (float) w, (float) h, (float) radius, alpha, (float) accent);
    }

    public void keycap(double x, double y, double w, double h, double radius, double pressed, int alpha) {
        Ui.keycap((float) x, (float) y, (float) w, (float) h, (float) radius, (float) pressed, alpha);
    }

    public void divider(double x, double y, double w, int alpha) {
        Ui.divider((float) x, (float) y, (float) w, alpha);
    }

    public void dot(double centerX, double centerY, double diameter, double color) {
        Ui.dot((float) centerX, (float) centerY, (float) diameter, rgb(color));
    }

    public void bar(double x, double y, double w, double h, double progress, int alpha) {
        Ui.progressBar((float) x, (float) y, (float) w, (float) h, (float) progress, alpha);
    }

    public void meter(double x, double y, double w, double h, double progress, double color, int alpha) {
        Ui.meter((float) x, (float) y, (float) w, (float) h, (float) progress, rgb(color), alpha);
    }

    public void blur(double x, double y, double w, double h, double blurRadius, double radius, double tint) {
        Render2D.blur((float) x, (float) y, (float) w, (float) h, (float) blurRadius, (float) radius, rgb(tint));
    }

    public void arc(double centerX, double centerY, double size, double thickness, double degrees,
                    double rotation, double color) {
        Render2D.arc((float) centerX, (float) centerY, (float) size, (float) thickness,
                (float) degrees, (float) rotation, rgb(color));
    }

    public void ring(double centerX, double centerY, double size, double thickness, double color) {
        Render2D.arc((float) centerX, (float) centerY, (float) size, (float) thickness, 360f, 0f, rgb(color));
    }

    public void line(double x1, double y1, double x2, double y2, double thickness, double color) {
        float width = (float) Math.max(0.3, thickness);
        int packed = rgb(color);
        double dx = x2 - x1, dy = y2 - y1;
        double length = Math.hypot(dx, dy);
        if (length < 0.05) {
            Ui.fill((float) x1 - width / 2f, (float) y1 - width / 2f, width, width, width / 2f, packed);
            return;
        }
        int steps = (int) Math.min(512, Math.max(1, length / (width * 0.4)));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            Ui.fill((float) (x1 + dx * t) - width / 2f, (float) (y1 + dy * t) - width / 2f,
                    width, width, width / 2f, packed);
        }
    }

    public void poly(org.mozilla.javascript.NativeArray points, double thickness, double color) {
        if (points == null) return;
        int length = (int) points.getLength();
        if (length < 4) return;
        for (int i = 0; i + 3 < length; i += 2) {
            line(number(points, i), number(points, i + 1), number(points, i + 2), number(points, i + 3),
                    thickness, color);
        }
    }

    private static double number(org.mozilla.javascript.NativeArray array, int index) {
        Object value = array.get(index);
        return value instanceof Number num ? num.doubleValue() : 0;
    }

    public void icon(String name, double x, double y, double size, double color) {
        Icon glyph = glyph(name);
        if (glyph != null) glyph.draw((float) x, (float) y, (float) size, rgb(color));
    }

    public void iconCentered(String name, double centerX, double centerY, double size, double color) {
        Icon glyph = glyph(name);
        if (glyph != null) glyph.drawCentered((float) centerX, (float) centerY, (float) size, rgb(color));
    }

    public void iconSpinning(String name, double centerX, double centerY, double size, double color, double degrees) {
        Icon glyph = glyph(name);
        if (glyph != null) glyph.drawSpinning((float) centerX, (float) centerY, (float) size, rgb(color), (float) degrees);
    }

    public void text(String value, double x, double y, double size, double color) {
        Ui.text(value, (float) x, (float) y, (float) size, rgb(color));
    }

    public void textCenter(String value, double centerX, double y, double size, double color) {
        Ui.textCentered(value, (float) centerX, (float) y, (float) size, rgb(color));
    }

    public void textRight(String value, double right, double y, double size, double color) {
        Ui.textRight(value, (float) right, (float) y, (float) size, rgb(color));
    }

    public void bold(String value, double x, double y, double size, double color) {
        Fonts.BOLD.draw(value, (float) x, (float) y, Ui.size((float) size), rgb(color));
    }

    public void title(String value, double x, double y, double size, double color) {
        Ui.title(value, (float) x, (float) y, (float) size, rgb(color));
    }

    public void code(String value, double x, double y, double size, double color) {
        Fonts.CODE.draw(value, (float) x, (float) y, Ui.size((float) size), rgb(color));
    }

    public void caps(String value, double x, double rowY, double rowHeight, double size, double color) {
        Ui.caps(value, (float) x, (float) rowY, (float) rowHeight, (float) size, rgb(color));
    }

    public double width(String value, double size) {
        return Ui.textWidth(value, (float) size);
    }

    public double height(double size) {
        return Ui.textHeight((float) size);
    }

    public String clip(String value, double maxWidth, double size) {
        return Ui.clip(value, (float) maxWidth, (float) size);
    }

    public List<String> wrap(String value, double maxWidth, double size, int limit) {
        return Ui.wrap(value, (float) maxWidth, (float) size, limit);
    }

    public void box3(double x, double y, double z, double w, double h, double d,
                     double color, double thickness, boolean line, boolean fill) {
        Render3D.drawBox(x, y, z, w, h, d, rgb(color), (float) thickness, line, fill);
    }

    public void blockBox(double x, double y, double z, double color, double thickness, boolean fill) {
        Render3D.drawBox(Math.floor(x), Math.floor(y), Math.floor(z), 1, 1, 1,
                rgb(color), (float) thickness, true, fill);
    }

    public void entityBox(Entity entity, double color, double thickness, boolean line, boolean fill) {
        if (entity == null) return;
        Box box = entity.getBoundingBox();
        Render3D.drawBox(box.minX, box.minY, box.minZ, box.maxX - box.minX, box.maxY - box.minY,
                box.maxZ - box.minZ, rgb(color), (float) thickness, line, fill);
    }

    public void esp(Entity entity, double color, double thickness, boolean line, boolean fill) {
        Render3D.drawEntityESP(entity, rgb(color), (float) thickness, line, fill);
    }

    public void line3(double x1, double y1, double z1, double x2, double y2, double z2,
                      double thickness, double color) {
        Render3D.drawLine(x1, y1, z1, x2, y2, z2, (float) thickness, rgb(color));
    }

    public void circle3(double x, double y, double z, double radius, int segments, double color) {
        Render3D.drawCircle(x, y, z, radius, Math.max(3, segments), rgb(color));
    }

    public void text3(String value, double x, double y, double z, double size, double color) {
        Render3D.drawText(value, x, y, z, size, rgb(color));
    }

    public void tracer(Entity entity, double color, double thickness) {
        if (entity == null || net.minecraft.client.MinecraftClient.getInstance().player == null) return;
        var player = net.minecraft.client.MinecraftClient.getInstance().player;
        Vec3d start = player.getEyePos().add(player.getRotationVec(Render3D.lastTickDelta).multiply(0.4));
        Vec3d end = entity.getBoundingBox().getCenter();
        Render3D.drawLine(start.x, start.y, start.z, end.x, end.y, end.z, (float) thickness, rgb(color));
    }

    public void series(String name, double value) {
        double[] data = SERIES.computeIfAbsent(name, key -> new double[SERIES_SIZE]);
        int head = SERIES_HEAD.getOrDefault(name, 0);
        data[head % SERIES_SIZE] = value;
        SERIES_HEAD.put(name, head + 1);
    }

    public void graph(String name, double x, double y, double w, double h, double color) {
        double[] data = SERIES.get(name);
        if (data == null) return;
        int filled = Math.min(SERIES_SIZE, SERIES_HEAD.getOrDefault(name, 0));
        if (filled < 2) return;
        int start = Math.max(0, SERIES_HEAD.get(name) - filled);
        double low = Double.MAX_VALUE, high = -Double.MAX_VALUE;
        for (int i = 0; i < filled; i++) {
            double value = data[(start + i) % SERIES_SIZE];
            low = Math.min(low, value);
            high = Math.max(high, value);
        }
        double span = high - low < 1.0E-6 ? 1.0 : high - low;
        int packed = rgb(color);
        Ui.hairline((float) x, (float) (y + h), (float) w, 0.5f, 0f, UiTheme.lineSoft(90));
        double stepX = w / (filled - 1);
        double prevX = x, prevY = y + h - (data[start % SERIES_SIZE] - low) / span * h;
        for (int i = 1; i < filled; i++) {
            double value = data[(start + i) % SERIES_SIZE];
            double pointX = x + stepX * i;
            double pointY = y + h - (value - low) / span * h;
            line(prevX, prevY, pointX, pointY, 0.8, packed);
            prevX = pointX;
            prevY = pointY;
        }
    }

    public double seriesLast(String name) {
        double[] data = SERIES.get(name);
        int head = SERIES_HEAD.getOrDefault(name, 0);
        return data == null || head == 0 ? 0 : data[(head - 1) % SERIES_SIZE];
    }

    public double seriesAvg(String name) {
        double[] data = SERIES.get(name);
        int filled = Math.min(SERIES_SIZE, SERIES_HEAD.getOrDefault(name, 0));
        if (data == null || filled == 0) return 0;
        int start = Math.max(0, SERIES_HEAD.get(name) - filled);
        double total = 0;
        for (int i = 0; i < filled; i++) total += data[(start + i) % SERIES_SIZE];
        return total / filled;
    }

    public void seriesClear(String name) {
        SERIES.remove(name);
        SERIES_HEAD.remove(name);
    }

    public int color(int red, int green, int blue, int alpha) {
        return (clampByte(alpha) << 24) | (clampByte(red) << 16) | (clampByte(green) << 8) | clampByte(blue);
    }

    public int hsb(double hue, double saturation, double brightness, int alpha) {
        int base = java.awt.Color.HSBtoRGB((float) hue, (float) clamp01(saturation), (float) clamp01(brightness));
        return (clampByte(alpha) << 24) | (base & 0x00FFFFFF);
    }

    public int withAlpha(double color, int alpha) {
        return UiTheme.alpha(rgb(color), clampByte(alpha));
    }

    public int mix(double from, double to, double delta) {
        return UiTheme.mix(rgb(from), rgb(to), (float) delta);
    }

    public int scale(double color, double factor) {
        return UiTheme.scale(rgb(color), (float) factor);
    }

    public int rainbow(double periodMs, double offset) {
        double period = Math.max(50.0, periodMs);
        double hue = ((System.currentTimeMillis() % (long) period) / period + offset) % 1.0;
        return hsb(hue, 0.65, 1.0, 255);
    }

    public int fade(double color, double factor) {
        int packed = rgb(color);
        int alpha = (int) (((packed >> 24) & 0xFF) * clamp01(factor));
        return UiTheme.alpha(packed, alpha);
    }

    static int rgb(double value) {
        if (Double.isNaN(value)) return 0xFFFFFFFF;
        return (int) (((long) value) & 0xFFFFFFFFL);
    }

    private static int clampByte(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private static double clamp01(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private static Icon glyph(String name) {
        if (name == null || name.isBlank()) return null;
        try {
            return Icon.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public List<String> icons() {
        List<String> names = new ArrayList<>();
        for (Icon icon : Icon.values()) names.add(icon.name());
        return names;
    }
}
