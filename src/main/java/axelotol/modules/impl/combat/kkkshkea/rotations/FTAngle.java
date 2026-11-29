package axelotol.modules.impl.combat.kkkshkea.rotations;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.AxelotolClient;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.attack.StrikeManager;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.modules.impl.combat.kkkshkea.target.RaycastAngle;

import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;

public class FTAngle extends RotateConstructor {
    private final float[] pitchHistory = new float[30];
    private int trackTicks;
    private Entity lastTarget;

    public FTAngle() {
        super("Funtime");
    }

    @Override
    public void reset() {
        lastTarget = null;
        trackTicks = 0;
        Arrays.fill(pitchHistory, 0f);
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        if (mc.player == null) return targetAngle;
        if (entity != lastTarget) {
            lastTarget = entity;
            trackTicks = 0;
            Arrays.fill(pitchHistory, targetAngle.getPitch());
        }
        trackTicks++;

        float curYaw = currentAngle != null ? currentAngle.getYaw() : mc.player.getYaw();
        float curPitch = currentAngle != null ? currentAngle.getPitch() : mc.player.getPitch();
        float yawToTarget = targetAngle.getYaw();
        float pitchToTarget = targetAngle.getPitch();

        if (entity == null) {
            float dy = MathHelper.wrapDegrees(yawToTarget - curYaw);
            float dp = pitchToTarget - curPitch;
            float stepY = clampToward(MathHelper.clamp(dy * 0.78f, -capStep(58f), capStep(58f)), dy);
            float stepP = clampToward(MathHelper.clamp(dp * 0.78f, -capStep(40f), capStep(40f)), dp);
            return new Angle(curYaw + stepY, MathHelper.clamp(curPitch + stepP, -90f, 90f));
        }

        System.arraycopy(pitchHistory, 0, pitchHistory, 1, 29);
        pitchHistory[0] = pitchToTarget;

        float t = mc.player.age;
        float smoothW = (float) (Math.sin(t * 0.40) * 1.9 + Math.sin(t * 0.95 + 1.40) * 1.1);
        float smoothH = (float) (Math.cos(t * 0.50 + 0.70) * 0.35 + Math.cos(t * 0.78 + 3.10) * 0.85);

        ThreadLocalRandom r = ThreadLocalRandom.current();
        int histIdx = MathHelper.clamp(2 - trackTicks, 0, 2);
        float pitchTarget = pitchHistory[histIdx] + smoothH;

        kkkkk aura = kkkkk.getInstance();
        StrikeManager attackHandler = AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler();
        var config = aura != null ? aura.getConfig() : null;
        boolean canAttackSoon = aura != null && (
                attackHandler.canAttack(config, 0)
                || attackHandler.canAttack(config, 3)
                || attackHandler.critRequiredWithin(4)
                || attackHandler.isStrikeImminent()
                || attackHandler.isTargetLeavingRange(config)
                || (mc.player != null && (!mc.player.isOnGround() || mc.player.hurtTime > 0 || mc.player.hasStatusEffect(StatusEffects.SLOWNESS))));
        boolean highValue = aura != null && (
                attackHandler.isHighValueStrikeImminent(config)
                || (entity instanceof LivingEntity living && living.isGliding())
                || (mc.player != null && !mc.player.isOnGround() && mc.player.fallDistance > 1.2f));
        boolean onBox = aura != null && RaycastAngle.rayTrace(
                AngleConnection.INSTANCE.getRotation().toVector(), aura.effectiveReach(), entity.getBoundingBox());

        float waveScale = highValue ? 0.04f : (canAttackSoon ? 0.14f : (onBox ? 0.65f : 0.22f));
        smoothW *= waveScale;
        smoothH *= waveScale;

        float yawLerp = highValue ? 0.97f : (canAttackSoon ? 0.90f + r.nextFloat() * 0.08f : 0.74f + r.nextFloat() * 0.14f);
        float pitchLerp = highValue ? 0.96f : (canAttackSoon ? 0.88f + r.nextFloat() * 0.08f : 0.72f + r.nextFloat() * 0.14f);

        float wavedYaw = yawToTarget + smoothW;
        float wavedPitch = (canAttackSoon || highValue) ? pitchToTarget + smoothH : pitchTarget;
        float finalYaw = curYaw + MathHelper.wrapDegrees(wavedYaw - curYaw) * yawLerp;
        float finalPitch = MathHelper.lerp(pitchLerp, curPitch, wavedPitch);

        if (aura != null && (canAttackSoon || highValue)) {
            float reach = aura.effectiveReach();
            if (!RaycastAngle.rayTrace(new Angle(finalYaw, finalPitch).toVector(), reach, entity.getBoundingBox())) {
                finalYaw += MathHelper.clamp(MathHelper.wrapDegrees(yawToTarget - finalYaw), -18f, 18f);
                finalPitch += MathHelper.clamp(pitchToTarget - finalPitch, -14f, 14f);
            }
        }

        float maxYaw = capStep(highValue ? 114f : (canAttackSoon ? 92f : 68f));
        float maxPitch = capStep(highValue ? 78f : (canAttackSoon ? 60f : 44f));
        float goalYaw = (canAttackSoon || highValue) ? yawToTarget : wavedYaw;
        float goalPitch = (canAttackSoon || highValue) ? pitchToTarget : wavedPitch;
        float yawStep = clampToward(MathHelper.wrapDegrees(finalYaw - curYaw), MathHelper.wrapDegrees(goalYaw - curYaw));
        yawStep = MathHelper.clamp(yawStep, -maxYaw, maxYaw);
        float pitchStep = clampToward(finalPitch - curPitch, goalPitch - curPitch);
        pitchStep = MathHelper.clamp(pitchStep, -maxPitch, maxPitch);

        return new Angle(curYaw + yawStep, MathHelper.clamp(curPitch + pitchStep, -90f, 90f));
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
