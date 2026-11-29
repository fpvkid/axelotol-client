package axelotol.modules.impl.combat.crystal;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.combat.WebAura;
import axelotol.util.IMinecraft;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CrystalMotion implements IMinecraft {
    private final Map<Integer, Sample> samples = new HashMap<>();
    private int updatedTick = Integer.MIN_VALUE;

    public void update() {
        if (mc.world == null || mc.player == null) return;
        if (updatedTick == mc.player.age) return;
        updatedTick = mc.player.age;
        samples.keySet().removeIf(id -> mc.world.getEntityById(id) == null);
        for (var player : mc.world.getPlayers()) {
            Sample old = samples.get(player.getId());
            Vec3d pos = authoritativePos(player);
            Vec3d rawVel = old == null ? player.getVelocity() : pos.subtract(old.pos);
            if (rawVel.lengthSquared() > 9.0) {
                samples.put(player.getId(), new Sample(pos, Vec3d.ZERO, Vec3d.ZERO, 0.5f));
                continue;
            }
            Vec3d prevVel = old == null ? rawVel : old.velocity();
            Vec3d vel = old == null || player.hurtTime >= 7 ? rawVel : prevVel.multiply(0.22).add(rawVel.multiply(0.78));
            Vec3d accel = old == null ? Vec3d.ZERO : rawVel.subtract(prevVel);
            double hPrev = prevVel.horizontalLength();
            double hRaw = rawVel.horizontalLength();
            float stability;
            if (hPrev < 0.03 && hRaw < 0.03) {
                stability = 1.0f;
            } else if (hPrev < 0.02 || hRaw < 0.02) {
                stability = 0.45f;
            } else {
                double cos = (prevVel.x * rawVel.x + prevVel.z * rawVel.z) / (hPrev * hRaw);
                stability = Math.clamp((float) ((cos + 1.0) * 0.5), 0.15f, 1.0f);
            }
            samples.put(player.getId(), new Sample(pos, vel, accel, stability));
        }
    }

    public Vec3d authoritativePos(LivingEntity entity) {
        if (entity == null) return Vec3d.ZERO;
        Vec3d renderPos = entity.getEntityPos();
        if (entity == mc.player) return renderPos;
        Vec3d tracked = entity.getTrackedPosition().getPos();
        if (tracked != null && tracked.squaredDistanceTo(renderPos) <= 16.0) {
            return tracked;
        }
        return renderPos;
    }

    public Box authoritativeBox(LivingEntity entity) {
        if (entity == null) return null;
        Box base = entity.getBoundingBox();
        if (entity == mc.player) return base;
        Vec3d renderPos = entity.getEntityPos();
        Vec3d auth = authoritativePos(entity);
        if (auth.squaredDistanceTo(renderPos) <= 1e-6) return base;
        return base.offset(auth.x - renderPos.x, auth.y - renderPos.y, auth.z - renderPos.z);
    }

    public Vec3d velocity(LivingEntity entity) {
        if (entity == null) return Vec3d.ZERO;
        if (entity == mc.player) return entity.getVelocity();
        Sample sample = samples.get(entity.getId());
        return sample != null ? sample.velocity() : entity.getVelocity();
    }

    public float stability(LivingEntity entity) {
        if (entity == null) return 1.0f;
        Sample sample = samples.get(entity.getId());
        return sample != null ? sample.stability() : 1.0f;
    }

    public Box predict(LivingEntity entity, int ticks) {
        Box box = authoritativeBox(entity);
        if (box == null) return null;
        if (ticks <= 0 || mc.world == null || WebAura.isEntityWebbed(entity)) return box;
        Sample sample = samples.get(entity.getId());
        Vec3d velocity = entity == mc.player || sample == null ? entity.getVelocity() : sample.velocity();
        Vec3d accel = entity == mc.player || sample == null ? Vec3d.ZERO : sample.accel();
        float stability = entity == mc.player || sample == null ? 1.0f : sample.stability();
        if (velocity.lengthSquared() > 9.0) return box;
        boolean onGround = entity.isOnGround();
        boolean noGravity = entity.hasNoGravity();
        boolean slowFall = entity.hasStatusEffect(StatusEffects.SLOW_FALLING);
        for (int i = 0; i < Math.min(ticks, 10); i++) {
            if (onGround && entity.hurtTime == 0 && stability >= 0.55f) {
                double ax = MathHelper.clamp(accel.x * 0.35, -0.06, 0.06);
                double az = MathHelper.clamp(accel.z * 0.35, -0.06, 0.06);
                double nx = velocity.x + ax;
                double nz = velocity.z + az;
                double maxH = Math.max(velocity.horizontalLength(), 0.36);
                double h = Math.hypot(nx, nz);
                if (h > maxH && h > 1e-6) {
                    double scale = maxH / h;
                    nx *= scale;
                    nz *= scale;
                }
                velocity = new Vec3d(nx, velocity.y, nz);
            }
            Vec3d move = collideWithStep(entity, velocity, box, onGround);
            box = box.offset(move);
            BlockPos feetPos = BlockPos.ofFloored(box.getCenter().x, box.minY + 0.05, box.getCenter().z);
            if (mc.world.getBlockState(feetPos).isOf(Blocks.COBWEB)) {
                break;
            }
            onGround = (onGround && velocity.y <= 0) || (move.y != velocity.y && velocity.y < 0);
            double hDrag = (onGround && entity.hurtTime == 0 && stability >= 0.55f) ? 0.96 : 0.91;
            double gravity = noGravity ? 0.0 : (slowFall && move.y <= 0.0 ? 0.01 : 0.08);
            velocity = new Vec3d(
                    Math.abs(move.x - velocity.x) > 1e-5 ? 0 : velocity.x * hDrag,
                    onGround ? 0 : (move.y - gravity) * 0.98,
                    Math.abs(move.z - velocity.z) > 1e-5 ? 0 : velocity.z * hDrag);
        }
        return box;
    }

    public Box predict(LivingEntity entity, float ticks) {
        Box b0 = authoritativeBox(entity);
        if (b0 == null || ticks <= 0.01f || mc.world == null || WebAura.isEntityWebbed(entity)) return b0;
        int whole = MathHelper.floor(ticks);
        float frac = ticks - whole;
        Box base = whole == 0 ? b0 : predict(entity, whole);
        if (frac <= 0.02f) return base;
        Box next = predict(entity, whole + 1);
        return base.offset(
                (next.minX - base.minX) * frac,
                (next.minY - base.minY) * frac,
                (next.minZ - base.minZ) * frac);
    }

    private Vec3d collideWithStep(LivingEntity entity, Vec3d velocity, Box box, boolean onGround) {
        Vec3d move = Entity.adjustMovementForCollisions(entity, velocity, box, mc.world, List.of());
        boolean xCollide = Math.abs(move.x - velocity.x) > 1e-5;
        boolean zCollide = Math.abs(move.z - velocity.z) > 1e-5;
        boolean stepPossible = onGround || (Math.abs(move.y - velocity.y) > 1e-5 && velocity.y < 0);
        double step = entity.getStepHeight();
        if (step > 0 && stepPossible && (xCollide || zCollide)) {
            Vec3d stepAdjust = Entity.adjustMovementForCollisions(
                    entity, new Vec3d(velocity.x, step, velocity.z), box, mc.world, List.of());
            if (stepAdjust.horizontalLengthSquared() > move.horizontalLengthSquared()) {
                return stepAdjust.add(Entity.adjustMovementForCollisions(
                        entity, new Vec3d(0.0, -stepAdjust.y + velocity.y, 0.0), box.offset(stepAdjust), mc.world, List.of()));
            }
        }
        return move;
    }

    public void clear() {
        samples.clear();
        updatedTick = Integer.MIN_VALUE;
    }

    private record Sample(Vec3d pos, Vec3d velocity, Vec3d accel, float stability) {}
}
