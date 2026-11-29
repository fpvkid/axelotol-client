package axelotol.modules.impl.cosmetics.pet;

import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkStatus;

final class PetTerrain implements PetMotion.Terrain {
    private final ClientWorld world;
    private final double radius, height;

    PetTerrain(ClientWorld world, double radius, double height) {
        this.world = world;
        this.radius = radius;
        this.height = height;
    }

    @Override
    public double floor(Vec3d point, double up, double down) {
        if (!loaded(point)) return Double.NaN;
        Box search = new Box(point.x - radius, point.y - down, point.z - radius,
                point.x + radius, point.y + up + 0.001, point.z + radius);
        double floor = Double.NaN;
        for (var shape : world.getBlockCollisions(null, search)) {
            for (Box box : shape.getBoundingBoxes()) {
                if (box.maxY > point.y + up + 0.001 || box.maxY < point.y - down) continue;
                if (!Double.isNaN(floor) && box.maxY <= floor) continue;
                Vec3d candidate = new Vec3d(point.x, box.maxY, point.z);
                if (clear(candidate)) floor = box.maxY;
            }
        }
        return floor;
    }

    @Override
    public boolean clear(Vec3d feet) {
        if (!loaded(feet)) return false;
        BlockPos ground = BlockPos.ofFloored(feet.add(0, -0.01, 0));
        var block = world.getBlockState(ground);
        if (block.isOf(Blocks.CACTUS) || block.isOf(Blocks.MAGMA_BLOCK) || block.isOf(Blocks.CAMPFIRE)
                || block.isOf(Blocks.SOUL_CAMPFIRE) || world.getFluidState(ground).isIn(FluidTags.LAVA)) return false;
        Box body = new Box(feet.x - radius, feet.y + 0.02, feet.z - radius,
                feet.x + radius, feet.y + height, feet.z + radius);
        return world.isSpaceEmpty(null, body) && !world.getFluidState(BlockPos.ofFloored(feet)).isIn(FluidTags.LAVA);
    }

    private boolean loaded(Vec3d point) {
        BlockPos pos = BlockPos.ofFloored(point);
        return point.y >= world.getBottomY() && world.getChunkManager().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false) != null;
    }
}
