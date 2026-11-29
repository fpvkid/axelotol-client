package axelotol.util.math;

import net.minecraft.util.math.MathHelper;

import java.util.concurrent.ThreadLocalRandom;

public final class HumanRotationEmulator {

    private static final HumanRotationEmulator INSTANCE = new HumanRotationEmulator();

    private float prevAbsDeltaYaw;
    private float prevAbsDeltaPitch;
    private float prevAccelYaw;
    private float prevAccelPitch;

    private float ouSpeed1;
    private float ouSpeed2;
    private float ouSpeed3;
    private float ouYawBias;
    private float ouPitchBias;
    private float ouMomentum;
    private float ouFatigue;
    private float ouReaction;
    private float ouCrossAxis;
    private float ouJerkPerturb;

    private double phaseA;
    private double phaseB;
    private double phaseC;
    private double phaseD;
    private double phaseE;
    private double phaseF;
    private double phaseG;

    private int burstTicksRemaining;
    private float burstIntensity = 1f;
    private int hesitationTicksRemaining;

    private int microCorrectionCountdown;
    private float microCorrectionMagnitude;

    private float overshootAccum;
    private int overshootDecayTicks;

    private float speedMemory;
    private float accelMemoryYaw;
    private float accelMemoryPitch;
    private float jerkMemoryYaw;
    private float jerkMemoryPitch;
    private int sameAccelSignCountYaw;
    private int sameAccelSignCountPitch;

    private int subMovementPhase;
    private int subMovementLength;
    private float subMovementBaseSpeed;
    private float subMovementPeakTick;

    private long lastAdvanceNano;
    private int ticksSinceDirectionChange;
    private float prevSignYaw;

    private float envelopeProgress;
    private float envelopeTarget;

    private int plateauTicks;
    private float plateauTarget;

    private static final float OU_THETA_FAST = 0.14f;
    private static final float OU_THETA_SLOW = 0.08f;
    private static final float OU_THETA_ULTRA = 0.04f;
    private static final float OU_SIGMA_SPEED = 0.18f;
    private static final float OU_SIGMA_BIAS = 0.12f;

    private HumanRotationEmulator() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        phaseA = r.nextDouble() * Math.PI * 2;
        phaseB = r.nextDouble() * Math.PI * 2;
        phaseC = r.nextDouble() * Math.PI * 2;
        phaseD = r.nextDouble() * Math.PI * 2;
        phaseE = r.nextDouble() * Math.PI * 2;
        phaseF = r.nextDouble() * Math.PI * 2;
        phaseG = r.nextDouble() * Math.PI * 2;
        subMovementLength = r.nextInt(8, 24);
        subMovementBaseSpeed = 1.0f;
        subMovementPeakTick = subMovementLength * (0.3f + r.nextFloat() * 0.25f);
        envelopeProgress = 1.0f;
        envelopeTarget = 1.0f;
    }

    public static HumanRotationEmulator get() {
        return INSTANCE;
    }

    private void advanceStochasticState() {
        long now = System.nanoTime();
        if (now - lastAdvanceNano < 500_000L) return;
        lastAdvanceNano = now;

        ThreadLocalRandom r = ThreadLocalRandom.current();

        ouSpeed1 += OU_THETA_FAST * (-ouSpeed1) + (r.nextFloat() - 0.5f) * OU_SIGMA_SPEED;
        ouSpeed1 = MathHelper.clamp(ouSpeed1, -0.6f, 0.6f);

        ouSpeed2 += OU_THETA_SLOW * (-ouSpeed2) + (r.nextFloat() - 0.5f) * OU_SIGMA_SPEED * 0.7f;
        ouSpeed2 = MathHelper.clamp(ouSpeed2, -0.45f, 0.45f);

        ouYawBias += 0.12f * (-ouYawBias) + (r.nextFloat() - 0.5f) * OU_SIGMA_BIAS;
        ouYawBias = MathHelper.clamp(ouYawBias, -0.5f, 0.5f);

        ouPitchBias += 0.10f * (-ouPitchBias) + (r.nextFloat() - 0.5f) * OU_SIGMA_BIAS * 0.85f;
        ouPitchBias = MathHelper.clamp(ouPitchBias, -0.45f, 0.45f);

        ouMomentum += (r.nextFloat() - 0.5f) * 0.10f;
        ouMomentum = MathHelper.clamp(ouMomentum * 0.95f, -0.35f, 0.35f);

        ouFatigue += (r.nextFloat() - 0.48f) * 0.015f;
        ouFatigue = MathHelper.clamp(ouFatigue, -0.25f, 0.25f);

        ouReaction += (r.nextFloat() - 0.5f) * 0.08f;
        ouReaction = MathHelper.clamp(ouReaction * 0.92f, -0.3f, 0.3f);

        ouSpeed3 += OU_THETA_ULTRA * (-ouSpeed3) + (r.nextFloat() - 0.5f) * OU_SIGMA_SPEED * 0.45f;
        ouSpeed3 = MathHelper.clamp(ouSpeed3, -0.35f, 0.35f);

        ouCrossAxis += 0.09f * (-ouCrossAxis) + (r.nextFloat() - 0.5f) * 0.11f;
        ouCrossAxis = MathHelper.clamp(ouCrossAxis, -0.4f, 0.4f);

        ouJerkPerturb += 0.18f * (-ouJerkPerturb) + (r.nextFloat() - 0.5f) * 0.22f;
        ouJerkPerturb = MathHelper.clamp(ouJerkPerturb, -0.5f, 0.5f);

        phaseA += 0.073 + r.nextDouble() * 0.042;
        phaseB += 0.107 + r.nextDouble() * 0.031;
        phaseC += 0.051 + r.nextDouble() * 0.028;
        phaseD += 0.139 + r.nextDouble() * 0.048;
        phaseE += 0.031 + r.nextDouble() * 0.019;
        phaseF += 0.061 + r.nextDouble() * 0.033;
        phaseG += 0.023 + r.nextDouble() * 0.015;

        if (burstTicksRemaining > 0) {
            burstTicksRemaining--;
        } else if (r.nextFloat() < 0.015f) {
            burstTicksRemaining = r.nextInt(3, 18);
            burstIntensity = r.nextFloat(0.7f, 1.35f);
        }

        if (hesitationTicksRemaining > 0) {
            hesitationTicksRemaining--;
        } else if (r.nextFloat() < 0.010f) {
            hesitationTicksRemaining = r.nextInt(2, 7);
        }

        if (microCorrectionCountdown > 0) {
            microCorrectionCountdown--;
        } else if (r.nextFloat() < 0.02f) {
            microCorrectionCountdown = r.nextInt(1, 4);
            microCorrectionMagnitude = r.nextFloat(0.02f, 0.08f);
        }

        if (overshootDecayTicks > 0) {
            overshootDecayTicks--;
            overshootAccum *= 0.7f;
        }

        subMovementPhase++;
        if (subMovementPhase >= subMovementLength) {
            subMovementPhase = 0;
            subMovementLength = r.nextInt(6, 28);
            subMovementBaseSpeed = 0.85f + r.nextFloat() * 0.3f;
            subMovementPeakTick = subMovementLength * (0.25f + r.nextFloat() * 0.3f);
        }

        envelopeProgress += (envelopeTarget - envelopeProgress) * (0.06f + r.nextFloat() * 0.08f);
        if (r.nextFloat() < 0.04f) {
            envelopeTarget = r.nextFloat(0.7f, 1.25f);
        }

        if (plateauTicks > 0) {
            plateauTicks--;
        } else if (r.nextFloat() < 0.006f) {
            plateauTicks = r.nextInt(4, 16);
            plateauTarget = r.nextFloat(0.88f, 1.08f);
        }
    }

    private double turbulence6Layer() {
        double t = System.nanoTime() * 1e-9;
        double w1 = Math.sin(t * 2.17 + phaseA) * 0.058;
        double w2 = Math.sin(t * 4.83 + phaseB) * 0.034;
        double w3 = Math.sin(t * 8.61 + phaseC) * 0.020;
        double w4 = Math.sin(t * 13.7 + phaseD) * 0.012;
        double w5 = Math.sin(t * 1.13 + phaseF) * 0.028;
        double w6 = Math.sin(t * 19.3 + phaseG) * 0.008;
        return w1 + w2 + w3 + w4 + w5 + w6;
    }

    private double lowFreqDrift() {
        double t = System.nanoTime() * 1e-9;
        return Math.sin(t * 0.43 + phaseE) * 0.04
                + Math.sin(t * 0.97 + phaseA * 0.5) * 0.025
                + Math.sin(t * 0.21 + phaseG) * 0.018;
    }

    private float subMovementEnvelope() {
        if (subMovementLength <= 0) return 1f;
        float t = (float) subMovementPhase / subMovementLength;
        float peak = subMovementPeakTick / subMovementLength;
        float shape;
        if (t <= peak) {
            float ramp = t / peak;
            shape = ramp * ramp * (3f - 2f * ramp);
        } else {
            float falloff = (t - peak) / (1f - peak);
            shape = 1f - falloff * falloff;
        }
        return MathHelper.clamp(0.78f + shape * 0.28f * subMovementBaseSpeed, 0.78f, 1.18f);
    }

    private float smoothStep(float x) {
        float c = MathHelper.clamp(x, 0f, 1f);
        return c * c * (3f - 2f * c);
    }

    public float humanizeSpeed(float baseSpeed, float yawDelta, float pitchDelta,
                               float rotationDifference, boolean canAttack) {
        advanceStochasticState();
        ThreadLocalRandom r = ThreadLocalRandom.current();

        float urgency = MathHelper.clamp(rotationDifference / 65f, 0f, 1f);
        float smoothUrg = smoothStep(urgency);

        float envelope = subMovementEnvelope();

        float turb = (float) turbulence6Layer();
        float drift = (float) lowFreqDrift();

        float stochasticLayer = ouSpeed1 * 0.058f + ouSpeed2 * 0.040f + ouSpeed3 * 0.028f + ouMomentum * 0.035f;
        stochasticLayer += turb * 0.032f + drift * 0.022f;
        stochasticLayer += ouFatigue * 0.018f;
        stochasticLayer += ouReaction * 0.025f * smoothUrg;
        stochasticLayer += ouCrossAxis * 0.012f * (1f - smoothUrg);

        if (burstTicksRemaining > 0) {
            stochasticLayer *= 0.88f + 0.12f * burstIntensity;
        }

        if (hesitationTicksRemaining > 0 && !canAttack && urgency < 0.4f) {
            stochasticLayer -= 0.02f + r.nextFloat() * 0.015f;
        }

        if (microCorrectionCountdown > 0 && urgency < 0.3f) {
            stochasticLayer += microCorrectionMagnitude * (r.nextFloat() - 0.5f) * 2f;
        }

        if (overshootDecayTicks > 0) {
            stochasticLayer -= overshootAccum * 0.03f;
        }

        float modulated = baseSpeed * envelope * MathHelper.clamp(envelopeProgress, 0.75f, 1.2f) + stochasticLayer;

        if (plateauTicks > 0) {
            modulated = MathHelper.lerp(0.6f, modulated, plateauTarget);
        }

        float yawSign = Math.signum(yawDelta);
        if (yawSign != 0 && yawSign != prevSignYaw && prevSignYaw != 0) {
            ticksSinceDirectionChange = 0;
        }
        if (yawSign != 0) prevSignYaw = yawSign;
        ticksSinceDirectionChange++;

        if (ticksSinceDirectionChange < 3) {
            modulated *= 0.92f + r.nextFloat() * 0.06f;
        }
        if (canAttack) {
            modulated = Math.max(modulated, baseSpeed * 0.88f);
        }

        float humanSpeed = MathHelper.clamp(modulated, 0.18f, 1.0f);

        float currentDYaw = yawDelta * humanSpeed;
        float currentDPitch = pitchDelta * humanSpeed;
        float absCurrentDYaw = Math.abs(currentDYaw);
        float absCurrentDPitch = Math.abs(currentDPitch);

        float accelYaw = absCurrentDYaw - prevAbsDeltaYaw;
        float accelPitch = absCurrentDPitch - prevAbsDeltaPitch;

        if (Math.abs(accelYaw - prevAccelYaw) < 0.001f && absCurrentDYaw > 0.05f) {
            humanSpeed += (r.nextFloat() - 0.5f) * 0.03f;
            humanSpeed = MathHelper.clamp(humanSpeed, 0.18f, 1.0f);
        }
        if (Math.abs(accelPitch - prevAccelPitch) < 0.001f && absCurrentDPitch > 0.05f) {
            humanSpeed += (r.nextFloat() - 0.5f) * 0.02f;
            humanSpeed = MathHelper.clamp(humanSpeed, 0.18f, 1.0f);
        }

        float accelSignYaw = Math.signum(accelYaw);
        float accelSignPitch = Math.signum(accelPitch);
        if (accelSignYaw != 0 && accelSignYaw == Math.signum(prevAccelYaw)) {
            sameAccelSignCountYaw++;
        } else {
            sameAccelSignCountYaw = 0;
        }
        if (accelSignPitch != 0 && accelSignPitch == Math.signum(prevAccelPitch)) {
            sameAccelSignCountPitch++;
        } else {
            sameAccelSignCountPitch = 0;
        }

        if (sameAccelSignCountYaw > 4 && absCurrentDYaw > 0.04f) {
            humanSpeed += ouJerkPerturb * 0.015f + (r.nextFloat() - 0.5f) * 0.025f;
            humanSpeed = MathHelper.clamp(humanSpeed, 0.18f, 1.0f);
        }
        if (sameAccelSignCountPitch > 5 && absCurrentDPitch > 0.03f) {
            humanSpeed += ouJerkPerturb * 0.012f + (r.nextFloat() - 0.5f) * 0.018f;
            humanSpeed = MathHelper.clamp(humanSpeed, 0.18f, 1.0f);
        }

        trackDeltas(yawDelta * humanSpeed, pitchDelta * humanSpeed);

        speedMemory += (humanSpeed - speedMemory) * (0.25f + r.nextFloat() * 0.15f);

        if (urgency < 0.12f && r.nextFloat() < 0.03f) {
            overshootAccum = r.nextFloat(0.3f, 1.2f);
            overshootDecayTicks = r.nextInt(3, 12);
        }

        return humanSpeed;
    }

    private void trackDeltas(float effectiveDYaw, float effectiveDPitch) {
        float absDY = Math.abs(effectiveDYaw);
        float absDP = Math.abs(effectiveDPitch);
        float accY = absDY - prevAbsDeltaYaw;
        float accP = absDP - prevAbsDeltaPitch;

        float jerkY = accY - prevAccelYaw;
        float jerkP = accP - prevAccelPitch;
        jerkMemoryYaw += (jerkY - jerkMemoryYaw) * 0.25f;
        jerkMemoryPitch += (jerkP - jerkMemoryPitch) * 0.25f;

        prevAccelYaw = accY;
        prevAccelPitch = accP;
        prevAbsDeltaYaw = absDY;
        prevAbsDeltaPitch = absDP;
        accelMemoryYaw += (accY - accelMemoryYaw) * 0.3f;
        accelMemoryPitch += (accP - accelMemoryPitch) * 0.3f;
    }

    public float yawNoiseOffset(boolean canAttack) {
        if (canAttack) return 0f;
        advanceStochasticState();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        float base = ouYawBias * 0.18f + (float) turbulence6Layer() * 0.12f;
        base += r.nextFloat(-0.08f, 0.08f);
        base += ouCrossAxis * 0.06f;
        if (microCorrectionCountdown > 0) {
            base += microCorrectionMagnitude * (r.nextFloat() - 0.5f) * 1.4f;
        }
        return base;
    }

    public float pitchNoiseOffset(boolean canAttack) {
        if (canAttack) return 0f;
        advanceStochasticState();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        float base = ouPitchBias * 0.15f + (float) lowFreqDrift() * 0.1f;
        base += r.nextFloat(-0.06f, 0.06f);
        base -= ouCrossAxis * 0.04f;
        return base;
    }

    public void reset() {
        prevAbsDeltaYaw = 0;
        prevAbsDeltaPitch = 0;
        prevAccelYaw = 0;
        prevAccelPitch = 0;
        speedMemory = 0;
        accelMemoryYaw = 0;
        accelMemoryPitch = 0;
        jerkMemoryYaw = 0;
        jerkMemoryPitch = 0;
        sameAccelSignCountYaw = 0;
        sameAccelSignCountPitch = 0;
        overshootAccum = 0;
        overshootDecayTicks = 0;
        subMovementPhase = 0;
        ticksSinceDirectionChange = 0;
        prevSignYaw = 0;
        plateauTicks = 0;
    }
}
