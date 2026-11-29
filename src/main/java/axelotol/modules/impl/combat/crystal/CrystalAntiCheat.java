package axelotol.modules.impl.combat.crystal;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class CrystalAntiCheat {
    private static final double FACE_EPS = 0.02;
    private static final Direction[] ALL_FACES = Direction.values();

    private CrystalAntiCheat() {}

    public static boolean isFaceVisibleFromEye(BlockPos pos, Direction face, Vec3d eye) {
        if (pos == null || face == null || eye == null) return false;
        return switch (face) {
            case UP -> eye.y >= pos.getY() + 1.0 + FACE_EPS;
            case DOWN -> eye.y <= pos.getY() - FACE_EPS;
            case NORTH -> eye.z <= pos.getZ() - FACE_EPS;
            case SOUTH -> eye.z >= pos.getZ() + 1.0 + FACE_EPS;
            case WEST -> eye.x <= pos.getX() - FACE_EPS;
            case EAST -> eye.x >= pos.getX() + 1.0 + FACE_EPS;
        };
    }

    public static boolean isFaceVisibleFromBothEyes(BlockPos pos, Direction face, Vec3d serverEye, Vec3d clientEye) {
        return isFaceVisibleFromEye(pos, face, serverEye) && isFaceVisibleFromEye(pos, face, clientEye);
    }

    public static Vec3d snapHitToFace(BlockPos pos, Direction face, Vec3d point) {
        double x = MathHelper.clamp(point.x, pos.getX() + 0.01, pos.getX() + 0.99);
        double y = MathHelper.clamp(point.y, pos.getY() + 0.01, pos.getY() + 0.99);
        double z = MathHelper.clamp(point.z, pos.getZ() + 0.01, pos.getZ() + 0.99);
        return switch (face) {
            case UP -> new Vec3d(x, pos.getY() + 1.0, z);
            case DOWN -> new Vec3d(x, pos.getY(), z);
            case EAST -> new Vec3d(pos.getX() + 1.0, y, z);
            case WEST -> new Vec3d(pos.getX(), y, z);
            case SOUTH -> new Vec3d(x, y, pos.getZ() + 1.0);
            case NORTH -> new Vec3d(x, y, pos.getZ());
        };
    }

    public static Direction bestVisibleFace(BlockPos pos, Vec3d eye) {
        if (pos == null || eye == null) return Direction.DOWN;
        Direction best = null;
        double bestMargin = Double.NEGATIVE_INFINITY;
        for (Direction face : ALL_FACES) {
            double margin = faceMargin(pos, face, eye);
            if (margin >= FACE_EPS && margin > bestMargin) {
                bestMargin = margin;
                best = face;
            }
        }
        return best != null ? best : Direction.DOWN;
    }

    private static double faceMargin(BlockPos pos, Direction face, Vec3d eye) {
        return switch (face) {
            case UP -> eye.y - (pos.getY() + 1.0);
            case DOWN -> pos.getY() - eye.y;
            case NORTH -> pos.getZ() - eye.z;
            case SOUTH -> eye.z - (pos.getZ() + 1.0);
            case WEST -> pos.getX() - eye.x;
            case EAST -> eye.x - (pos.getX() + 1.0);
        };
    }

    public static boolean isDuplicatePlaceYaw(float targetYaw, float serverYaw, float lastPlaceYaw,
                                              int ticksSinceLastPlace, float gcd) {
        float threshold = Math.max(0.05f, gcd * 0.65f);
        float fromServer = Math.abs(MathHelper.wrapDegrees(targetYaw - serverYaw));
        if (fromServer < threshold) return true;
        if (!Float.isNaN(lastPlaceYaw) && ticksSinceLastPlace >= 0 && ticksSinceLastPlace <= 24) {
            float fromLastPlace = Math.abs(MathHelper.wrapDegrees(targetYaw - lastPlaceYaw));
            if (fromLastPlace < threshold) return true;
        }
        return false;
    }

    public static boolean isZeroYawPitchChange(float deltaYaw, float deltaPitch, float gcd) {
        if (Float.isNaN(deltaYaw) || Float.isNaN(deltaPitch)) return false;
        float yawEps = Math.max(0.05f, gcd * 0.55f);
        float pitchEps = Math.max(0.08f, gcd * 0.5f);
        return Math.abs(deltaYaw) < yawEps && Math.abs(deltaPitch) >= pitchEps;
    }

    public static boolean needsYawBreak(float targetYaw, float targetPitch, float serverYaw, float serverPitch,
                                        float lastPlaceYaw, int ticksSinceLastPlace, float gcd, boolean blockPlace) {
        if (blockPlace && isDuplicatePlaceYaw(targetYaw, serverYaw, lastPlaceYaw, ticksSinceLastPlace, gcd)) {
            return true;
        }
        float dYaw = MathHelper.wrapDegrees(targetYaw - serverYaw);
        float dPitch = targetPitch - serverPitch;
        return isZeroYawPitchChange(dYaw, dPitch, gcd);
    }

    public static float[] yawNudgeCandidates(float baseYaw, float gcd, int flip) {
        float step = Math.max(0.28f, gcd * 2.2f);
        float sign = (flip & 1) == 0 ? 1.0f : -1.0f;
        return new float[] {
                MathHelper.wrapDegrees(baseYaw + sign * step),
                MathHelper.wrapDegrees(baseYaw - sign * step),
                MathHelper.wrapDegrees(baseYaw + sign * step * 2.0f),
                MathHelper.wrapDegrees(baseYaw - sign * step * 2.0f),
                MathHelper.wrapDegrees(baseYaw + sign * step * 3.0f),
                MathHelper.wrapDegrees(baseYaw - sign * step * 3.0f)
        };
    }

    public static boolean canInventoryClickSafely(boolean sprinting, boolean usingItem, boolean hardAc) {
        return canInventoryClickSafely(sprinting, false, false, usingItem, hardAc);
    }

    public static boolean canInventoryClickSafely(boolean sprinting, boolean sneaking, boolean movingInput,
                                                  boolean usingItem, boolean hardAc) {
        if (hardAc) return false;
        return !sprinting && !sneaking && !movingInput && !usingItem;
    }

    public static boolean canSendDigPacket(int currentTick, int lastDigTick) {
        return currentTick != lastDigTick;
    }

    public static boolean canFinishDigPacket(int currentTick, int startTick, int miningTicks, float delta) {
        if (currentTick == startTick) return false;
        return miningTicks > 1 || delta < 1.0f;
    }

    public static boolean canInstantSpawnBreak(boolean hardAc, boolean postMoveWindow,
                                               int currentTick, int nextBreakTick, int lastSpawnBreakTick) {
        if (hardAc || postMoveWindow) return false;
        if (currentTick < nextBreakTick) return false;
        return currentTick != lastSpawnBreakTick;
    }

    public static boolean canChainBreakIntoPlace(boolean hardAc, int currentTick, int nextPlaceTick,
                                                 boolean legitSwap, boolean breakUsedMainhandSwap,
                                                 boolean placeNeedsMainhandSwap) {
        if (hardAc || currentTick < nextPlaceTick) return false;
        return !(legitSwap && breakUsedMainhandSwap && placeNeedsMainhandSwap);
    }

    public static boolean isStrictMultiActionBlocked(boolean strictGrim, boolean pauseEating,
                                                     boolean usingItem, boolean eating) {
        if (strictGrim && usingItem) return true;
        return pauseEating && (usingItem || eating);
    }

    public static int hardAcDelayTicks(int configuredDelay, long seed) {
        int base = Math.max(2, configuredDelay);
        long mixed = mix(seed);
        int bucket = (int) (Math.abs(mixed) % 10);
        int jitter = bucket < 5 ? 0 : (bucket < 8 ? 1 : 2);
        return base + jitter;
    }

    public static double hardAcFaceOffset(long seed) {
        long mixed = mix(seed);
        double unit = ((mixed & 0xFFFFL) / 65535.0) * 2.0 - 1.0;
        return unit * 0.14;
    }

    public static float[] computeHardAcStep(float yawDelta, float pitchDelta, long seed) {
        float dist = (float) Math.hypot(yawDelta, pitchDelta);
        if (dist < 1e-3f) return new float[] {0f, 0f};
        long mixed = mix(seed);
        float variance = 0.88f + ((mixed & 0xFFL) / 255.0f) * 0.24f;
        float maxYaw = 34.0f * variance;
        float maxPitch = 25.0f * variance;
        float speed;
        if (dist > 45.0f) {
            speed = 0.62f * variance;
        } else if (dist > 15.0f) {
            speed = 0.72f * variance;
        } else if (dist > 4.0f) {
            speed = 0.78f * variance;
        } else {
            speed = 0.86f;
        }
        speed = MathHelper.clamp(speed, 0.45f, 0.90f);
        float stepYaw = MathHelper.clamp(yawDelta, -maxYaw, maxYaw) * speed;
        float stepPitch = MathHelper.clamp(pitchDelta, -maxPitch, maxPitch) * speed;
        if (Math.abs(stepYaw) > Math.abs(yawDelta)) stepYaw = yawDelta;
        if (Math.abs(stepPitch) > Math.abs(pitchDelta)) stepPitch = pitchDelta;
        return new float[] {stepYaw, stepPitch};
    }

    private static long mix(long x) {
        long z = x + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
