package axelotol.modules.impl.render.opt;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BeaconBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.EndGatewayBlockEntity;
import net.minecraft.block.entity.EndPortalBlockEntity;
import net.minecraft.block.entity.StructureBlockBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

public final class CullEngine {
    private static final double WALL_MIN_ENTITY_SQ = 64.0;
    private static final double WALL_MIN_BE_SQ = 49.0;
    private static final int MAX_STEPS = 64;
    private static final int ENTITY_TTL = 4;
    private static final int BE_TTL = 5;
    private static final Int2LongOpenHashMap ENTITY_CACHE = new Int2LongOpenHashMap(512);
    private static final Long2LongOpenHashMap BE_CACHE = new Long2LongOpenHashMap(512);
    private static final BlockPos.Mutable PROBE = new BlockPos.Mutable();
    private static long frame = 1L;
    private static double prevCamX = Double.NaN;
    private static double prevCamY = Double.NaN;
    private static double prevCamZ = Double.NaN;
    private static boolean camSteady;

    static {
        ENTITY_CACHE.defaultReturnValue(Long.MIN_VALUE);
        BE_CACHE.defaultReturnValue(Long.MIN_VALUE);
    }

    @FunctionalInterface
    public interface OpaqueCheck {
        boolean isOpaque(int x, int y, int z);
    }

    private CullEngine() {}

    public static void beginFrame(double camX, double camY, double camZ) {
        frame++;
        if (Double.isFinite(prevCamX)) {
            double dx = camX - prevCamX;
            double dy = camY - prevCamY;
            double dz = camZ - prevCamZ;
            camSteady = dx * dx + dy * dy + dz * dz < 0.09;
        } else {
            camSteady = false;
        }
        prevCamX = camX;
        prevCamY = camY;
        prevCamZ = camZ;
        if (ENTITY_CACHE.size() > 4096) ENTITY_CACHE.clear();
        if (BE_CACHE.size() > 4096) BE_CACHE.clear();
    }

    public static void clear() {
        ENTITY_CACHE.clear();
        BE_CACHE.clear();
        prevCamX = Double.NaN;
        camSteady = false;
    }

    public static boolean shouldCullEntity(Entity entity, double camX, double camY, double camZ) {
        if (!OptConfig.active || entity == null) return false;
        if (entity instanceof ArmorStandEntity && OptConfig.stripArmorStands) return true;
        if (isProtectedEntity(entity)) return false;
        double dx = entity.getX() - camX;
        double dy = entity.getY() + entity.getHeight() * 0.5 - camY;
        double dz = entity.getZ() - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        if (OptConfig.entityLod) {
            if (entity instanceof ItemEntity && distSq > OptConfig.itemLodDistSq) return true;
            if (entity instanceof ExperienceOrbEntity && distSq > OptConfig.xpLodDistSq) return true;
            if ((entity instanceof AbstractDecorationEntity || entity instanceof ArmorStandEntity)
                    && distSq > OptConfig.decorLodDistSq) return true;
        }
        if (!OptConfig.wallCull || distSq < WALL_MIN_ENTITY_SQ) return false;
        World world = entity.getEntityWorld();
        if (world == null) return false;
        int id = entity.getId();
        long entry = ENTITY_CACHE.get(id);
        if (camSteady && entry != Long.MIN_VALUE) {
            long age = frame - (entry >>> 1);
            if (age < ENTITY_TTL) return (entry & 1L) == 0L;
        }
        Box box = entity.getBoundingBox();
        boolean visible = isBoxVisible(world, camX, camY, camZ, box);
        ENTITY_CACHE.put(id, ((frame + (id & 3)) << 1) | (visible ? 1L : 0L));
        return !visible;
    }

    public static boolean shouldCullBlockEntity(BlockEntity be, double camX, double camY, double camZ) {
        if (!OptConfig.active || be == null) return false;
        if (be instanceof BeaconBlockEntity || be instanceof EndGatewayBlockEntity
                || be instanceof EndPortalBlockEntity || be instanceof StructureBlockBlockEntity) {
            return false;
        }
        BlockPos bp = be.getPos();
        double cx = bp.getX() + 0.5;
        double cy = bp.getY() + 0.5;
        double cz = bp.getZ() + 0.5;
        double dx = cx - camX;
        double dy = cy - camY;
        double dz = cz - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        if (OptConfig.entityLod && distSq > OptConfig.beLodDistSq) return true;
        if (!OptConfig.wallCull || distSq < WALL_MIN_BE_SQ) return false;
        World world = be.getWorld();
        if (world == null) return false;
        long key = bp.asLong();
        long entry = BE_CACHE.get(key);
        if (camSteady && entry != Long.MIN_VALUE) {
            long age = frame - (entry >>> 1);
            if (age < BE_TTL) return (entry & 1L) == 0L;
        }
        boolean visible = !isOccluded(world, camX, camY, camZ, cx, cy, cz)
                || !isOccluded(world, camX, camY, camZ, cx, bp.getY() + 0.88, cz);
        BE_CACHE.put(key, ((frame + (key & 3L)) << 1) | (visible ? 1L : 0L));
        return !visible;
    }

    public static boolean shouldSkipShadow(Entity entity, double distSq) {
        if (!OptConfig.active || !OptConfig.entityLod) return false;
        if (OptConfig.shadowDistSq <= 0.0) return true;
        if (entity instanceof ItemEntity || entity instanceof ExperienceOrbEntity || entity instanceof ArmorStandEntity) {
            return true;
        }
        return distSq > OptConfig.shadowDistSq;
    }

    public static boolean shouldCollapseItemStack(double distSq) {
        return OptConfig.active && OptConfig.entityLod
                && (OptConfig.stackMergeDistSq <= 0.0 || distSq > OptConfig.stackMergeDistSq);
    }

    private static boolean isProtectedEntity(Entity entity) {
        return entity instanceof PlayerEntity
                || entity instanceof EndCrystalEntity
                || entity instanceof ProjectileEntity
                || entity instanceof TntEntity
                || entity instanceof WitherEntity
                || entity instanceof EnderDragonEntity
                || entity.isGlowing();
    }

    private static boolean isBoxVisible(World world, double cx, double cy, double cz, Box box) {
        double mx = (box.minX + box.maxX) * 0.5;
        double my = (box.minY + box.maxY) * 0.5;
        double mz = (box.minZ + box.maxZ) * 0.5;
        if (!isOccluded(world, cx, cy, cz, mx, my, mz)) return true;
        double hiY = box.maxY - 0.08;
        if (!isOccluded(world, cx, cy, cz, mx, hiY, mz)) return true;
        if (!isOccluded(world, cx, cy, cz, box.minX + 0.05, hiY, box.minZ + 0.05)) return true;
        if (!isOccluded(world, cx, cy, cz, box.maxX - 0.05, hiY, box.maxZ - 0.05)) return true;
        return !isOccluded(world, cx, cy, cz, mx, box.minY + 0.12, mz);
    }

    private static boolean isOccluded(World world, double x0, double y0, double z0, double x1, double y1, double z1) {
        WorldProbe probe = WORLD_PROBE;
        probe.world = world;
        probe.minY = world.getBottomY();
        probe.maxY = probe.minY + world.getHeight() - 1;
        try {
            return isSegmentOccluded(probe, x0, y0, z0, x1, y1, z1, MAX_STEPS);
        } finally {
            probe.world = null;
        }
    }

    private static final WorldProbe WORLD_PROBE = new WorldProbe();

    private static final class WorldProbe implements OpaqueCheck {
        World world;
        int minY, maxY;

        @Override
        public boolean isOpaque(int x, int y, int z) {
            if (y < minY || y > maxY) return false;
            PROBE.set(x, y, z);
            BlockState s = world.getBlockState(PROBE);
            return s.isOpaqueFullCube();
        }
    }

    public static boolean isSegmentOccluded(OpaqueCheck opaque, double x0, double y0, double z0,
                                            double x1, double y1, double z1, int maxSteps) {
        int x = fastFloor(x0);
        int y = fastFloor(y0);
        int z = fastFloor(z0);
        int tx = fastFloor(x1);
        int ty = fastFloor(y1);
        int tz = fastFloor(z1);
        if (x == tx && y == ty && z == tz) return false;
        double dx = x1 - x0;
        double dy = y1 - y0;
        double dz = z1 - z0;
        int stepX = dx > 0 ? 1 : (dx < 0 ? -1 : 0);
        int stepY = dy > 0 ? 1 : (dy < 0 ? -1 : 0);
        int stepZ = dz > 0 ? 1 : (dz < 0 ? -1 : 0);
        double tDeltaX = stepX != 0 ? Math.abs(1.0 / dx) : Double.POSITIVE_INFINITY;
        double tDeltaY = stepY != 0 ? Math.abs(1.0 / dy) : Double.POSITIVE_INFINITY;
        double tDeltaZ = stepZ != 0 ? Math.abs(1.0 / dz) : Double.POSITIVE_INFINITY;
        double tMaxX = stepX != 0 ? ((stepX > 0 ? (x + 1.0 - x0) : (x0 - x)) * tDeltaX) : Double.POSITIVE_INFINITY;
        double tMaxY = stepY != 0 ? ((stepY > 0 ? (y + 1.0 - y0) : (y0 - y)) * tDeltaY) : Double.POSITIVE_INFINITY;
        double tMaxZ = stepZ != 0 ? ((stepZ > 0 ? (z + 1.0 - z0) : (z0 - z)) * tDeltaZ) : Double.POSITIVE_INFINITY;
        for (int i = 0; i < maxSteps; i++) {
            if (tMaxX < tMaxY) {
                if (tMaxX < tMaxZ) {
                    x += stepX;
                    tMaxX += tDeltaX;
                } else {
                    z += stepZ;
                    tMaxZ += tDeltaZ;
                }
            } else {
                if (tMaxY < tMaxZ) {
                    y += stepY;
                    tMaxY += tDeltaY;
                } else {
                    z += stepZ;
                    tMaxZ += tDeltaZ;
                }
            }
            if (x == tx && y == ty && z == tz) return false;
            if (opaque.isOpaque(x, y, z)) return true;
        }
        return false;
    }

    private static int fastFloor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }
}
