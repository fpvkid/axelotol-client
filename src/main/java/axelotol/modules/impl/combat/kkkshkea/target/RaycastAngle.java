package axelotol.modules.impl.combat.kkkshkea.target;

import lombok.experimental.UtilityClass;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import axelotol.util.IMinecraft;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.attack.StrikerConstructor;

import java.util.Objects;
import java.util.function.Predicate;

@UtilityClass
public class RaycastAngle implements IMinecraft {

    public BlockHitResult raycast(double range, Angle angle, boolean includeFluids) {
        return raycast(Objects.requireNonNull(mc.player).getCameraPosVec(1.0F), range, angle, includeFluids);
    }

    public BlockHitResult raycast(Vec3d vec, double range, Angle angle, boolean includeFluids) {
        Entity entity = mc.getCameraEntity();

        if (entity == null) {
            return null;
        }

        Vec3d rotationVec = angle.toVector();
        Vec3d end = vec.add(rotationVec.x * range, rotationVec.y * range, rotationVec.z * range);

        World world = mc.world;
        if (world == null) {
            return null;
        }

        RaycastContext.FluidHandling fluidHandling = includeFluids ? RaycastContext.FluidHandling.ANY
                : RaycastContext.FluidHandling.NONE;
        RaycastContext context = new RaycastContext(vec, end, RaycastContext.ShapeType.OUTLINE, fluidHandling, entity);

        return world.raycast(context);
    }

    public BlockHitResult raycast(Vec3d start, Vec3d end, RaycastContext.ShapeType shapeType) {
        return raycast(start, end, shapeType, mc.player);
    }

    public BlockHitResult raycast(Vec3d start, Vec3d end, RaycastContext.ShapeType shapeType, Entity entity) {
        return raycast(start, end, shapeType, RaycastContext.FluidHandling.NONE, entity);
    }

    public BlockHitResult raycast(Vec3d start, Vec3d end, RaycastContext.ShapeType shapeType,
            RaycastContext.FluidHandling fluidHandling, Entity entity) {
        if (mc.world == null) {
            return null;
        }
        return mc.world.raycast(new RaycastContext(start, end, shapeType, fluidHandling, entity));
    }

    public BlockHitResult raycastBlocking(Vec3d start, Vec3d end, Entity entity) {
        BlockHitResult solidHit = raycast(start, end, RaycastContext.ShapeType.COLLIDER, entity);
        BlockHitResult webHit = raycastCobweb(start, end);
        if (webHit == null) {
            return solidHit;
        }
        if (solidHit == null || solidHit.getType() != HitResult.Type.BLOCK) {
            return webHit;
        }
        return start.squaredDistanceTo(webHit.getPos()) <= start.squaredDistanceTo(solidHit.getPos())
                ? webHit
                : solidHit;
    }

    private BlockHitResult raycastCobweb(Vec3d start, Vec3d end) {
        if (mc.world == null) {
            return null;
        }
        BlockPos min = BlockPos.ofFloored(Math.min(start.x, end.x), Math.min(start.y, end.y), Math.min(start.z, end.z));
        BlockPos max = BlockPos.ofFloored(Math.max(start.x, end.x), Math.max(start.y, end.y), Math.max(start.z, end.z));
        double bestSq = Double.MAX_VALUE;
        BlockHitResult best = null;
        for (BlockPos cursor : BlockPos.iterate(min, max)) {
            if (!mc.world.getBlockState(cursor).isOf(Blocks.COBWEB)) {
                continue;
            }
            double x = cursor.getX();
            double y = cursor.getY();
            double z = cursor.getZ();
            Box webBox = new Box(x, y, z, x + 1.0D, y + 1.0D, z + 1.0D);
            if (webBox.contains(start)) {
                continue;
            }
            var hit = webBox.raycast(start, end);
            if (hit.isEmpty()) {
                continue;
            }
            double dSq = start.squaredDistanceTo(hit.get());
            if (dSq < bestSq) {
                bestSq = dSq;
                best = new BlockHitResult(hit.get(), Direction.UP, cursor.toImmutable(), false);
            }
        }
        return best;
    }

    public EntityHitResult raytraceEntity(double range, Angle angle, Predicate<Entity> filter) {
        Entity entity = mc.player;
        if (entity == null)
            return null;

        Vec3d cameraVec = entity.getCameraPosVec(1.0F);
        Vec3d rotationVec = angle.toVector();

        Vec3d vec3d3 = cameraVec.add(rotationVec.x * range, rotationVec.y * range, rotationVec.z * range);
        Box box = entity.getBoundingBox().stretch(rotationVec.multiply(range)).expand(1.0, 1.0, 1.0);

        return ProjectileUtil.raycast(entity, cameraVec, vec3d3, box, (e) -> !e.isSpectator() && filter.test(e),
                range * range);
    }

    public boolean rayTrace(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player != null && mc.player.isGliding() && config.getTarget().isGliding()) {
            return true;
        }

        Vec3d look = (AngleConnection.INSTANCE.getServerAngle() != null)
                ? AngleConnection.INSTANCE.getServerAngle().toVector()
                : AngleConnection.INSTANCE.getRotation().toVector();
        return rayTraceLook(config, look);
    }

    public boolean rayTraceCamera(StrikerConstructor.AttackPerpetratorConfigurable config) {
        if (mc.player == null) {
            return false;
        }
        if (mc.player.isGliding() && config.getTarget().isGliding()) {
            return true;
        }
        return rayTraceLook(config, MathAngle.cameraAngle().toVector());
    }

    public boolean hasLineOfSight(StrikerConstructor.AttackPerpetratorConfigurable config, Vec3d look) {
        if (mc.player == null || config == null || config.getTarget() == null) {
            return false;
        }
        double range = config.getMaximumRange();
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(look.multiply(range));
        return intersectsTargetPath(config, eye, end, config.isIgnoreWalls());
    }

    public boolean intersectsTargetPath(StrikerConstructor.AttackPerpetratorConfigurable config, Vec3d start, Vec3d end, boolean ignoreWalls) {
        if (config == null || config.getTarget() == null) {
            return false;
        }

        Box targetBox = config.getTarget().getBoundingBox();

        if (targetBox.contains(start)) {
            return true;
        }

        if (ignoreWalls) {
            return intersectsBox(start, end, targetBox);
        }

        return intersectsBoxVisible(start, end, targetBox);
    }

    private boolean rayTraceLook(StrikerConstructor.AttackPerpetratorConfigurable config, Vec3d look) {
        if (mc.player == null || config == null) {
            return false;
        }
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(look.multiply(config.getMaximumRange()));
        return intersectsTargetPath(config, eye, end, config.isIgnoreWalls());
    }

    public boolean rayTrace(double range, Box box) {
        return rayTrace(AngleConnection.INSTANCE.getRotation().toVector(), range, box);
    }

    public boolean rayTrace(Vec3d clientVec, double range, Box box) {
        Vec3d cameraVec = Objects.requireNonNull(mc.player).getEyePos();
        return box.contains(cameraVec)
                || box.raycast(cameraVec, cameraVec.add(clientVec.multiply(range))).isPresent();
    }

    private boolean intersectsBox(Vec3d start, Vec3d end, Box box) {
        return box.contains(start) || box.raycast(start, end).isPresent();
    }

    private boolean intersectsBoxVisible(Vec3d start, Vec3d end, Box box) {
        if (mc.world == null || mc.player == null) {
            return false;
        }
        if (box.contains(start)) {
            return true;
        }
        java.util.Optional<Vec3d> hitEntity = box.raycast(start, end);
        if (hitEntity.isEmpty()) {
            return false;
        }
        BlockHitResult blockHit = raycastBlocking(start, end, mc.player);
        if (blockHit == null || blockHit.getType() != HitResult.Type.BLOCK) {
            return true;
        }
        double dEnt = start.squaredDistanceTo(hitEntity.get());
        double dBlk = start.squaredDistanceTo(blockHit.getPos());
        if (dBlk < 0.5D) {
            return true;
        }
        return dEnt + 1.0E-4D <= dBlk;
    }
}
