package axelotol.modules.impl.combat.kkkshkea.rotations;

final class SnapMotion {
    private float yawSpeed, pitchSpeed;

    void reset() {
        yawSpeed = pitchSpeed = 0f;
    }

    float[] step(float yawGap, float pitchGap, int ticksLeft, boolean attacking) {
        yawSpeed = advance(yawGap, yawSpeed, attacking ? 110f : 48f, attacking ? 32f : 12f, ticksLeft, attacking);
        pitchSpeed = advance(pitchGap, pitchSpeed, attacking ? 65f : 30f, attacking ? 20f : 8f, ticksLeft, attacking);
        return new float[] {yawSpeed, pitchSpeed};
    }

    private static float advance(float gap, float speed, float limit, float acceleration, int ticksLeft, boolean attacking) {
        float distance = Math.abs(gap);
        if (distance < 1e-5f) return 0f;
        float desired = Math.copySign(Math.min(limit, (float) Math.sqrt(2f * acceleration * distance)), gap);
        float next = speed + Math.max(-acceleration, Math.min(acceleration, desired - speed));
        if (attacking) {
            float needed = Math.min(limit, distance / Math.max(1, ticksLeft));
            if (next * gap <= 0f || Math.abs(next) < needed) next = Math.copySign(needed, gap);
        }
        if (next * gap <= 0f) return 0f;
        return Math.copySign(Math.min(distance, Math.min(limit, Math.abs(next))), gap);
    }
}
