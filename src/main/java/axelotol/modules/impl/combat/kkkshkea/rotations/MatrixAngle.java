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
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.attack.StrikeManager;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.modules.impl.combat.kkkshkea.target.RaycastAngle;
import axelotol.util.math.HumanRotationEmulator;
import axelotol.util.math.RotationDynamics;
import axelotol.util.move.MoveUtil;

import java.util.concurrent.ThreadLocalRandom;

public class MatrixAngle extends RotateConstructor {
    private float lastTargetYaw;
    private float lastTargetPitch;
    private int reactionDelay;
    private float lagYaw;
    private float lagPitch;
    private float velYaw;
    private float velPitch;
    private Entity lastTarget;

    public MatrixAngle() {
        super("Matrix/Grim");
    }

    @Override
    public void reset() {
        lastTarget = null;
        lastTargetYaw = 0f;
        lastTargetPitch = 0f;
        reactionDelay = 0;
        lagYaw = 0f;
        lagPitch = 0f;
        velYaw = 0f;
        velPitch = 0f;
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        StrikeManager attackHandler = AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler();
        kkkkk aura = kkkkk.getInstance();
        if (entity != lastTarget) {
            lastTarget = entity;
            lastTargetYaw = targetAngle.getYaw();
            lastTargetPitch = targetAngle.getPitch();
            reactionDelay = 0;
            lagYaw = 0f;
            lagPitch = 0f;
            velYaw *= 0.35f;
            velPitch *= 0.35f;
        }

        if (entity == null || !aura.isState()) {
            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float dy = MathHelper.wrapDegrees(delta.getYaw());
            float dp = delta.getPitch();
            float stepY = clampToward(MathHelper.clamp(dy * 0.72f, -capStep(44f), capStep(44f)), dy);
            float stepP = clampToward(MathHelper.clamp(dp * 0.72f, -capStep(30f), capStep(30f)), dp);
            return new Angle(MathHelper.wrapDegrees(currentAngle.getYaw() + stepY),
                    MathHelper.clamp(currentAngle.getPitch() + stepP, -90f, 90f));
        }

        var config = aura.getConfig();
        boolean canAttack = attackHandler.canAttack(config, 0)
                || attackHandler.canAttack(config, 3)
                || attackHandler.critRequiredWithin(4)
                || attackHandler.isStrikeImminent()
                || attackHandler.isTargetLeavingRange(config)
                || (mc.player != null && (!mc.player.isOnGround() || mc.player.hurtTime > 0 || mc.player.hasStatusEffect(StatusEffects.SLOWNESS)));
        boolean gliding = entity instanceof LivingEntity living && living.isGliding();
        boolean highValue = attackHandler.isHighValueStrikeImminent(config)
                || gliding
                || (mc.player != null && !mc.player.isOnGround() && mc.player.fallDistance > 1.2f);
        float signedYawDelta = MathHelper.wrapDegrees(targetAngle.getYaw() - lastTargetYaw);
        float signedPitchDelta = targetAngle.getPitch() - lastTargetPitch;
        reactionDelay = 0;
        lagYaw = 0f;
        lagPitch = 0f;
        lastTargetYaw = targetAngle.getYaw();
        lastTargetPitch = targetAngle.getPitch();
        boolean lookingAtHitbox = RaycastAngle.rayTrace(
                AngleConnection.INSTANCE.getRotation().toVector(), aura.effectiveReach(), entity.getBoundingBox());
        float leadYaw = (!lookingAtHitbox || gliding) && Math.abs(signedYawDelta) < 45f
                ? MathHelper.clamp(signedYawDelta * 0.35f, -10f, 10f) : 0f;
        float leadPitch = (!lookingAtHitbox || gliding) && Math.abs(signedPitchDelta) < 35f
                ? MathHelper.clamp(signedPitchDelta * 0.35f, -8f, 8f) : 0f;
        Angle rawDelta = MathAngle.calculateDelta(currentAngle, targetAngle);
        float rawYawDelta = MathHelper.wrapDegrees(rawDelta.getYaw());
        float rawPitchDelta = rawDelta.getPitch();
        float yawDelta = MathHelper.wrapDegrees(rawYawDelta + leadYaw);
        float pitchDelta = MathHelper.clamp(targetAngle.getPitch() + leadPitch, -90f, 90f) - currentAngle.getPitch();
        float rotationDifference = Math.max(0.01f, (float) Math.hypot(Math.abs(yawDelta), Math.abs(pitchDelta)));
        ThreadLocalRandom r = ThreadLocalRandom.current();
        HumanRotationEmulator emu = HumanRotationEmulator.get();
        float urgency = RotationDynamics.urgencyFromAngleDiff(rotationDifference);
        float rawSpeed;
        if (highValue) {
            rawSpeed = 0.98f;
        } else if (canAttack) {
            rawSpeed = aura.isAdaptiveBoostActive()
                    ? 0.97f + r.nextFloat() * 0.02f
                    : MathHelper.lerp(urgency, 0.90f, 0.99f);
        } else {
            rawSpeed = lookingAtHitbox ? 0.72f + r.nextFloat() * 0.14f : MathHelper.lerp(urgency, 0.78f, 0.94f);
        }
        float speed = emu.humanizeSpeed(rawSpeed, yawDelta, pitchDelta, rotationDifference, canAttack || highValue);
        float capYaw = capStep(highValue ? 120f : (canAttack ? 100f : 76f));
        float capPitch = capStep(highValue ? 82f : (canAttack ? 66f : 50f));
        float desiredYaw = MathHelper.clamp(yawDelta, -capYaw, capYaw) * speed;
        float desiredPitch = MathHelper.clamp(pitchDelta, -capPitch, capPitch) * speed;
        float blend = highValue ? 0.96f : (canAttack ? 0.93f : 0.85f);
        velYaw = velYaw * (1f - blend) + desiredYaw * blend;
        velPitch = velPitch * (1f - blend) + desiredPitch * blend;
        float jitterYaw;
        float jitterPitch;
        if (canAttack || highValue) {
            jitterYaw = (r.nextFloat() - 0.5f) * 0.03f;
            jitterPitch = (r.nextFloat() - 0.5f) * 0.02f;
        } else if (MoveUtil.hasPlayerMovement()) {
            jitterYaw = RotationDynamics.microYawJitterWeighted(0.15f);
            jitterPitch = RotationDynamics.microPitchJitterWeighted(0.09f);
        } else {
            jitterYaw = RotationDynamics.microYawJitterWeighted(0.10f);
            jitterPitch = RotationDynamics.microPitchJitterWeighted(0.06f);
        }
        float accelPerturb = (canAttack || highValue) ? 1f : 1f + (r.nextFloat() - 0.5f) * 0.05f;
        float stepYaw = clampToward(velYaw * accelPerturb + jitterYaw, yawDelta);
        float stepPitch = clampToward(velPitch * accelPerturb + jitterPitch, pitchDelta);
        if (canAttack || highValue) {
            Angle candidate = new Angle(MathHelper.wrapDegrees(currentAngle.getYaw() + stepYaw),
                    MathHelper.clamp(currentAngle.getPitch() + stepPitch, -90f, 90f));
            if (!RaycastAngle.rayTrace(candidate.toVector(), aura.effectiveReach(), entity.getBoundingBox())) {
                stepYaw = MathHelper.clamp(rawYawDelta, -capYaw, capYaw);
                stepPitch = MathHelper.clamp(rawPitchDelta, -capPitch, capPitch);
                velYaw = stepYaw;
                velPitch = stepPitch;
            }
        }
        return new Angle(
                MathHelper.wrapDegrees(currentAngle.getYaw() + stepYaw),
                MathHelper.clamp(currentAngle.getPitch() + stepPitch, -90f, 90f));
    }

    @Override
    public Vec3d randomValue() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return new Vec3d(
                (r.nextFloat() - 0.5) * 0.18,
                (r.nextFloat() - 0.5) * 0.12,
                (r.nextFloat() - 0.5) * 0.18
        );
    }
}
