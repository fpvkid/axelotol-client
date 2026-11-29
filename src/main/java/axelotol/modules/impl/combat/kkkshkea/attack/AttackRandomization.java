package axelotol.modules.impl.combat.kkkshkea.attack;

import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.combat.TriggerBot;

import java.util.concurrent.ThreadLocalRandom;

public final class AttackRandomization {

    private AttackRandomization() {
    }

    private static float ouState = 0f;
    private static float driftState = 0f;
    private static float lastFloor = Float.NaN;
    private static int burstLeft = 0;
    private static float burstBias = 0f;
    private static int sinceLazy = 0;
    private static long lastAdvanceMs = 0L;
    private static int reseedCounter = 0;
    private static float ouRevert = 0.30f;
    private static float ouSigma = 0.010f;
    private static float lazyChance = 0.05f;
    private static float driftSigma = 0.0025f;

    public static float cooldownFloor() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        String mode = resolveMode();
        if ("Выключено".equals(mode)) {
            lastFloor = 0.90f;
            return critsRequired() ? Pressing.CRIT_CHARGE_FLOOR : 0.90f;
        }

        advanceRhythm(r);

        float center;
        float span;
        switch (mode) {
            case "Слабая" -> { center = 0.892f; span = 0.020f; }
            case "Сильная" -> { center = 0.878f; span = 0.040f; }
            case "Смешанная" -> {
                float t = r.nextFloat();
                if (t < 0.30f) { center = 0.892f; span = 0.020f; }
                else if (t < 0.62f) { center = 0.878f; span = 0.040f; }
                else { center = 0.884f; span = 0.030f; }
            }
            default -> { center = 0.90f; span = 0.0f; }
        }

        float drift = driftState * span * 0.9f;
        float auto = ouState * span;
        float gauss = clampGauss((float) r.nextGaussian()) * span * 0.35f;

        float floor = center + drift + auto + gauss + burstBias * span;

        if (burstLeft <= 0 && sinceLazy > 3 && r.nextFloat() < lazyChance) {
            float lazyDepth = 0.010f + r.nextFloat() * 0.028f;
            floor -= lazyDepth;
            sinceLazy = 0;
        } else {
            sinceLazy++;
        }

        float lo = center - span * 1.35f;
        float hi = Math.min(0.945f, center + span * 0.85f);
        floor = Math.max(lo, Math.min(hi, floor));

        if (Float.isFinite(lastFloor)) {
            floor = lastFloor * 0.28f + floor * 0.72f;
        }
        lastFloor = floor;

        return shapeFloor(floor, lo, hi);
    }

    private static void advanceRhythm(ThreadLocalRandom r) {
        long now = System.currentTimeMillis();
        if (lastAdvanceMs != 0L && now - lastAdvanceMs > 3500L) {
            ouState = 0f;
            driftState = 0f;
            burstLeft = 0;
            burstBias = 0f;
            lastFloor = Float.NaN;
        }
        lastAdvanceMs = now;

        if (++reseedCounter >= 6 + r.nextInt(7)) {
            reseedCounter = 0;
            ouRevert = 0.22f + r.nextFloat() * 0.22f;
            ouSigma = 0.007f + r.nextFloat() * 0.008f;
            lazyChance = 0.03f + r.nextFloat() * 0.05f;
            driftSigma = 0.0016f + r.nextFloat() * 0.0022f;
        }

        ouState += ouRevert * (-ouState) + (float) r.nextGaussian() * ouSigma * 22f * 0.045f;
        ouState = Math.max(-1.4f, Math.min(1.4f, ouState));

        driftState += (float) r.nextGaussian() * driftSigma * 22f * 0.045f;
        driftState = Math.max(-1.0f, Math.min(1.0f, driftState * 0.985f));

        if (burstLeft > 0) {
            burstLeft--;
            burstBias = Math.max(0f, burstBias * 0.72f);
        } else {
            burstBias = 0f;
            if (r.nextFloat() < 0.06f) {
                burstLeft = 1 + r.nextInt(3);
                burstBias = 0.35f + r.nextFloat() * 0.45f;
            }
        }
    }

    private static float clampGauss(float g) {
        return Math.max(-2.4f, Math.min(2.4f, g));
    }

    private static float shapeFloor(float floor, float lo, float hi) {
        if (!critsRequired()) {
            return Math.min(floor, 0.94f);
        }
        float band = Math.max(1.0E-4f, hi - lo);
        float u = Math.max(0f, Math.min(1f, (floor - lo) / band));
        float head = Math.max(0.005f, Math.min(0.015f, band));
        return Math.min(1.0f, Math.max(Pressing.CRIT_CHARGE_FLOOR, Pressing.CRIT_CHARGE_FLOOR + u * u * head));
    }

    private static boolean critsRequired() {
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState() && aura.getCheckCrit().isValue()) {
            return true;
        }
        TriggerBot tb = TriggerBot.getInstance();
        return tb != null && tb.isState() && tb.isOnlyCrits();
    }

    public static Vec3d aimJitter() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        float corr = 0.5f + ouState * 0.35f;
        return switch (resolveMode()) {
            case "Выключено" -> Vec3d.ZERO;
            case "Слабая" -> new Vec3d(g(r, 0.008 * corr), g(r, 0.012 * corr), g(r, 0.008 * corr));
            case "Сильная" -> new Vec3d(g(r, 0.016 * corr), g(r, 0.025 * corr), g(r, 0.016 * corr));
            case "Смешанная" -> {
                Vec3d w = new Vec3d(g(r, 0.008 * corr), g(r, 0.012 * corr), g(r, 0.008 * corr));
                Vec3d s = new Vec3d(g(r, 0.016 * corr), g(r, 0.025 * corr), g(r, 0.016 * corr));
                Vec3d e = new Vec3d(g(r, 0.012 * corr), g(r, 0.018 * corr), g(r, 0.012 * corr));
                yield w.multiply(0.42).add(s.multiply(0.38)).add(e.multiply(0.32));
            }
            default -> Vec3d.ZERO;
        };
    }

    private static double g(ThreadLocalRandom r, double mag) {
        double gz = Math.max(-2.4, Math.min(2.4, r.nextGaussian()));
        return gz * mag * 0.5;
    }

    private static String resolveMode() {
        kkkkk aura = kkkkk.getInstance();
        if (aura != null && aura.isState()) {
            return aura.getStrikeRandomizationMode();
        }
        TriggerBot tb = TriggerBot.getInstance();
        if (tb != null && tb.isState()) {
            return tb.getStrikeRandomizationMode();
        }
        return "Выключено";
    }
}
