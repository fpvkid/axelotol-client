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

public class RWAngle extends RotateConstructor {
    private float lastTargetYaw;
    private float lastTargetPitch;
    private int reactionDelay;
    private float lagYaw;
    private float lagPitch;
    private int driftTicks;
    private Entity lastTarget;

    public RWAngle() {
        super("ReallyWorld");
    }

    @Override
    public void reset() {
        lastTarget = null;
        lastTargetYaw = 0f;
        lastTargetPitch = 0f;
        reactionDelay = 0;
        lagYaw = 0f;
        lagPitch = 0f;
        driftTicks = 0;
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
            driftTicks = 0;
        }
        if (entity == null || !aura.isState()) {
            Angle delta = MathAngle.calculateDelta(currentAngle, targetAngle);
            float dy = MathHelper.wrapDegrees(delta.getYaw());
            float dp = delta.getPitch();
            float stepY = clampToward(MathHelper.clamp(dy * 0.78f, -capStep(58f), capStep(58f)), dy);
            float stepP = clampToward(MathHelper.clamp(dp * 0.78f, -capStep(40f), capStep(40f)), dp);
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

        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (driftTicks > 0) {
            driftTicks--;
        } else if (!canAttack && !highValue && r.nextFloat() < 0.08f) {
            driftTicks = r.nextInt(1, 3);
        }

        boolean onBox = RaycastAngle.rayTrace(
                AngleConnection.INSTANCE.getRotation().toVector(), aura.effectiveReach(), entity.getBoundingBox());
        float leadYaw = (!onBox || gliding) && Math.abs(signedYawDelta) < 45f
                ? MathHelper.clamp(signedYawDelta * 0.35f, -10f, 10f) : 0f;
        float leadPitch = (!onBox || gliding) && Math.abs(signedPitchDelta) < 35f
                ? MathHelper.clamp(signedPitchDelta * 0.35f, -8f, 8f) : 0f;

        Angle angleDelta = MathAngle.calculateDelta(currentAngle, targetAngle);
        float rawYawDelta = MathHelper.wrapDegrees(angleDelta.getYaw());
        float rawPitchDelta = angleDelta.getPitch();
        float yawDelta = MathHelper.wrapDegrees(rawYawDelta + leadYaw);
        float pitchDelta = MathHelper.clamp(targetAngle.getPitch() + leadPitch, -90f, 90f) - currentAngle.getPitch();
        float rotationDifference = Math.max(0.002f, (float) Math.hypot(Math.abs(yawDelta), Math.abs(pitchDelta)));

        float urgency = RotationDynamics.urgencyFromAngleDiff(rotationDifference);
        float base;
        if (highValue) {
            base = 0.98f;
        } else if (canAttack) {
            base = aura.isAdaptiveBoostActive()
                    ? 0.96f + r.nextFloat() * 0.03f
                    : MathHelper.lerp(urgency, 0.88f, 0.98f);
        } else {
            base = MathHelper.lerp(urgency, 0.64f, 0.94f);
            base = MathHelper.clamp(base * RotationDynamics.rwSpeedMultiplier(urgency), 0.56f, 0.98f);
        }
        if (driftTicks > 0 && !highValue) {
            base *= 0.94f + r.nextFloat() * 0.05f;
        }

        HumanRotationEmulator emu = HumanRotationEmulator.get();
        float speed = emu.humanizeSpeed(base, yawDelta, pitchDelta, rotationDifference, canAttack || highValue);

        float capYaw = capStep((highValue ? 114f : (canAttack ? 92f : 68f)) + r.nextFloat() * 10f);
        float capPitch = capStep((highValue ? 78f : (canAttack ? 60f : 44f)) + r.nextFloat() * 8f);

        float moveYaw = MathHelper.clamp(yawDelta, -capYaw, capYaw);
        float movePitch = MathHelper.clamp(pitchDelta, -capPitch, capPitch);

        float jy;
        float jp;
        if (canAttack || highValue) {
            jy = (r.nextFloat() - 0.5f) * 0.035f;
            jp = (r.nextFloat() - 0.5f) * 0.025f;
        } else {
            jy = RotationDynamics.microYawJitter() * 0.40f + (r.nextFloat() - 0.5f) * 0.14f + emu.yawNoiseOffset(false);
            jp = RotationDynamics.microPitchJitter() * 0.34f + (r.nextFloat() - 0.5f) * 0.10f + emu.pitchNoiseOffset(false);
        }
        if (driftTicks > 0 && !highValue) {
            jy += (r.nextFloat() - 0.5f) * 0.20f;
            jp += (r.nextFloat() - 0.5f) * 0.12f;
        }

        float accelPerturb = (canAttack || highValue) ? 1f : 1f + (r.nextFloat() - 0.5f) * 0.06f;
        float stepYaw = clampToward(moveYaw * accelPerturb * speed + jy, yawDelta);
        float stepPitch = clampToward(movePitch * accelPerturb * speed + jp, pitchDelta);
        if (canAttack || highValue) {
            Angle candidate = new Angle(MathHelper.wrapDegrees(currentAngle.getYaw() + stepYaw),
                    MathHelper.clamp(currentAngle.getPitch() + stepPitch, -90f, 90f));
            if (!RaycastAngle.rayTrace(candidate.toVector(), aura.effectiveReach(), entity.getBoundingBox())) {
                stepYaw = MathHelper.clamp(rawYawDelta, -capYaw, capYaw);
                stepPitch = MathHelper.clamp(rawPitchDelta, -capPitch, capPitch);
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
                (r.nextFloat() - 0.5) * 0.26,
                (r.nextFloat() - 0.5) * 0.15,
                (r.nextFloat() - 0.5) * 0.26
        );
    }
}
