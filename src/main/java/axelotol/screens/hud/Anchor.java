package axelotol.screens.hud;

public enum Anchor {
    TOP_LEFT(0f, 0f), TOP(0.5f, 0f), TOP_RIGHT(1f, 0f),
    LEFT(0f, 0.5f), CENTER(0.5f, 0.5f), RIGHT(1f, 0.5f),
    BOTTOM_LEFT(0f, 1f), BOTTOM(0.5f, 1f), BOTTOM_RIGHT(1f, 1f);

    private static final Anchor[] GRID = values();

    public final float ax, ay;

    Anchor(float ax, float ay) {
        this.ax = ax;
        this.ay = ay;
    }

    public boolean rtl() {
        return ax == 1f;
    }

    public boolean bottom() {
        return ay == 1f;
    }

    public float x(float screenW, float w, float offset) {
        if (ax == 0f) return offset;
        if (ax == 1f) return screenW - w - offset;
        return (screenW - w) * 0.5f + offset;
    }

    public float y(float screenH, float h, float offset) {
        if (ay == 0f) return offset;
        if (ay == 1f) return screenH - h - offset;
        return (screenH - h) * 0.5f + offset;
    }

    public float offsetX(float screenW, float w, float x) {
        if (ax == 0f) return x;
        if (ax == 1f) return screenW - w - x;
        return x - (screenW - w) * 0.5f;
    }

    public float offsetY(float screenH, float h, float y) {
        if (ay == 0f) return y;
        if (ay == 1f) return screenH - h - y;
        return y - (screenH - h) * 0.5f;
    }

    public float resizeY(float offset, float from, float to) {
        return offset + (to - from) * (bottom() ? -ay : ay);
    }

    public static Anchor nearest(float x, float y, float w, float h, float screenW, float screenH) {
        return of(zone((x + w * 0.5f) / Math.max(1f, screenW)),
                zone((y + h * 0.5f) / Math.max(1f, screenH)));
    }

    private static final float EDGE_ZONE = 0.37f;

    private static int zone(float t) {
        if (t < EDGE_ZONE) return 0;
        return t > 1f - EDGE_ZONE ? 2 : 1;
    }

    public static Anchor of(int col, int row) {
        return GRID[row * 3 + col];
    }

    public int col() {
        return ax == 0f ? 0 : ax == 1f ? 2 : 1;
    }

    public int row() {
        return ay == 0f ? 0 : ay == 1f ? 2 : 1;
    }

    public static Anchor byName(String name, Anchor fallback) {
        for (Anchor value : GRID) {
            if (value.name().equals(name)) return value;
        }
        return fallback;
    }
}
