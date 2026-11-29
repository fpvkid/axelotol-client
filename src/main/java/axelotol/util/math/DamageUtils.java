package axelotol.util.math;

import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import axelotol.util.IMinecraft;

public class DamageUtils implements IMinecraft {

    public static float calculateDamage(Vec3d explosionPos, LivingEntity target) {
        return calculateDamage(explosionPos, target, target.getBoundingBox(), null, null);
    }

    public static float calculateDamage(Vec3d explosionPos, LivingEntity target, Box predictedBox) {
        return calculateDamage(explosionPos, target, predictedBox, null, null);
    }

    public static float calculateDamage(Vec3d explosionPos, LivingEntity target, Box predictedBox,
                                        BlockPos ignoredBlock, BlockPos virtualBlock) {
        if (mc.world == null) return 0f;
        Vec3d targetPos = predictedBox.getCenter().add(0, -predictedBox.getLengthY() / 2.0, 0);
        double distance = Math.sqrt(targetPos.squaredDistanceTo(explosionPos));
        if (distance > 12.0) return 0f;

        double exposure = getExposure(explosionPos, target, predictedBox, ignoredBlock, virtualBlock);
        double impact = (1.0 - (distance / 12.0)) * exposure;
        float damage = (float) ((impact * impact + impact) / 2.0 * 7.0 * 12.0 + 1.0);

        if (mc.world.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) return 0f;
        if (mc.world.getDifficulty() == net.minecraft.world.Difficulty.EASY) {
            damage = Math.min(damage / 2f + 1f, damage);
        } else if (mc.world.getDifficulty() == net.minecraft.world.Difficulty.HARD) {
            damage = damage * 3f / 2f;
        }

        damage = DamageUtil.getDamageLeft(target, damage, mc.world.getDamageSources().explosion(null),
                (float) target.getArmor(), (float) target.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS));
        if (target.hasStatusEffect(StatusEffects.RESISTANCE)) {
            int resistanceLevel = target.getStatusEffect(StatusEffects.RESISTANCE).getAmplifier() + 1;
            damage = Math.max(0f, damage * (1.0f - (resistanceLevel * 0.2f)));
        }
        return Math.max(0f, damage * 0.35f);
    }

    public static float getExposure(Vec3d source, Entity entity) {
        return getExposure(source, entity, entity.getBoundingBox(), null, null);
    }

    public static float getExposure(Vec3d source, Entity entity, Box box) {
        return getExposure(source, entity, box, null, null);
    }

    public static float getExposure(Vec3d source, Entity entity, Box box, BlockPos ignoredBlock, BlockPos virtualBlock) {
        double d = 1.0 / ((box.maxX - box.minX) * 2.0 + 1.0);
        double e = 1.0 / ((box.maxY - box.minY) * 2.0 + 1.0);
        double f = 1.0 / ((box.maxZ - box.minZ) * 2.0 + 1.0);
        double g = (1.0 - Math.floor(1.0 / d) * d) / 2.0;
        double h = (1.0 - Math.floor(1.0 / f) * f) / 2.0;
        if (d < 0.0 || e < 0.0 || f < 0.0) return 0.0f;

        Box virtualBox = virtualBlock != null ? new Box(virtualBlock) : null;
        int clearRays = 0;
        int totalRays = 0;

        for (double k = 0.0; k <= 1.0; k += d) {
            for (double l = 0.0; l <= 1.0; l += e) {
                for (double m = 0.0; m <= 1.0; m += f) {
                    double n = MathHelper.lerp(k, box.minX, box.maxX);
                    double o = MathHelper.lerp(l, box.minY, box.maxY);
                    double p = MathHelper.lerp(m, box.minZ, box.maxZ);
                    Vec3d start = new Vec3d(n + g, o, p + h);
                    if (isRayClear(start, source, entity, ignoredBlock, virtualBox)) {
                        clearRays++;
                    }
                    totalRays++;
                }
            }
        }
        return (float) clearRays / (float) totalRays;
    }

    private static boolean isRayClear(Vec3d start, Vec3d end, Entity entity, BlockPos ignoredBlock, Box virtualBox) {
        if (virtualBox != null && (virtualBox.contains(start) || virtualBox.raycast(start, end).isPresent())) {
            return false;
        }
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                start, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, entity));
        if (hit.getType() == HitResult.Type.MISS) return true;
        if (ignoredBlock == null || !hit.getBlockPos().equals(ignoredBlock)) return false;

        Vec3d dir = end.subtract(start);
        double len = dir.length();
        if (len < 1e-4) return true;
        Vec3d step = dir.multiply(1.0 / len);
        Vec3d resume = hit.getPos();
        Box igBox = new Box(ignoredBlock).expand(0.01);
        for (int s = 0; s < 12 && igBox.contains(resume); s++) {
            resume = resume.add(step.multiply(0.12));
        }
        if (resume.squaredDistanceTo(start) >= end.squaredDistanceTo(start)) return true;
        BlockHitResult second = mc.world.raycast(new RaycastContext(
                resume, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, entity));
        return second.getType() == HitResult.Type.MISS
                || (second.getBlockPos().equals(ignoredBlock));
    }
}
