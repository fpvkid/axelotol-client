package axelotol.util.autobrew;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import axelotol.util.IMinecraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;

public final class AStarPathfinder implements IMinecraft {

    public static final int DEFAULT_MAX_NODES = 12000;
    private static final int COST_MAX_NODES = 4200;
    private static final long COST_CACHE_TTL_MS = 1400L;
    private static final int COST_CACHE_SIZE = 256;
    private static final double COST_STRAIGHT = 1.0;
    private static final double COST_DIAGONAL = 1.4142;
    private static final double COST_JUMP = 1.6;
    private static final double COST_FALL = 0.4;
    private static final int MAX_FALL = 3;

    private static final Map<String, CachedCost> COST_CACHE = new LinkedHashMap<>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, CachedCost> eldest) {
            return size() > COST_CACHE_SIZE;
        }
    };

    private AStarPathfinder() {
    }

    private record CachedCost(double cost, long time) {
    }

    public static final class SearchResult {
        public final List<BlockPos> path;
        public final double cost;
        public final boolean complete;

        private SearchResult(List<BlockPos> path, double cost, boolean complete) {
            this.path = path;
            this.cost = cost;
            this.complete = complete;
        }
    }

    private static final class Node implements Comparable<Node> {
        final BlockPos pos;
        final Node parent;
        final double gScore;
        final double fScore;

        Node(BlockPos pos, Node parent, double gScore, double hScore) {
            this.pos = pos;
            this.parent = parent;
            this.gScore = gScore;
            this.fScore = gScore + hScore;
        }

        @Override
        public int compareTo(Node other) {
            return Double.compare(this.fScore, other.fScore);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Node node && Objects.equals(pos, node.pos);
        }

        @Override
        public int hashCode() {
            return pos.hashCode();
        }
    }

    public static List<BlockPos> findPath(BlockPos start, BlockPos goalBlock) {
        return findPath(start, goalBlock, DEFAULT_MAX_NODES);
    }

    public static List<BlockPos> findPath(BlockPos start, BlockPos goalBlock, int maxNodes) {
        return search(start, goalBlock, maxNodes).path;
    }

    public static double pathCost(BlockPos start, BlockPos target) {
        if (mc.world == null || start == null || target == null) {
            return Double.MAX_VALUE;
        }
        if (start.equals(target)) {
            return 0.0;
        }
        String key = start.toShortString() + ">" + target.toShortString();
        long now = System.currentTimeMillis();
        CachedCost cached = COST_CACHE.get(key);
        if (cached != null && now - cached.time() <= COST_CACHE_TTL_MS) {
            return cached.cost();
        }
        double cost = search(start, target, COST_MAX_NODES).cost;
        COST_CACHE.put(key, new CachedCost(cost, now));
        return cost;
    }

    public static SearchResult search(BlockPos start, BlockPos goalBlock, int maxNodes) {
        if (mc.world == null || start == null || goalBlock == null) {
            return new SearchResult(Collections.emptyList(), Double.MAX_VALUE, false);
        }

        List<BlockPos> goals = resolveStandPositions(goalBlock);
        if (goals.isEmpty()) {
            return new SearchResult(Collections.emptyList(), Double.MAX_VALUE, false);
        }
        if (goals.contains(start)) {
            return new SearchResult(Collections.emptyList(), 0.0, true);
        }

        PriorityQueue<Node> openSet = new PriorityQueue<>();
        Map<BlockPos, Double> bestG = new HashMap<>();

        Node startNode = new Node(start, null, 0.0, heuristic(start, goals));
        openSet.add(startNode);
        bestG.put(start, 0.0);

        Node closest = startNode;
        double closestH = heuristic(start, goals);
        int expanded = 0;

        while (!openSet.isEmpty() && expanded < maxNodes) {
            Node current = openSet.poll();

            Double recordedG = bestG.get(current.pos);
            if (recordedG != null && current.gScore > recordedG + 1.0E-6) {
                continue;
            }
            expanded++;

            if (goals.contains(current.pos)) {
                return new SearchResult(reconstruct(current), current.gScore, true);
            }

            double h = heuristic(current.pos, goals);
            if (h < closestH) {
                closestH = h;
                closest = current;
            }

            for (Step step : expand(current.pos)) {
                double tentativeG = current.gScore + step.cost;
                Double known = bestG.get(step.pos);
                if (known != null && tentativeG >= known - 1.0E-6) {
                    continue;
                }
                bestG.put(step.pos, tentativeG);
                openSet.add(new Node(step.pos, current, tentativeG, heuristic(step.pos, goals)));
            }
        }

        return new SearchResult(reconstruct(closest), closest.gScore + closestH * 1.6, false);
    }

    public static List<BlockPos> resolveStandPositions(BlockPos target) {
        List<BlockPos> result = new ArrayList<>();
        if (mc.world == null) {
            return result;
        }

        int[][] ring = {
                {1, 0}, {-1, 0}, {0, 1}, {0, -1},
                {1, 1}, {1, -1}, {-1, 1}, {-1, -1},
                {2, 0}, {-2, 0}, {0, 2}, {0, -2},
                {2, 1}, {2, -1}, {-2, 1}, {-2, -1},
                {1, 2}, {-1, 2}, {1, -2}, {-1, -2}
        };

        Vec3d center = Vec3d.ofCenter(target);
        if (isStandable(target)) {
            result.add(target);
        }
        for (int dy = 1; dy >= -1; dy--) {
            for (int[] offset : ring) {
                BlockPos candidate = target.add(offset[0], dy, offset[1]);
                if (isStandable(candidate) && !result.contains(candidate)
                        && eyeAt(candidate).squaredDistanceTo(center) <= 25.0) {
                    result.add(candidate);
                }
            }
        }

        if (isStandable(target.up()) && !result.contains(target.up())) {
            result.add(target.up());
        }

        result.sort((a, b) -> {
            boolean seeA = canSee(a, target);
            boolean seeB = canSee(b, target);
            if (seeA != seeB) {
                return seeA ? -1 : 1;
            }
            return Double.compare(a.getSquaredDistance(target), b.getSquaredDistance(target));
        });
        return result;
    }

    private static Vec3d eyeAt(BlockPos pos) {
        return new Vec3d(pos.getX() + 0.5, pos.getY() + 1.62, pos.getZ() + 0.5);
    }

    public static boolean canSee(BlockPos from, BlockPos target) {
        if (mc.world == null || mc.player == null) {
            return false;
        }
        Vec3d eye = eyeAt(from);
        Vec3d center = Vec3d.ofCenter(target);
        if (eye.squaredDistanceTo(center) > 20.25) {
            return false;
        }
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                eye, center,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                mc.player));
        return hit == null
                || hit.getType() != HitResult.Type.BLOCK
                || hit.getBlockPos().equals(target);
    }

    private record Step(BlockPos pos, double cost) {
    }

    private static List<Step> expand(BlockPos from) {
        List<Step> steps = new ArrayList<>(16);

        int[][] straight = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] dir : straight) {
            addHorizontal(steps, from, dir[0], dir[1], COST_STRAIGHT);
        }

        int[][] diagonal = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int[] dir : diagonal) {
            if (isClearColumn(from.add(dir[0], 0, 0)) && isClearColumn(from.add(0, 0, dir[1]))) {
                addHorizontal(steps, from, dir[0], dir[1], COST_DIAGONAL);
            }
        }

        return steps;
    }

    private static void addHorizontal(List<Step> steps, BlockPos from, int dx, int dz, double baseCost) {
        BlockPos level = from.add(dx, 0, dz);

        if (isStandable(level)) {
            steps.add(new Step(level, baseCost));
            return;
        }

        BlockPos up = level.up();
        if (isStandable(up) && isClearColumn(from.up()) && canJumpGap(from, up)) {
            steps.add(new Step(up, baseCost + COST_JUMP));
            return;
        }

        if (isClearColumn(level)) {
            for (int drop = 1; drop <= MAX_FALL; drop++) {
                BlockPos below = level.down(drop);
                if (isStandable(below)) {
                    steps.add(new Step(below, baseCost + COST_FALL * drop));
                    return;
                }
                if (!isClearColumn(below)) {
                    return;
                }
            }
        }
    }

    private static boolean canJumpGap(BlockPos from, BlockPos to) {
        return isClearColumn(new BlockPos(to.getX(), from.getY() + 1, to.getZ()));
    }

    private static double heuristic(BlockPos a, List<BlockPos> goals) {
        double best = Double.MAX_VALUE;
        for (BlockPos goal : goals) {
            double dx = a.getX() - goal.getX();
            double dy = a.getY() - goal.getY();
            double dz = a.getZ() - goal.getZ();
            double h = Math.sqrt(dx * dx + dz * dz) + Math.abs(dy) * 1.2;
            if (h < best) {
                best = h;
            }
        }
        return best == Double.MAX_VALUE ? 0.0 : best;
    }

    private static List<BlockPos> reconstruct(Node node) {
        List<BlockPos> path = new ArrayList<>();
        for (Node cursor = node; cursor != null; cursor = cursor.parent) {
            path.add(cursor.pos);
        }
        Collections.reverse(path);
        if (!path.isEmpty()) {
            path.remove(0);
        }
        return path;
    }

    public static boolean isStandable(BlockPos pos) {
        return hasSupport(pos.down()) && isClearColumn(pos);
    }

    public static boolean hasStraightWalk(BlockPos from, BlockPos to) {
        if (mc.world == null) {
            return false;
        }
        if (Math.abs(from.getY() - to.getY()) > 1) {
            return false;
        }

        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4) {
            return true;
        }

        int steps = (int) Math.ceil(length / 0.4);
        for (int i = 1; i <= steps; i++) {
            double ratio = (double) i / steps;
            int x = MathHelper.floor(from.getX() + 0.5 + dx * ratio);
            int z = MathHelper.floor(from.getZ() + 0.5 + dz * ratio);

            BlockPos level = new BlockPos(x, to.getY(), z);
            if (isStandable(level)) {
                continue;
            }
            BlockPos lower = new BlockPos(x, to.getY() - 1, z);
            if (isStandable(lower)) {
                continue;
            }
            return false;
        }
        return true;
    }

    public static boolean isClearColumn(BlockPos pos) {
        return isPassable(pos) && isPassable(pos.up());
    }

    private static boolean isPassable(BlockPos pos) {
        if (mc.world == null) {
            return false;
        }
        BlockState state = mc.world.getBlockState(pos);
        if (isHazard(state)) {
            return false;
        }
        VoxelShape shape = state.getCollisionShape(mc.world, pos);
        if (shape.isEmpty()) {
            return true;
        }
        Box box = new Box(pos).contract(0.18, 0.0, 0.18);
        return !shape.offset(pos.getX(), pos.getY(), pos.getZ())
                .getBoundingBox()
                .intersects(box);
    }

    private static boolean hasSupport(BlockPos pos) {
        if (mc.world == null) {
            return false;
        }
        BlockState state = mc.world.getBlockState(pos);
        if (isHazard(state)) {
            return false;
        }
        return !state.getCollisionShape(mc.world, pos).isEmpty();
    }

    private static boolean isHazard(BlockState state) {
        if (state.isIn(BlockTags.FIRE) || state.isOf(Blocks.LAVA) || state.isOf(Blocks.MAGMA_BLOCK)) {
            return true;
        }
        return state.isOf(Blocks.CACTUS)
                || state.isOf(Blocks.SWEET_BERRY_BUSH)
                || state.isOf(Blocks.POWDER_SNOW)
                || state.isIn(BlockTags.CAMPFIRES);
    }

    public static boolean isBlockedByEntity(BlockPos pos) {
        if (mc.world == null || mc.player == null) {
            return false;
        }
        Box box = new Box(pos).contract(0.15, 0.0, 0.15);
        return !mc.world.getOtherEntities(mc.player, box,
                        entity -> entity.isAlive()
                                && entity.getType() != EntityType.ITEM
                                && entity.getType() != EntityType.EXPERIENCE_ORB
                                && entity.getType() != EntityType.ARROW)
                .isEmpty();
    }
}
