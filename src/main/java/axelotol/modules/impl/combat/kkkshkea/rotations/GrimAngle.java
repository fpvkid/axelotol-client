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

import java.util.concurrent.ThreadLocalRandom;

public class GrimAngle extends RotateConstructor {
    private int burstTicks;
    private float lastTargetYaw;
    private float lastTargetPitch;
    private float velYaw;
    private float velPitch;
    private Entity lastTarget;

    public GrimAngle() {
        super("Grim/Vulcan");
    }

    @Override
    public void reset() {
        burstTicks = 0;
        lastTargetYaw = 0f;
        lastTargetPitch = 0f;
        velYaw = 0f;
        velPitch = 0f;
        lastTarget = null;
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        if (entity != lastTarget) {
            lastTarget = entity;
            lastTargetYaw = targetAngle.getYaw();
            lastTargetPitch = targetAngle.getPitch();
            velYaw *= 0.35f;
            velPitch *= 0.35f;
        }
        StrikeManager attackHandler = AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler();
        kkkkk aura = kkkkk.getInstance();
        var config = aura.getConfig();
        boolean canAttack = entity != null && (
                attackHandler.canAttack(config, 0)
                || attackHandler.canAttack(config, 3)
                || attackHandler.critRequiredWithin(4)
                || attackHandler.isStrikeImminent()
                || attackHandler.isTargetLeavingRange(config)
                || (mc.player != null && (!mc.player.isOnGround() || mc.player.hurtTime > 0 || mc.player.hasStatusEffect(StatusEffects.SLOWNESS))));
        boolean gliding = entity instanceof LivingEntity living && living.isGliding();
        boolean highValue = entity != null && (
                attackHandler.isHighValueStrikeImminent(config)
                || gliding
                || (mc.player != null && !mc.player.isOnGround() && mc.player.fallDistance > 1.2f));
        boolean raycast = entity != null && RaycastAngle.rayTrace(
                AngleConnection.INSTANCE.getRotation().toVector(), aura.effectiveReach(), entity.getBoundingBox());

        Angle rawDelta = MathAngle.calculateDelta(currentAngle, targetAngle);
        float rawYawDelta = MathHelper.wrapDegrees(rawDelta.getYaw());
        float rawPitchDelta = rawDelta.getPitch();

        if (entity == null) {
            float retYaw = clampToward(MathHelper.clamp(rawYawDelta * 0.78f, -capStep(58f), capStep(58f)), rawYawDelta);
            float retPitch = clampToward(MathHelper.clamp(rawPitchDelta * 0.78f, -capStep(40f), capStep(40f)), rawPitchDelta);
            velYaw = retYaw;
            velPitch = retPitch;
            return new Angle(MathHelper.wrapDegrees(currentAngle.getYaw() + retYaw),
                    MathHelper.clamp(currentAngle.getPitch() + retPitch, -90f, 90f));
        }

        float signedYawDelta = MathHelper.wrapDegrees(targetAngle.getYaw() - lastTargetYaw);
        float signedPitchDelta = targetAngle.getPitch() - lastTargetPitch;
        lastTargetYaw = targetAngle.getYaw();
        lastTargetPitch = targetAngle.getPitch();
        float leadYaw = (!raycast || gliding) && Math.abs(signedYawDelta) < 45f
                ? MathHelper.clamp(signedYawDelta * 0.35f, -10f, 10f) : 0f;
        float leadPitch = (!raycast || gliding) && Math.abs(signedPitchDelta) < 35f
                ? MathHelper.clamp(signedPitchDelta * 0.35f, -8f, 8f) : 0f;
        float yawDelta = MathHelper.wrapDegrees(rawYawDelta + leadYaw);
        float pitchDelta = MathHelper.clamp(targetAngle.getPitch() + leadPitch, -90f, 90f) - currentAngle.getPitch();
        float difference = Math.max(0.001f, (float) Math.hypot(Math.abs(yawDelta), Math.abs(pitchDelta)));

        float urgency = RotationDynamics.urgencyFromAngleDiff(difference);
        ThreadLocalRandom random = ThreadLocalRandom.current();

        if (canAttack || highValue) {
            burstTicks = 0;
        } else if (burstTicks > 0) {
            burstTicks--;
        } else if (difference > 14f && random.nextFloat() < 0.28f) {
            burstTicks = random.nextInt(1, 3);
        }

        float baseSpeed;
        if (highValue) {
            baseSpeed = 0.98f;
        } else if (canAttack) {
            baseSpeed = aura.isAdaptiveBoostActive()
                    ? 0.96f + random.nextFloat() * 0.03f
                    : MathHelper.lerp(urgency, 0.89f, 0.98f);
        } else {
            baseSpeed = raycast ? 0.74f + random.nextFloat() * 0.12f : MathHelper.lerp(urgency, 0.76f, 0.92f);
            baseSpeed *= RotationDynamics.snapSpeedMultiplier(false, urgency);
        }
        if (burstTicks > 0) {
            baseSpeed = Math.min(0.99f, baseSpeed + 0.08f + random.nextFloat() * 0.03f);
        }

        HumanRotationEmulator emu = HumanRotationEmulator.get();
        float speed = emu.humanizeSpeed(baseSpeed, yawDelta, pitchDelta, difference, canAttack || highValue);

        float capYaw = capStep(highValue ? 118f : (canAttack || burstTicks > 0 ? 98f : 74f + random.nextFloat() * 8f));
        float capPitch = capStep(highValue ? 80f : (canAttack || burstTicks > 0 ? 64f : 48f + random.nextFloat() * 6f));

        float desiredYaw = MathHelper.clamp(yawDelta, -capYaw, capYaw) * speed;
        float desiredPitch = MathHelper.clamp(pitchDelta, -capPitch, capPitch) * speed;

        float blend = highValue ? 0.95f : (canAttack ? 0.91f : 0.80f);
        velYaw = velYaw * (1f - blend) + desiredYaw * blend;
        velPitch = velPitch * (1f - blend) + desiredPitch * blend;

        float jitterYaw;
        float jitterPitch;
        if (canAttack || highValue) {
            jitterYaw = (random.nextFloat() - 0.5f) * 0.025f;
            jitterPitch = (random.nextFloat() - 0.5f) * 0.018f;
        } else {
            jitterYaw = RotationDynamics.microYawJitter() * (raycast ? 0.07f : 0.14f) + emu.yawNoiseOffset(false);
            jitterPitch = RotationDynamics.microPitchJitter() * (raycast ? 0.05f : 0.10f) + emu.pitchNoiseOffset(false);
        }

        float stepYaw = clampToward(velYaw + jitterYaw, yawDelta);
        float stepPitch = clampToward(velPitch + jitterPitch, pitchDelta);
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
                (r.nextFloat() - 0.5) * 0.12,
                (r.nextFloat() - 0.5) * 0.08,
                (r.nextFloat() - 0.5) * 0.12
        );
    }
}
