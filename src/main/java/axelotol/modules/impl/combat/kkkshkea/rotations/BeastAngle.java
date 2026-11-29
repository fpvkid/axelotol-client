package axelotol.modules.impl.combat.kkkshkea.rotations;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.AxelotolClient;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.attack.StrikeManager;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import axelotol.modules.impl.combat.kkkshkea.target.RaycastAngle;

public final class BeastAngle extends RotateConstructor {
    private float lastTargetYaw;
    private float lastTargetPitch;
    private float velYaw;
    private float velPitch;
    private Entity lastTarget;

    public BeastAngle() {
        super("Beast/Grim");
    }

    @Override
    public void reset() {
        lastTarget = null;
        lastTargetYaw = 0f;
        lastTargetPitch = 0f;
        velYaw = 0f;
        velPitch = 0f;
    }

    @Override
    public Angle limitAngleChange(Angle current, Angle target, Vec3d vec, Entity entity) {
        if (entity != lastTarget) {
            lastTarget = entity;
            lastTargetYaw = target.getYaw();
            lastTargetPitch = target.getPitch();
            velYaw *= 0.35f;
            velPitch *= 0.35f;
        }
        float rawYaw = MathHelper.wrapDegrees(target.getYaw() - current.getYaw());
        float rawPitch = target.getPitch() - current.getPitch();
        if (entity == null) {
            float capYaw = capStep(62f);
            float capPitch = capStep(42f);
            float sy = clampToward(MathHelper.clamp(rawYaw * 0.80f, -capYaw, capYaw), rawYaw);
            float sp = clampToward(MathHelper.clamp(rawPitch * 0.80f, -capPitch, capPitch), rawPitch);
            velYaw = sy;
            velPitch = sp;
            return new Angle(MathHelper.wrapDegrees(current.getYaw() + sy),
                    MathHelper.clamp(current.getPitch() + sp, -90f, 90f));
        }
        StrikeManager attack = AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler();
        kkkkk aura = kkkkk.getInstance();
        var cfg = aura != null && aura.isState() ? aura.getConfig() : null;
        boolean canAttack = cfg != null && (attack.canAttack(cfg, 0)
                || attack.canAttack(cfg, 3)
                || attack.critRequiredWithin(4)
                || attack.isStrikeImminent()
                || attack.isTargetLeavingRange(cfg)
                || (mc.player != null && (!mc.player.isOnGround() || mc.player.hurtTime > 0)));
        boolean gliding = entity instanceof LivingEntity living && living.isGliding();
        boolean highValue = (cfg != null && attack.isHighValueStrikeImminent(cfg))
                || gliding
                || (mc.player != null && !mc.player.isOnGround() && mc.player.fallDistance > 1.0f);
        float dTargetYaw = MathHelper.wrapDegrees(target.getYaw() - lastTargetYaw);
        float dTargetPitch = target.getPitch() - lastTargetPitch;
        lastTargetYaw = target.getYaw();
        lastTargetPitch = target.getPitch();
        boolean onBox = aura != null && RaycastAngle.rayTrace(current.toVector(), aura.effectiveReach(), entity.getBoundingBox());
        float leadYaw = (!onBox || gliding) && Math.abs(dTargetYaw) < 45f
                ? MathHelper.clamp(dTargetYaw * 0.42f, -12f, 12f) : 0f;
        float leadPitch = (!onBox || gliding) && Math.abs(dTargetPitch) < 35f
                ? MathHelper.clamp(dTargetPitch * 0.42f, -10f, 10f) : 0f;
        float yawDelta = MathHelper.wrapDegrees(target.getYaw() + leadYaw - current.getYaw());
        float pitchDelta = MathHelper.clamp(target.getPitch() + leadPitch, -90f, 90f) - current.getPitch();
        float capYaw = capStep(highValue ? 122f : (canAttack ? 102f : 82f));
        float capPitch = capStep(highValue ? 84f : (canAttack ? 68f : 56f));
        float blend = highValue ? 0.96f : (canAttack ? 0.92f : 0.84f);
        float desiredYaw = MathHelper.clamp(yawDelta, -capYaw, capYaw);
        float desiredPitch = MathHelper.clamp(pitchDelta, -capPitch, capPitch);
        velYaw = velYaw * (1f - blend) + desiredYaw * blend;
        velPitch = velPitch * (1f - blend) + desiredPitch * blend;
        float stepYaw = clampToward(velYaw, yawDelta);
        float stepPitch = clampToward(velPitch, pitchDelta);
        if ((canAttack || highValue) && aura != null) {
            Angle candidate = new Angle(MathHelper.wrapDegrees(current.getYaw() + stepYaw),
                    MathHelper.clamp(current.getPitch() + stepPitch, -90f, 90f));
            if (!RaycastAngle.rayTrace(candidate.toVector(), aura.effectiveReach(), entity.getBoundingBox())) {
                stepYaw = MathHelper.clamp(rawYaw, -capYaw, capYaw);
                stepPitch = MathHelper.clamp(rawPitch, -capPitch, capPitch);
                velYaw = stepYaw;
                velPitch = stepPitch;
            }
        }
        return new Angle(MathHelper.wrapDegrees(current.getYaw() + stepYaw),
                MathHelper.clamp(current.getPitch() + stepPitch, -90f, 90f));
    }

    @Override
    public Vec3d randomValue() {
        return Vec3d.ZERO;
    }
}
