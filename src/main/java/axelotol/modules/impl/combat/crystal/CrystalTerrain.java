package axelotol.modules.impl.combat.crystal;

import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;
import axelotol.util.IMinecraft;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CrystalTerrain implements IMinecraft {
    public enum Mode { UNKNOWN, BREAKS, INTACT }
    private final Map<Long, Rule[]> rules = new LinkedHashMap<>();
    private final List<Blast> pending = new ArrayList<>();
    private ClientWorld world;

    public void watch(Vec3d source, boolean anchor, int ping, long now) {
        update(now);
        BlockPos center = BlockPos.ofFloored(source);
        for (BlockPos pos : BlockPos.iterate(center.add(-1, -1, -1), center.add(1, 1, 1))) {
            if (!world.getFluidState(pos).isEmpty()) return;
        }
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        for (BlockPos pos : BlockPos.iterate(center.add(-2, -2, -2), center.add(2, 2, 2))) {
            if (anchor && pos.equals(center) || pos.toCenterPos().squaredDistanceTo(source) > 6.25) continue;
            BlockState state = world.getBlockState(pos);
            if (!state.isFullCube(world, pos) || state.getHardness(world, pos) < 0
                    || state.getBlock().getBlastResistance() > 6 || !state.getFluidState().isEmpty()) continue;
            Vec3d end = pos.toCenterPos();
            RaycastContext context = new RaycastContext(source, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player);
            BlockPos hit = BlockView.raycast(source, end, context, (ctx, cursor) -> {
                if (anchor && cursor.equals(center)) return null;
                var block = world.getBlockState(cursor);
                var result = world.raycastBlock(source, end, cursor, ctx.getBlockShape(block, world, cursor), block);
                return result == null || result.getType() != HitResult.Type.BLOCK ? null : cursor.toImmutable();
            }, ctx -> null);
            if (pos.equals(hit)) blocks.put(pos.toImmutable(), state);
        }
        if (blocks.isEmpty()) return;
        if (pending.size() >= 24) pending.removeFirst();
        pending.add(new Blast(source, anchor, blocks, now + Math.clamp(ping * 3L + 800, 800, 4000), Math.clamp(ping * 2L + 250, 300, 2000)));
    }

    public void exploded(Vec3d source, float power, long now) {
        Blast matched = null;
        for (Blast blast : pending) {
            if (blast.seen != 0 || now > blast.until || blast.source.squaredDistanceTo(source) > 0.09) continue;
            blast.seen = now;
            matched = blast;
            break;
        }
        double radius = Math.max(6, power * 2) + 3;
        for (Blast blast : pending) if (blast != matched && (matched == null || blast.anchor != matched.anchor)
                && blast.source.squaredDistanceTo(source) < radius * radius) blast.mixed = true;
    }

    public void edited(BlockPos pos) {
        for (Blast blast : pending) blast.blocks.remove(pos);
    }

    public void update(long now) {
        if (world != mc.world) {
            clear();
            world = mc.world;
        }
        if (world == null) return;
        var iterator = pending.iterator();
        while (iterator.hasNext()) {
            Blast blast = iterator.next();
            if (blast.seen == 0) {
                if (now > blast.until) iterator.remove();
                continue;
            }
            int broken = 0, intact = 0;
            for (var entry : blast.blocks.entrySet()) {
                if (!world.isChunkLoaded(entry.getKey())) continue;
                BlockState state = world.getBlockState(entry.getKey());
                if (state.isAir()) broken++;
                else if (state == entry.getValue()) intact++;
            }
            if (broken == 0 && now - blast.seen < blast.wait) continue;
            record(BlockPos.ofFloored(blast.source), blast.anchor, broken, intact, now, blast.mixed);
            iterator.remove();
        }
        rules.entrySet().removeIf(entry -> now - Math.max(entry.getValue()[0].seen, entry.getValue()[1].seen) > 60_000);
    }

    public Mode mode(BlockPos pos, boolean anchor, long now) {
        Rule[] pair = rules.get(key(pos));
        if (pair == null) return Mode.UNKNOWN;
        Rule rule = pair[anchor ? 1 : 0];
        return now - rule.seen > 60_000 ? Mode.UNKNOWN : rule.intact >= 2 ? Mode.INTACT : rule.broken ? Mode.BREAKS : Mode.UNKNOWN;
    }

    void record(BlockPos pos, boolean anchor, int broken, int intact, long now) {
        record(pos, anchor, broken, intact, now, false);
    }

    void record(BlockPos pos, boolean anchor, int broken, int intact, long now, boolean mixed) {
        if (mixed && broken > 0) return;
        if (broken == 0 && intact < 3) return;
        long key = key(pos);
        if (!rules.containsKey(key) && rules.size() >= 64) rules.remove(rules.keySet().iterator().next());
        Rule rule = rules.computeIfAbsent(key, ignored -> new Rule[]{new Rule(), new Rule()})[anchor ? 1 : 0];
        if (now - rule.seen > 60_000) { rule.broken = false; rule.intact = 0; }
        rule.seen = now;
        if (broken > 0) { rule.broken = true; rule.intact = 0; }
        else rule.intact = Math.min(2, rule.intact + 1);
    }

    public void clear() {
        pending.clear();
        rules.clear();
        world = null;
    }

    public void pause() { pending.clear(); }

    private long key(BlockPos pos) { return BlockPos.asLong(pos.getX() >> 5, pos.getY() >> 5, pos.getZ() >> 5); }

    private static final class Rule {
        long seen;
        int intact;
        boolean broken;
    }

    private static final class Blast {
        final Vec3d source;
        final boolean anchor;
        final Map<BlockPos, BlockState> blocks;
        final long until, wait;
        long seen;
        boolean mixed;

        Blast(Vec3d source, boolean anchor, Map<BlockPos, BlockState> blocks, long until, long wait) {
            this.source = source;
            this.anchor = anchor;
            this.blocks = blocks;
            this.until = until;
            this.wait = wait;
        }
    }
}
