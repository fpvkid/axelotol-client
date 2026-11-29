package axelotol.modules.impl.render.skytracker;

final class SkyMath {
    private SkyMath() {}

    static boolean contains(double above, double distanceSq, double height, double range, boolean tracked) {
        double floor = tracked ? Math.max(1.0, height - 0.5) : height;
        double reach = tracked ? range + 1.5 : range;
        return above >= floor && distanceSq <= reach * reach;
    }

    static float bearing(double dx, double dz, float yaw) {
        return wrap((float) -Math.toDegrees(Math.atan2(dx, dz)) - yaw);
    }

    static float wrap(float angle) {
        float result = angle % 360f;
        if (result >= 180f) result -= 360f;
        if (result < -180f) result += 360f;
        return result;
    }

    static boolean closer(double candidate, double current) {
        return candidate < current * 0.85;
    }

    static boolean overhead(double horizontalSq, boolean retained) {
        return horizontalSq < (retained ? 2.25 : 1.0);
    }
}
