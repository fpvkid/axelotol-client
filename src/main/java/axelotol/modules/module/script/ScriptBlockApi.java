package axelotol.modules.module.script;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.RaycastContext;
import axelotol.util.network.Interact;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class ScriptBlockApi {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final int MAX_RADIUS = 48;

    public String id(double x, double y, double z) {
        BlockState state = state(x, y, z);
        return state == null ? "" : Registries.BLOCK.getId(state.getBlock()).toString();
    }

    public String name(double x, double y, double z) {
        BlockState state = state(x, y, z);
        return state == null ? "" : Registries.BLOCK.getId(state.getBlock()).getPath();
    }

    public boolean is(double x, double y, double z, String blockId) {
        return matches(state(x, y, z), normalize(blockId));
    }

    public boolean isAir(double x, double y, double z) {
        BlockState state = state(x, y, z);
        return state == null || state.isAir();
    }

    public boolean isSolid(double x, double y, double z) {
        BlockPos pos = BlockPos.ofFloored(x, y, z);
        BlockState state = state(pos);
        return state != null && state.isSolidBlock(MC.world, pos);
    }

    public boolean isPassable(double x, double y, double z) {
        BlockPos pos = BlockPos.ofFloored(x, y, z);
        BlockState state = state(pos);
        return state == null || state.getCollisionShape(MC.world, pos).isEmpty();
    }

    public boolean isLiquid(double x, double y, double z) {
        BlockState state = state(x, y, z);
        return state != null && !state.getFluidState().isEmpty();
    }

    public boolean isReplaceable(double x, double y, double z) {
        BlockState state = state(x, y, z);
        return state != null && state.isReplaceable();
    }

    public double hardness(double x, double y, double z) {
        BlockPos pos = BlockPos.ofFloored(x, y, z);
        BlockState state = state(pos);
        return state == null ? 0 : state.getHardness(MC.world, pos);
    }

    public int light(double x, double y, double z) {
        return MC.world == null ? 0 : MC.world.getLightLevel(LightType.BLOCK, BlockPos.ofFloored(x, y, z));
    }

    public int skyLight(double x, double y, double z) {
        return MC.world == null ? 0 : MC.world.getLightLevel(LightType.SKY, BlockPos.ofFloored(x, y, z));
    }

    public String biome(double x, double y, double z) {
        if (MC.world == null) return "";
        return MC.world.getBiome(BlockPos.ofFloored(x, y, z)).getKey()
                .map(key -> key.getValue().getPath()).orElse("");
    }

    public int top(double x, double z) {
        if (MC.world == null) return 0;
        int bottom = MC.world.getBottomY();
        for (int y = MC.world.getTopYInclusive(); y > bottom; y--) {
            if (!MC.world.getBlockState(BlockPos.ofFloored(x, y, z)).isAir()) return y;
        }
        return bottom;
    }

    public ScriptVec pos() {
        return MC.player == null ? new ScriptVec(0, 0, 0) : ScriptVec.of(MC.player.getBlockPos());
    }

    public String below() {
        if (MC.player == null) return "";
        BlockPos pos = MC.player.getBlockPos().down();
        return Registries.BLOCK.getId(MC.world.getBlockState(pos).getBlock()).toString();
    }

    public String inside() {
        if (MC.player == null) return "";
        return id(MC.player.getX(), MC.player.getY(), MC.player.getZ());
    }

    public boolean canStand(double x, double y, double z) {
        return isSolid(x, y - 1, z) && isPassable(x, y, z) && isPassable(x, y + 1, z);
    }

    public ScriptVec center(double x, double y, double z) {
        BlockPos pos = BlockPos.ofFloored(x, y, z);
        return new ScriptVec(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    public List<ScriptVec> find(String blockId, double radius) {
        List<ScriptVec> found = new ArrayList<>();
        if (MC.player == null || MC.world == null) return found;
        String target = normalize(blockId);
        int range = (int) Math.min(MAX_RADIUS, Math.max(1, radius));
        BlockPos origin = MC.player.getBlockPos();
        int bottom = MC.world.getBottomY(), topY = MC.world.getTopYInclusive();
        for (int dx = -range; dx <= range; dx++) {
            for (int dy = -range; dy <= range; dy++) {
                int y = origin.getY() + dy;
                if (y < bottom || y > topY) continue;
                for (int dz = -range; dz <= range; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (!matches(MC.world.getBlockState(pos), target)) continue;
                    found.add(ScriptVec.of(pos));
                }
            }
        }
        Vec3d eye = MC.player.getEyePos();
        found.sort(Comparator.comparingDouble(vec -> vec.vec().squaredDistanceTo(eye)));
        return found;
    }

    public ScriptVec nearest(String blockId, double radius) {
        List<ScriptVec> found = find(blockId, radius);
        return found.isEmpty() ? null : found.get(0);
    }

    public int count(String blockId, double radius) {
        return find(blockId, radius).size();
    }

    public ScriptVec target() {
        if (MC.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            return ScriptVec.of(hit.getBlockPos());
        }
        return null;
    }

    public String targetSide() {
        if (MC.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            return hit.getSide().asString();
        }
        return "";
    }

    public ScriptVec raycast(double distance) {
        if (MC.player == null || MC.world == null) return null;
        Vec3d eye = MC.player.getEyePos();
        Vec3d end = eye.add(MC.player.getRotationVec(1f).multiply(Math.max(0.1, distance)));
        HitResult hit = MC.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, MC.player));
        if (hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
            return ScriptVec.of(block.getBlockPos());
        }
        return null;
    }

    public boolean inReach(double x, double y, double z) {
        return Interact.inBlockReach(center(x, y, z).vec());
    }

    public boolean place() {
        if (MC.player == null || MC.interactionManager == null) return false;
        if (!(MC.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
        MC.interactionManager.interactBlock(MC.player, Hand.MAIN_HAND, hit);
        MC.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    public void placeAt(double x, double y, double z, String side, int hotbar) {
        BlockPos pos = BlockPos.ofFloored(x, y, z);
        Direction face = direction(side);
        Vec3d hit = Vec3d.ofCenter(pos).add(face.getOffsetX() * 0.5, face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
        Interact.place(pos, face, hit, Hand.MAIN_HAND, hotbar, true, true);
    }

    public boolean destroy(double x, double y, double z) {
        if (MC.interactionManager == null || MC.player == null) return false;
        BlockPos pos = BlockPos.ofFloored(x, y, z);
        MC.interactionManager.attackBlock(pos, Direction.UP);
        MC.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    public boolean breaking() {
        return MC.interactionManager != null && MC.interactionManager.isBreakingBlock();
    }

    private static String normalize(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String value = raw.trim().toLowerCase(Locale.ROOT);
        return value.contains(":") ? value : "minecraft:" + value;
    }

    private static boolean matches(BlockState state, String target) {
        if (state == null || target.isEmpty()) return false;
        Identifier id = Registries.BLOCK.getId(state.getBlock());
        return id.toString().equals(target);
    }

    private static BlockState state(double x, double y, double z) {
        return state(BlockPos.ofFloored(x, y, z));
    }

    private static BlockState state(BlockPos pos) {
        return MC.world == null ? null : MC.world.getBlockState(pos);
    }

    private static Direction direction(String side) {
        if (side == null) return Direction.UP;
        return switch (side.toLowerCase(Locale.ROOT)) {
            case "down", "bottom" -> Direction.DOWN;
            case "north" -> Direction.NORTH;
            case "south" -> Direction.SOUTH;
            case "west" -> Direction.WEST;
            case "east" -> Direction.EAST;
            default -> Direction.UP;
        };
    }
}
