package axelotol.util.autobrew;

import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.util.IMinecraft;
import axelotol.util.move.MoveUtil;
import axelotol.util.timer.StopWatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class BotMovementController implements IMinecraft {

    private static final double WAYPOINT_REACH_XZ = 0.72;
    private static final double GOAL_REACH_XZ = 0.45;
    private static final long STUCK_MS = 1100L;
    private static final double STUCK_PROGRESS = 0.55;
    private static final int SMOOTH_LOOKAHEAD = 8;
    private static final int MAX_SIDESTEPS = 2;

    public enum MoveResult {
        IDLE,
        MOVING,
        ARRIVED,
        STUCK,
        UNREACHABLE
    }

    private final List<BlockPos> path = new ArrayList<>();
    private final StopWatch stuckTimer = new StopWatch();
    private final Random random = new Random();
    private final long sessionSeed = new Random().nextLong();
    private final double sprintThreshold = 1.1 + new Random().nextDouble() * 0.7;
    private final int hopRarity = 80 + new Random().nextInt(90);

    private BlockPos destination;
    private int cursor;
    private double lastProgressDistance = Double.MAX_VALUE;
    private boolean active;
    private boolean jumpQueued;
    private boolean sneakRequested;
    private int sidestepAttempts;
    private boolean completePath;

    public boolean isActive() {
        return active;
    }

    public boolean isCompletePath() {
        return completePath;
    }

    public BlockPos getDestination() {
        return destination;
    }

    public List<BlockPos> getPath() {
        return Collections.unmodifiableList(path);
    }

    public BlockPos getCurrentWaypoint() {
        if (path.isEmpty() || cursor < 0 || cursor >= path.size()) {
            return destination;
        }
        return path.get(cursor);
    }

    public boolean isNearDestination(double radius) {
        if (mc.player == null || destination == null) {
            return false;
        }
        return horizontalDistanceTo(Vec3d.ofCenter(destination)) <= radius;
    }

    public boolean navigateTo(BlockPos target) {
        if (mc.player == null || mc.world == null || target == null) {
            return false;
        }

        destination = target;
        cursor = 0;
        lastProgressDistance = Double.MAX_VALUE;
        jumpQueued = false;
        sneakRequested = false;
        sidestepAttempts = 0;
        stuckTimer.reset();

        path.clear();
        AStarPathfinder.SearchResult result = AStarPathfinder.search(mc.player.getBlockPos(), target, 12000);
        path.addAll(smooth(result.path));
        completePath = result.complete;
        active = true;

        if (path.isEmpty()) {
            return AStarPathfinder.resolveStandPositions(target).stream()
                    .anyMatch(pos -> pos.equals(mc.player.getBlockPos()));
        }
        return true;
    }

    public boolean repath() {
        return destination != null && navigateTo(destination);
    }

    public MoveResult tick(double arrivalRadius) {
        if (!active || mc.player == null || mc.world == null || destination == null) {
            return MoveResult.IDLE;
        }

        Vec3d destinationCenter = Vec3d.ofCenter(destination);
        if (path.isEmpty() || cursor >= path.size()) {
            if (horizontalDistanceTo(destinationCenter) <= arrivalRadius) {
                halt();
                return MoveResult.ARRIVED;
            }
            return MoveResult.UNREACHABLE;
        }

        advanceCursor();
        if (cursor >= path.size()) {
            halt();
            return horizontalDistanceTo(destinationCenter) <= arrivalRadius
                    ? MoveResult.ARRIVED
                    : MoveResult.UNREACHABLE;
        }

        if (horizontalDistanceTo(destinationCenter) <= GOAL_REACH_XZ
                && Math.abs(mc.player.getY() - destination.getY()) <= 2.0) {
            halt();
            return MoveResult.ARRIVED;
        }

        BlockPos waypoint = path.get(cursor);
        if (AStarPathfinder.isBlockedByEntity(waypoint)) {
            return trySidestep(waypoint) ? MoveResult.MOVING : MoveResult.STUCK;
        }

        prepareStep(waypoint);

        if (hasStalled(waypoint)) {
            return trySidestep(waypoint) ? MoveResult.MOVING : MoveResult.STUCK;
        }

        return MoveResult.MOVING;
    }

    private boolean trySidestep(BlockPos waypoint) {
        if (mc.player == null || sidestepAttempts >= MAX_SIDESTEPS) {
            return false;
        }

        Vec3d from = mc.player.getEntityPos();
        Vec3d to = Vec3d.ofCenter(waypoint);
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4) {
            return false;
        }

        double perpX = -dz / length;
        double perpZ = dx / length;
        int floorY = MathHelper.floor(mc.player.getY());

        for (double side : new double[]{1.0, -1.0}) {
            BlockPos probe = new BlockPos(
                    MathHelper.floor(from.x + perpX * side),
                    floorY,
                    MathHelper.floor(from.z + perpZ * side));
            if (AStarPathfinder.isStandable(probe) && !AStarPathfinder.isBlockedByEntity(probe)) {
                path.add(cursor, probe);
                sidestepAttempts++;
                stuckTimer.reset();
                lastProgressDistance = Double.MAX_VALUE;
                return true;
            }
        }
        return false;
    }

    private List<BlockPos> smooth(List<BlockPos> raw) {
        if (raw.size() < 3) {
            return raw;
        }

        List<BlockPos> result = new ArrayList<>();
        int index = 0;
        while (index < raw.size() - 1) {
            int limit = Math.min(raw.size() - 1, index + SMOOTH_LOOKAHEAD);
            int furthest = index + 1;
            for (int probe = limit; probe > index + 1; probe--) {
                if (AStarPathfinder.hasStraightWalk(raw.get(index), raw.get(probe))) {
                    furthest = probe;
                    break;
                }
            }
            result.add(raw.get(furthest));
            index = furthest;
        }
        return result;
    }

    private void advanceCursor() {
        while (cursor < path.size()) {
            BlockPos waypoint = path.get(cursor);
            double distance = horizontalDistanceTo(Vec3d.ofCenter(waypoint));
            boolean verticallyAligned = Math.abs(mc.player.getY() - waypoint.getY()) < 1.2;
            if (distance <= WAYPOINT_REACH_XZ && verticallyAligned) {
                cursor++;
                sidestepAttempts = 0;
                lastProgressDistance = Double.MAX_VALUE;
                stuckTimer.reset();
            } else {
                break;
            }
        }
    }

    private void prepareStep(BlockPos waypoint) {
        Vec3d target = Vec3d.ofCenter(waypoint);
        jumpQueued = mc.player.isOnGround()
                && (waypoint.getY() > MathHelper.floor(mc.player.getY())
                || (mc.player.horizontalCollision && horizontalDistanceTo(target) > WAYPOINT_REACH_XZ));

        boolean nextIsDrop = cursor + 1 < path.size()
                && path.get(cursor + 1).getY() < waypoint.getY() - 1;
        sneakRequested = nextIsDrop && !mc.player.isOnGround();
    }

    private boolean hasStalled(BlockPos waypoint) {
        double distance = horizontalDistanceTo(Vec3d.ofCenter(waypoint));
        if (distance < lastProgressDistance - 0.05) {
            lastProgressDistance = distance;
            stuckTimer.reset();
            return false;
        }
        if (distance > lastProgressDistance + STUCK_PROGRESS) {
            lastProgressDistance = distance;
        }
        return stuckTimer.finished(STUCK_MS);
    }

    public PlayerInput applyInput(PlayerInput original) {
        if (!active || mc.player == null || path.isEmpty() || cursor >= path.size()) {
            return original;
        }

        Vec3d waypoint = waypointPoint(path.get(cursor));
        Vec3d relative = waypoint.subtract(mc.player.getEntityPos());
        double degrees = MathHelper.wrapDegrees(
                MoveUtil.getDegreesRelativeToView(relative, mc.player.getYaw()));

        boolean sprint = mc.player.isOnGround()
                && !sneakRequested
                && Math.abs(degrees) < 45.0
                && remainingDistance() > sprintThreshold;

        boolean hop = mc.player.isOnGround()
                && !sneakRequested
                && remainingDistance() > 6.0
                && random.nextInt(hopRarity) == 0;

        PlayerInput base = new PlayerInput(false, false, false, false, jumpQueued || hop, sneakRequested, sprint);
        return MoveUtil.getDirectionalInputForDegrees(base, degrees, 18.0F);
    }

    private Vec3d waypointPoint(BlockPos pos) {
        long hash = pos.asLong() * 0x9E3779B97F4A7C15L ^ sessionSeed;
        hash ^= hash >>> 29;
        double offsetX = (((hash & 0xFFFF) / 65535.0) - 0.5) * 0.44;
        double offsetZ = ((((hash >>> 16) & 0xFFFF) / 65535.0) - 0.5) * 0.44;
        return new Vec3d(pos.getX() + 0.5 + offsetX, pos.getY() + 0.02, pos.getZ() + 0.5 + offsetZ);
    }

    public void steerCamera() {
        if (!active || mc.player == null || path.isEmpty() || cursor >= path.size()) {
            return;
        }

        float target = steeringYaw();
        float current = mc.player.getYaw();
        float delta = MathHelper.wrapDegrees(target - current);
        float speed = 13.0F + Math.abs(delta) * 0.33F + random.nextFloat() * 5.5F;
        float step = MathHelper.clamp(delta, -speed, speed);

        mc.player.setYaw(current + step);
        mc.player.setPitch(MathHelper.lerp(0.25F, mc.player.getPitch(), walkPitch()));
    }

    private float walkPitch() {
        BlockPos aim = lookAhead();
        double dy = (aim.getY() + 0.9) - mc.player.getEyePos().y;
        double flat = Math.max(0.6, horizontalDistanceTo(Vec3d.ofCenter(aim)));
        return MathHelper.clamp((float) -Math.toDegrees(Math.atan2(dy, flat)), -35F, 35F);
    }

    private BlockPos lookAhead() {
        int index = Math.min(path.size() - 1, cursor + 1);
        BlockPos candidate = path.get(index);
        if (horizontalDistanceTo(Vec3d.ofCenter(candidate)) < 1.2 && index + 1 < path.size()) {
            return path.get(index + 1);
        }
        return candidate;
    }

    private double remainingDistance() {
        if (destination == null) {
            return 0.0;
        }
        return horizontalDistanceTo(Vec3d.ofCenter(destination));
    }

    public float steeringYaw() {
        if (mc.player == null || path.isEmpty() || cursor >= path.size()) {
            return mc.player != null ? mc.player.getYaw() : 0f;
        }
        Vec3d relative = waypointPoint(lookAhead()).subtract(mc.player.getEntityPos());
        return (float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(relative.z, relative.x)) - 90.0);
    }

    public void halt() {
        active = false;
        jumpQueued = false;
        sneakRequested = false;
        sidestepAttempts = 0;
        path.clear();
        cursor = 0;
        lastProgressDistance = Double.MAX_VALUE;
    }

    public void reset() {
        halt();
        destination = null;
    }

    private double horizontalDistanceTo(Vec3d target) {
        Vec3d position = mc.player.getEntityPos();
        double dx = target.x - position.x;
        double dz = target.z - position.z;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
