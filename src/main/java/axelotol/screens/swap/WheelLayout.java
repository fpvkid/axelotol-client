package axelotol.screens.swap;

final class WheelLayout {
    static final float RADIUS = 74f;

    private WheelLayout() {}

    static float x(int slot, float scale) {
        return (float) Math.sin(slot * Math.PI / 4d) * RADIUS * scale;
    }

    static float y(int slot, float scale) {
        return -(float) Math.cos(slot * Math.PI / 4d) * RADIUS * scale;
    }

    static int pick(float dx, float dy, float scale) {
        float distance = (dx * dx + dy * dy) / (scale * scale);
        if (distance < 30f * 30f || distance > 108f * 108f) return -1;
        double angle = Math.atan2(dx, -dy);
        return Math.floorMod((int) Math.floor(angle / (Math.PI / 4d) + 0.5d), 8);
    }
}
