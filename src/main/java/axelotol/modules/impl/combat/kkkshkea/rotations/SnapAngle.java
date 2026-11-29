package axelotol.modules.impl.combat.kkkshkea.rotations;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.AxelotolClient;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.attack.StrikeManager;
import axelotol.modules.impl.combat.kkkshkea.impl.RotateConstructor;
import java.util.concurrent.ThreadLocalRandom;

public class SnapAngle extends RotateConstructor {
    private final SnapMotion motion = new SnapMotion();
    private Entity target;
    private int holdTicks;
    private Vec3d offset = Vec3d.ZERO;

    public SnapAngle() {
        super("Snap");
    }

    @Override
    public void reset() {
        motion.reset();
        target = null;
        holdTicks = 0;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        offset = new Vec3d(random.nextDouble(-0.03, 0.03), random.nextDouble(-0.025, 0.025), random.nextDouble(-0.03, 0.03));
    }

    @Override
    public Angle limitAngleChange(Angle currentAngle, Angle targetAngle, Vec3d vec3d, Entity entity) {
        if (entity != target) {
            motion.reset();
            holdTicks = 0;
            target = entity;
        }
        boolean attacking = false;
        boolean urgent = false;
        int ticksLeft = 3;
        if (entity != null && targetAngle != null) {
            StrikeManager attack = AxelotolClient.getInstance().getCore().getAttackPerpetrator().getAttackHandler();
            var aura = kkkkk.getInstance();
            var config = aura.getConfig();
            boolean highValue = attack.isHighValueStrikeImminent(config)
                    || (entity instanceof LivingEntity living && living.isGliding())
                    || (mc.player != null && !mc.player.isOnGround() && mc.player.fallDistance > 1.2f);
            float yawGap = Math.abs(MathHelper.wrapDegrees(targetAngle.getYaw() - currentAngle.getYaw()));
            int lookahead = MathHelper.clamp((int) Math.ceil(yawGap / 50f) + 2, 3, 6);
            attacking = highValue || attack.canSwingSoon(lookahead) || attack.canAttack(config, lookahead)
                    || attack.critRequiredWithin(lookahead) || attack.isStrikeImminent();
            urgent = highValue || attack.canAttack(config, 0) || attack.canAttack(config, 1) || attack.critRequiredWithin(1);
            ticksLeft = urgent ? 1 : Math.max(1, attack.ticksUntilFullCharge() - 1);
            if (attacking) {
                boolean inRange = mc.player != null
                        && mc.player.getEyePos().distanceTo(entity.getBoundingBox().getCenter()) <= aura.effectiveReach() + 0.85;
                holdTicks = inRange ? 4 : 2;
            }
        }
        boolean holding = !attacking && holdTicks > 0 && entity != null;
        if (holding) holdTicks--;
        Angle destination = targetAngle;
        if (destination == null || (entity != null && !attacking && !holding)) destination = MathAngle.cameraAngle();
        float yawGap = MathHelper.wrapDegrees(destination.getYaw() - currentAngle.getYaw());
        float pitchGap = destination.getPitch() - currentAngle.getPitch();
        float[] step = urgent && (Math.abs(yawGap) > 110f || Math.abs(pitchGap) > 65f)
                ? new float[] {MathHelper.clamp(yawGap, -145f, 145f), MathHelper.clamp(pitchGap, -85f, 85f)}
                : motion.step(yawGap, pitchGap, ticksLeft, attacking || holding);
        return new Angle(currentAngle.getYaw() + step[0], MathHelper.clamp(currentAngle.getPitch() + step[1], -90f, 90f));
    }

    @Override
    public Vec3d randomValue() {
        return offset;
    }
}
