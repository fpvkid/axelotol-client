package axelotol.util.autobrew;

import net.minecraft.block.BlockState;
import net.minecraft.fluid.FluidState;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.util.IMinecraft;
import axelotol.util.string.PlayerInteractionHelper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class BlockInteractionHelper implements IMinecraft {

    public static final double MAX_REACH = 4.4;
    private static final double MAX_REACH_SQ = MAX_REACH * MAX_REACH;
    private static final float AIM_TOLERANCE = 2.6F;
    private static final int MAX_SPOT_RAYCASTS = 14;

    private BlockInteractionHelper() {
    }

    public static Vec3d findVisibleSpot(BlockPos pos) {
        return findVisibleSpot(pos, null);
    }

    public static Vec3d findVisibleSpot(BlockPos pos, BlockPos alias) {
        if (mc.world == null || mc.player == null) {
            return null;
        }

        Vec3d eyes = mc.player.getEyePos();
        Box box = interactionBox(pos);
        if (box == null) {
            return null;
        }

        int raycasts = 0;
        for (Vec3d candidate : samplePoints(box, eyes)) {
            if (eyes.squaredDistanceTo(candidate) > MAX_REACH_SQ) {
                continue;
            }
            if (++raycasts > MAX_SPOT_RAYCASTS) {
                break;
            }
            if (hasLineOfSight(eyes, candidate, pos, alias)) {
                return candidate;
            }
        }
        return null;
    }

    private static Box interactionBox(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        VoxelShape shape = state.getOutlineShape(mc.world, pos);
        return shape.isEmpty()
                ? new Box(pos).contract(0.08)
                : shape.getBoundingBox().offset(pos).contract(0.08);
    }

    private static List<Vec3d> samplePoints(Box box, Vec3d eyes) {
        List<Vec3d> points = new ArrayList<>();
        Vec3d center = box.getCenter();
        double cx = center.x;
        double cy = center.y;
        double cz = center.z;
        double hx = (box.maxX - box.minX) / 2.0;
        double hy = (box.maxY - box.minY) / 2.0;
        double hz = (box.maxZ - box.minZ) / 2.0;

        points.add(center);
        double[] fractions = {0.0, 0.55, -0.55};
        for (double fy : fractions) {
            for (double fx : fractions) {
                for (double fz : fractions) {
                    if (fx == 0.0 && fy == 0.0 && fz == 0.0) {
                        continue;
                    }
                    points.add(new Vec3d(cx + fx * hx, cy + fy * hy, cz + fz * hz));
                }
            }
        }
        points.add(new Vec3d(cx, box.maxY, cz));
        points.sort(Comparator.comparingDouble(eyes::squaredDistanceTo));
        return points;
    }

    private static boolean hasLineOfSight(Vec3d eyes, Vec3d target, BlockPos pos, BlockPos alias) {
        BlockHitResult result = mc.world.raycast(new RaycastContext(
                eyes, target,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                mc.player));
        if (result == null || result.getType() != HitResult.Type.BLOCK) {
            return true;
        }
        return result.getBlockPos().equals(pos)
                || (alias != null && result.getBlockPos().equals(alias));
    }

    public static Angle aimAt(Vec3d spot) {
        return MathAngle.calculateAngle(spot);
    }

    public static boolean isAimedAt(Angle desired) {
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        if (server == null) {
            return false;
        }
        return AngleConnection.computeRotationDifference(desired, server) <= AIM_TOLERANCE;
    }

    public static Direction resolveFace(BlockPos pos, Vec3d spot) {
        Vec3d center = Vec3d.ofCenter(pos);
        Vec3d delta = spot.subtract(center);
        double ax = Math.abs(delta.x);
        double ay = Math.abs(delta.y);
        double az = Math.abs(delta.z);

        if (ay >= ax && ay >= az) {
            return delta.y > 0 ? Direction.UP : Direction.DOWN;
        }
        if (ax >= az) {
            return delta.x > 0 ? Direction.EAST : Direction.WEST;
        }
        return delta.z > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    public static void sendInteract(BlockPos pos, Vec3d spot) {
        if (mc.player == null) {
            return;
        }
        BlockHitResult hit = new BlockHitResult(spot, resolveFace(pos, spot), pos, false);
        PlayerInteractionHelper.sendSequencedPacket(
                sequence -> new PlayerInteractBlockC2SPacket(Hand.MAIN_HAND, hit, sequence));
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    public static boolean isWaterSource(BlockPos pos) {
        if (mc.world == null) {
            return false;
        }
        FluidState fluid = mc.world.getFluidState(pos);
        return fluid.isIn(FluidTags.WATER) && !fluid.isEmpty();
    }

    public static double waterSurfaceY(BlockPos pos) {
        if (mc.world == null) {
            return pos.getY() + 0.9;
        }
        float height = mc.world.getFluidState(pos).getHeight(mc.world, pos);
        if (height <= 0.0F) {
            height = 0.9F;
        }
        return pos.getY() + height - 0.05;
    }

    public static BlockPos raycastWater(double distance) {
        if (mc.world == null || mc.player == null) {
            return null;
        }

        Vec3d eyes = mc.player.getEyePos();
        Vec3d end = eyes.add(mc.player.getRotationVec(1.0F).multiply(distance));
        BlockHitResult result = mc.world.raycast(new RaycastContext(
                eyes, end,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.SOURCE_ONLY,
                mc.player));

        if (result == null || result.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        return isWaterSource(result.getBlockPos()) ? result.getBlockPos() : null;
    }

    public static Vec3d findWaterSpot(BlockPos pos) {
        if (mc.world == null || mc.player == null) {
            return null;
        }

        Vec3d eyes = mc.player.getEyePos();
        Vec3d[] probes = {
                new Vec3d(pos.getX() + 0.5, waterSurfaceY(pos), pos.getZ() + 0.5),
                Vec3d.ofCenter(pos),
                new Vec3d(pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5)
        };

        for (Vec3d probe : probes) {
            if (eyes.squaredDistanceTo(probe) > MAX_REACH_SQ) {
                continue;
            }
            BlockHitResult result = mc.world.raycast(new RaycastContext(
                    eyes, probe,
                    RaycastContext.ShapeType.OUTLINE,
                    RaycastContext.FluidHandling.SOURCE_ONLY,
                    mc.player));
            if (result != null && result.getBlockPos().equals(pos)) {
                return probe;
            }
        }
        return null;
    }

    public static boolean withinReach(BlockPos pos) {
        if (mc.player == null) {
            return false;
        }
        return mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos)) <= MAX_REACH_SQ;
    }
}
