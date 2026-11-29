package axelotol.modules.module.script;

import axelotol.util.ui.UiTheme;

public final class ScriptColorApi {
    public int rgb(int r, int g, int b) {
        return rgba(r, g, b, 255);
    }

    public int rgba(int r, int g, int b, int a) {
        return (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    public int argb(int a, int r, int g, int b) {
        return rgba(r, g, b, a);
    }

    public int hex(String text) {
        if (text == null || text.isBlank()) return 0xFFFFFFFF;
        String s = text.trim();
        if (s.startsWith("#")) s = s.substring(1);
        else if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
        try {
            if (s.length() == 3) {
                int r = Integer.parseInt(s.substring(0, 1), 16) * 17;
                int g = Integer.parseInt(s.substring(1, 2), 16) * 17;
                int b = Integer.parseInt(s.substring(2, 3), 16) * 17;
                return rgba(r, g, b, 255);
            }
            if (s.length() == 6) {
                return (int) (0xFF000000L | Long.parseLong(s, 16));
            }
            if (s.length() == 8) {
                return (int) Long.parseLong(s, 16);
            }
        } catch (Exception ignored) {
        }
        return 0xFFFFFFFF;
    }

    public String toHex(double color) {
        return String.format("#%08X", toInt(color));
    }

    public int hsv(double h, double s, double v) {
        return hsva(h, s, v, 255);
    }

    public int hsva(double h, double s, double v, int a) {
        float hue = (float) (h - Math.floor(h));
        float sat = (float) Math.max(0.0, Math.min(1.0, s));
        float val = (float) Math.max(0.0, Math.min(1.0, v));
        int rgb = java.awt.Color.HSBtoRGB(hue, sat, val) & 0x00FFFFFF;
        return (clamp(a) << 24) | rgb;
    }

    public int rainbow(double periodMs, double offset) {
        double p = Math.max(100.0, periodMs);
        double hue = ((System.currentTimeMillis() % (long) p) / p + offset) % 1.0;
        return hsv(hue, 0.8, 1.0);
    }

    public int lerp(double from, double to, double t) {
        double k = Math.max(0.0, Math.min(1.0, t));
        int c1 = toInt(from);
        int c2 = toInt(to);
        int a = (int) Math.round(alphaOf(c1) + (alphaOf(c2) - alphaOf(c1)) * k);
        int r = (int) Math.round(red(c1) + (red(c2) - red(c1)) * k);
        int g = (int) Math.round(green(c1) + (green(c2) - green(c1)) * k);
        int b = (int) Math.round(blue(c1) + (blue(c2) - blue(c1)) * k);
        return rgba(r, g, b, a);
    }

    public int alpha(double color, int alpha) {
        return (clamp(alpha) << 24) | (toInt(color) & 0x00FFFFFF);
    }

    public int opacity(double color, double factor) {
        int c = toInt(color);
        int a = (int) Math.round(alphaOf(c) * Math.max(0.0, Math.min(1.0, factor)));
        return (clamp(a) << 24) | (c & 0x00FFFFFF);
    }

    public int brighten(double color, double factor) {
        int c = toInt(color);
        double k = Math.max(0.0, Math.min(1.0, factor));
        int r = (int) Math.round(red(c) + (255 - red(c)) * k);
        int g = (int) Math.round(green(c) + (255 - green(c)) * k);
        int b = (int) Math.round(blue(c) + (255 - blue(c)) * k);
        return rgba(r, g, b, alphaOf(c));
    }

    public int darken(double color, double factor) {
        int c = toInt(color);
        double k = 1.0 - Math.max(0.0, Math.min(1.0, factor));
        return rgba((int) Math.round(red(c) * k), (int) Math.round(green(c) * k), (int) Math.round(blue(c) * k), alphaOf(c));
    }

    public int red(double color) {
        return (toInt(color) >>> 16) & 0xFF;
    }

    public int green(double color) {
        return (toInt(color) >>> 8) & 0xFF;
    }

    public int blue(double color) {
        return toInt(color) & 0xFF;
    }

    public int alphaOf(double color) {
        return (toInt(color) >>> 24) & 0xFF;
    }

    public int themeAccent(int alpha) {
        return UiTheme.accent(clamp(alpha));
    }

    public int themeText(int alpha) {
        return UiTheme.text(clamp(alpha));
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    private static int toInt(double value) {
        if (Double.isNaN(value)) return 0xFFFFFFFF;
        return (int) (((long) value) & 0xFFFFFFFFL);
    }
}
