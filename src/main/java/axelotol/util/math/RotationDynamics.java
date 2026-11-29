package axelotol.util.math;

import net.minecraft.util.math.MathHelper;

import java.util.concurrent.ThreadLocalRandom;

public final class RotationDynamics {

    private static float ouSpeed;
    private static float ouSpeedSlow;
    private static float ouYaw;
    private static float ouPitch;
    private static float momentumScalar;
    private static float ouCross;
    private static long lastPulseMs;

    private static double phaseA;
    private static double phaseB;
    private static double phaseC;

    private static int burstTicksRemaining;
    private static float burstMultiplier = 1f;

    private static float fatigue;
    private static int microHesitationTicks;
    private static int plateauTicks;
    private static float plateauMul = 1f;

    private RotationDynamics() {
    }

    private static void advanceState() {
        long t = System.currentTimeMillis();
        if (t == lastPulseMs) {
            return;
        }
        lastPulseMs = t;
        ThreadLocalRandom r = ThreadLocalRandom.current();

        float theta = 0.11f;
        ouSpeed += theta * (-ouSpeed) + (r.nextFloat() - 0.5f) * 0.2f;
        ouSpeed = MathHelper.clamp(ouSpeed, -0.55f, 0.55f);

        ouSpeedSlow += 0.05f * (-ouSpeedSlow) + (r.nextFloat() - 0.5f) * 0.12f;
        ouSpeedSlow = MathHelper.clamp(ouSpeedSlow, -0.38f, 0.38f);

        ouYaw += 0.14f * (-ouYaw) + (r.nextFloat() - 0.5f) * 0.14f;
        ouPitch += 0.12f * (-ouPitch) + (r.nextFloat() - 0.5f) * 0.12f;
        ouYaw = MathHelper.clamp(ouYaw, -0.65f, 0.65f);
        ouPitch = MathHelper.clamp(ouPitch, -0.55f, 0.55f);

        ouCross += 0.10f * (-ouCross) + (r.nextFloat() - 0.5f) * 0.10f;
        ouCross = MathHelper.clamp(ouCross, -0.4f, 0.4f);

        momentumScalar += (r.nextFloat() - 0.5f) * 0.12f;
        momentumScalar = MathHelper.clamp(momentumScalar * 0.96f, -0.38f, 0.38f);

        phaseA += 0.09 + r.nextDouble() * 0.05;
        phaseB += 0.13 + r.nextDouble() * 0.035;
        phaseC += 0.057 + r.nextDouble() * 0.028;

        fatigue += (r.nextFloat() - 0.48f) * 0.02f;
        fatigue = MathHelper.clamp(fatigue, -0.28f, 0.28f);

        if (burstTicksRemaining > 0) {
            burstTicksRemaining--;
        } else if (r.nextFloat() < 0.012f) {
            burstTicksRemaining = r.nextInt(3, 22);
            burstMultiplier = r.nextFloat(0.62f, 1.38f);
        }

        if (microHesitationTicks > 0) {
            microHesitationTicks--;
        } else if (r.nextFloat() < 0.008f) {
            microHesitationTicks = r.nextInt(2, 8);
        }

        if (plateauTicks > 0) {
            plateauTicks--;
        } else if (r.nextFloat() < 0.005f) {
            plateauTicks = r.nextInt(3, 14);
            plateauMul = r.nextFloat(0.92f, 1.06f);
        }
    }

    private static double turbulenceField() {
        double tn = System.nanoTime() * 1e-9;
        double w1 = Math.sin(tn * 2.35 + phaseA) * 0.078;
        double w2 = Math.sin(tn * 5.4 + phaseB) * 0.042;
        double w3 = Math.sin(tn * 0.87 + phaseC) * 0.035;
        return w1 + w2 + w3;
    }

    private static float smoothUrgency(float u) {
        float c = MathHelper.clamp(u, 0f, 1f);
        return c * c * (3f - 2f * c);
    }

    public static float urgencyFromAngleDiff(float rotationDifferenceDeg) {
        return MathHelper.clamp(rotationDifferenceDeg / 45f, 0f, 1f);
    }

    public static float urgencyFromComponents(float yawAbs, float pitchAbs) {
        float h = (float) Math.hypot(yawAbs, pitchAbs);
        if (h < 1e-4f) {
            return 0f;
        }
        return MathHelper.clamp(h / 50f, 0f, 1f);
    }

    public static float snapSpeedMultiplier(boolean canAttack, float urgency01) {
        advanceState();
        float u = smoothUrgency(MathHelper.clamp(urgency01, 0f, 1f));
        float turb = (float) turbulenceField();
        float n = ouSpeed * 0.045f + ouSpeedSlow * 0.025f + turb * 0.022f;
        n += ouYaw * 0.012f * (0.5f + u * 0.5f);
        n += ouCross * 0.008f * (1f - u);
        n += fatigue * 0.016f;

        if (microHesitationTicks > 0) {
            n -= 0.028f + ThreadLocalRandom.current().nextFloat() * 0.018f;
        }
        if (burstTicksRemaining > 0) {
            n *= 0.94f + 0.06f * burstMultiplier;
        }
        if (plateauTicks > 0) {
            n = n * 0.4f + (plateauMul - 1f) * 0.6f;
        }

        float lo = 0.9f + 0.06f * (1f - u);
        float hi = 1.045f;
        return MathHelper.clamp(1f + n, lo, hi);
    }

    public static float funtimeLerpSpeedNoise(float rawLerpSpeed, boolean attackWindow) {
        advanceState();
        float turb = (float) turbulenceField();
        float n = ouYaw * 0.038f + ouSpeed * 0.055f + turb * 0.04f;
        n += momentumScalar * 0.032f;
        if (burstTicksRemaining > 0) {
            n *= 0.91f + 0.09f * burstMultiplier;
        }
        if (microHesitationTicks > 0) {
            n -= 0.035f;
        }
        float m = MathHelper.clamp(1f + n, 0.88f, 1.08f);
        return MathHelper.clamp(rawLerpSpeed * m, 0.04f, 1.45f);
    }

    public static float rwSpeedMultiplier(float urgency01) {
        advanceState();
        float u = smoothUrgency(MathHelper.clamp(urgency01, 0f, 1f));
        float n = momentumScalar * 0.07f + ouSpeed * 0.032f + (float) turbulenceField() * 0.018f;
        n *= 0.85f + 0.15f * u;
        return MathHelper.clamp(1f + n, 0.91f, 1.055f);
    }

    public static float microYawJitter() {
        advanceState();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return ouYaw * 0.42f + ouSpeed * 0.22f + r.nextFloat(-0.35f, 0.35f);
    }

    public static float microPitchJitter() {
        advanceState();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return ouPitch * 0.38f + ouSpeed * 0.2f + r.nextFloat(-0.3f, 0.3f);
    }

    public static float microYawJitterWeighted(float scale) {
        return microYawJitter() * scale;
    }

    public static float microPitchJitterWeighted(float scale) {
        return microPitchJitter() * scale;
    }
}
