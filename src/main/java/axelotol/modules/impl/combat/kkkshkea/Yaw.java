package axelotol.modules.impl.combat.kkkshkea;

final class Yaw {
    private Yaw() {}

    static float unwrap(float previous, float next) {
        float delta = (next - previous) % 360f;
        if (delta >= 180f) delta -= 360f;
        if (delta < -180f) delta += 360f;
        return previous + delta;
    }
}
