package axelotol.modules.impl.combat.macetarget.prediction;

import lombok.Getter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.combat.macetarget.state.MaceState.Stage;

@Getter
public class TargetPredictor {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final double SMOOTHING = 0.55;

    private Vec3d velocity = Vec3d.ZERO;
    private Vec3d smoothedVelocity = Vec3d.ZERO;
    private int lastSampleAge = Integer.MIN_VALUE;
    private int targetId = -1;
    private int sampleCount = 0;
    private double turnDamping = 1.0;

    public void update(LivingEntity target) {
        if (target == null || mc.player == null) {
            reset();
            return;
        }
        if (target.getId() != targetId) {
            reset();
            targetId = target.getId();
        }
        if (target.age == lastSampleAge) return;
        lastSampleAge = target.age;

        Vec3d tickDelta = new Vec3d(
                target.getX() - target.lastX,
                target.getY() - target.lastY,
                target.getZ() - target.lastZ
        );
        if (tickDelta.lengthSquared() > 9.0) {
            smoothedVelocity = Vec3d.ZERO;
            velocity = Vec3d.ZERO;
            sampleCount = 0;
            return;
        }

        if (sampleCount > 0 && smoothedVelocity.horizontalLengthSquared() > 1.0E-4 && tickDelta.horizontalLengthSquared() > 1.0E-4) {
            Vec3d prevDir = new Vec3d(smoothedVelocity.x, 0.0, smoothedVelocity.z).normalize();
            Vec3d curDir = new Vec3d(tickDelta.x, 0.0, tickDelta.z).normalize();
            double dot = prevDir.dotProduct(curDir);
            turnDamping = MathHelper.clamp((dot + 0.3) / 1.3, 0.25, 1.0);
        } else {
            turnDamping = 1.0;
        }

        velocity = tickDelta;
        smoothedVelocity = smoothedVelocity.multiply(SMOOTHING).add(tickDelta.multiply(1.0 - SMOOTHING));
        sampleCount++;
    }

    public Vec3d getPredictedPosition(LivingEntity target, Stage stage) {
        if (target == null || mc.player == null) return Vec3d.ZERO;
        Vec3d currentPos = target.getEntityPos();
        if (sampleCount < 1 || smoothedVelocity.horizontalLengthSquared() < 1.0E-4) {
            return currentPos;
        }

        double horizDist = Math.hypot(mc.player.getX() - target.getX(), mc.player.getZ() - target.getZ());
        double dy = Math.max(0.0, mc.player.getY() - target.getY());
        double ticksToReach = switch (stage) {
            case FLYING_UP -> MathHelper.clamp(horizDist / 1.35 + 2.0, 2.0, 14.0);
            case TARGETTING -> MathHelper.clamp(estimateFallTicks(dy, mc.player.getVelocity().y) * 0.75, 2.0, 16.0);
            case ATTACKING -> {
                double fallTicks = estimateFallTicks(Math.max(0.0, dy - 1.5), mc.player.getVelocity().y);
                yield MathHelper.clamp(fallTicks, 1.0, 5.0);
            }
            default -> 2.0;
        };

        double scale = ticksToReach * turnDamping;
        Vec3d step = new Vec3d(smoothedVelocity.x * scale, 0.0, smoothedVelocity.z * scale);
        return clampCollision(target, currentPos, step);
    }

    private double estimateFallTicks(double dy, double startVy) {
        if (dy <= 0.1) return 1.0;
        double vy = Math.min(startVy, -0.08);
        double covered = 0.0;
        int ticks = 0;
        while (covered < dy && ticks < 25) {
            covered += -vy;
            vy = (vy - 0.08) * 0.98;
            ticks++;
        }
        return ticks;
    }

    private Vec3d clampCollision(LivingEntity target, Vec3d start, Vec3d offset) {
        if (mc.world == null) return start.add(offset);
        Box box = target.getBoundingBox();
        int steps = 4;
        Vec3d delta = offset.multiply(1.0 / steps);
        Vec3d pos = start;
        for (int i = 0; i < steps; i++) {
            Box nextBox = box.offset(pos.x - start.x + delta.x, 0.05, pos.z - start.z + delta.z);
            if (!mc.world.isSpaceEmpty(target, nextBox)) break;
            pos = pos.add(delta);
        }
        return pos;
    }

    public boolean isMoving() {
        return smoothedVelocity.horizontalLengthSquared() > 4.0E-4;
    }

    public void reset() {
        velocity = Vec3d.ZERO;
        smoothedVelocity = Vec3d.ZERO;
        lastSampleAge = Integer.MIN_VALUE;
        targetId = -1;
        sampleCount = 0;
        turnDamping = 1.0;
    }
}
