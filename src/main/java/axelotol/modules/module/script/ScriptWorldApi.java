package axelotol.modules.module.script;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.RaycastContext;
import org.mozilla.javascript.NativeArray;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ScriptWorldApi {
    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public boolean present() {
        MinecraftClient mc = mc();
        return mc != null && mc.world != null;
    }

    public String dimension() {
        if (!present()) return "";
        return mc().world.getRegistryKey().getValue().toString();
    }

    public int entityCount() {
        if (!present()) return 0;
        int n = 0;
        for (Entity ignored : mc().world.getEntities()) n++;
        return n;
    }

    public int playerCount() {
        return present() ? mc().world.getPlayers().size() : 0;
    }

    public List<String> players() {
        List<String> names = new ArrayList<>();
        if (!present()) return names;
        for (PlayerEntity p : mc().world.getPlayers()) names.add(p.getName().getString());
        return names;
    }

    public List<Entity> entities() {
        List<Entity> out = new ArrayList<>();
        if (!present()) return out;
        for (Entity e : mc().world.getEntities()) out.add(e);
        return out;
    }

    public ScriptVec spawnPos() {
        if (!present()) return new ScriptVec(0, 0, 0);
        return ScriptVec.of(mc().world.getSpawnPoint().getPos());
    }

    public double borderSize() {
        return present() ? mc().world.getWorldBorder().getSize() : 0;
    }

    public ScriptVec borderCenter() {
        if (!present()) return new ScriptVec(0, 0, 0);
        var b = mc().world.getWorldBorder();
        return new ScriptVec(b.getCenterX(), 0, b.getCenterZ());
    }

    public int seaLevel() {
        return present() ? mc().world.getSeaLevel() : 63;
    }

    public int heightAt(double x, double z) {
        if (!present()) return 0;
        return mc().world.getTopY(Heightmap.Type.WORLD_SURFACE, (int) Math.floor(x), (int) Math.floor(z));
    }

    public boolean isChunkLoaded(double x, double z) {
        if (!present()) return false;
        return mc().world.getChunkManager().isChunkLoaded(((int) Math.floor(x)) >> 4, ((int) Math.floor(z)) >> 4);
    }

    public Map<String, Object> raycastBlock(double maxDist, boolean fluids) {
        MinecraftClient mc = mc();
        if (mc == null || mc.world == null || mc.player == null) return null;
        Vec3d start = mc.player.getEyePos();
        Vec3d end = start.add(mc.player.getRotationVec(1.0f).multiply(Math.max(0.5, maxDist)));
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                start, end, RaycastContext.ShapeType.OUTLINE,
                fluids ? RaycastContext.FluidHandling.ANY : RaycastContext.FluidHandling.NONE,
                mc.player));
        if (hit == null || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.world.getBlockState(pos);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("x", pos.getX());
        out.put("y", pos.getY());
        out.put("z", pos.getZ());
        out.put("side", hit.getSide().asString());
        out.put("id", Registries.BLOCK.getId(state.getBlock()).toString());
        return out;
    }

    public Entity raycastEntity(double maxDist) {
        MinecraftClient mc = mc();
        if (mc == null || mc.world == null || mc.player == null) return null;
        Vec3d start = mc.player.getEyePos();
        Vec3d dir = mc.player.getRotationVec(1.0f);
        Vec3d end = start.add(dir.multiply(Math.max(0.5, maxDist)));
        Box search = mc.player.getBoundingBox().stretch(dir.multiply(maxDist)).expand(1.0);
        Entity best = null;
        double bestSq = maxDist * maxDist;
        for (Entity e : mc.world.getOtherEntities(mc.player, search, Entity::isAlive)) {
            var opt = e.getBoundingBox().expand(e.getTargetingMargin()).raycast(start, end);
            if (opt.isPresent()) {
                double dSq = start.squaredDistanceTo(opt.get());
                if (dSq < bestSq) {
                    bestSq = dSq;
                    best = e;
                }
            }
        }
        return best;
    }

    public boolean canSeePoint(double x, double y, double z) {
        MinecraftClient mc = mc();
        if (mc == null || mc.world == null || mc.player == null) return false;
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                mc.player.getEyePos(), new Vec3d(x, y, z),
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS;
    }

    public List<ScriptVec> findBlocks(NativeArray ids, double radius, int limit) {
        List<ScriptVec> out = new ArrayList<>();
        MinecraftClient mc = mc();
        if (mc == null || mc.world == null || mc.player == null || ids == null) return out;
        Set<String> targets = new HashSet<>();
        for (int i = 0; i < ids.getLength(); i++) {
            Object v = ids.get(i);
            if (v != null) targets.add(v.toString().toLowerCase(Locale.ROOT));
        }
        if (targets.isEmpty()) return out;
        int r = (int) Math.max(1, Math.min(96, Math.round(radius)));
        int cap = Math.max(1, Math.min(2048, limit));
        BlockPos origin = mc.player.getBlockPos();
        BlockPos.Mutable cursor = new BlockPos.Mutable();
        for (int dx = -r; dx <= r && out.size() < cap; dx++) {
            for (int dy = -r; dy <= r && out.size() < cap; dy++) {
                for (int dz = -r; dz <= r && out.size() < cap; dz++) {
                    if (dx * dx + dy * dy + dz * dz > r * r) continue;
                    cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    var id = Registries.BLOCK.getId(mc.world.getBlockState(cursor).getBlock());
                    if (targets.contains(id.toString().toLowerCase(Locale.ROOT))
                            || targets.contains(id.getPath().toLowerCase(Locale.ROOT))) {
                        out.add(ScriptVec.of(cursor.toImmutable()));
                    }
                }
            }
        }
        return out;
    }

    public String difficulty() {
        return present() ? mc().world.getDifficulty().getName() : "";
    }

    public long timeOfDay() {
        return present() ? mc().world.getTimeOfDay() % 24000L : 0L;
    }

    public String weather() {
        if (!present()) return "clear";
        if (mc().world.isThundering()) return "thunder";
        if (mc().world.isRaining()) return "rain";
        return "clear";
    }

    public int moonPhase() {
        return present() ? (int) ((mc().world.getTimeOfDay() / 24000L) % 8L) : 0;
    }
}
