package axelotol.modules.impl.combat.kkkshkea.target;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Pair;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.MathAngle;
import axelotol.modules.impl.combat.kkkshkea.attack.AttackRandomization;
import axelotol.util.IMinecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class MultiPoint implements IMinecraft {
    private static final double INSET = 0.06D;
    Vec3d offset = Vec3d.ZERO;
    int lastIndex = -1;
    LivingEntity lastEntity;
    final List<Vec3d> reusablePoints = new ArrayList<>(24);
    double[] reusableScores = new double[32];
    boolean[] reusableRejected = new boolean[32];

    public Pair<Vec3d, Box> computeVector(LivingEntity entity, float maxDistance, Angle initialAngle, Vec3d velocity, boolean ignoreWalls) {
        if (entity == null || mc.player == null) {
            return new Pair<>(Vec3d.ZERO, Box.from(Vec3d.ZERO));
        }
        if (entity != lastEntity) {
            lastEntity = entity;
            lastIndex = -1;
        }
        updateOffset(velocity);
        Box box = entity.getBoundingBox();
        Vec3d eye = mc.player.getEyePos();
        collectCandidatePoints(box, eye, maxDistance, reusablePoints);
        Vec3d bestVector = pickBestVisibleVector(reusablePoints, eye, initialAngle, box, maxDistance, ignoreWalls);
        if (bestVector == null) {
            float fallbackRange = Math.max(maxDistance, (float) eye.distanceTo(box.getCenter()) + 0.9f);
            collectCandidatePoints(box, eye, fallbackRange, reusablePoints);
            bestVector = pickBestVisibleVector(reusablePoints, eye, initialAngle, box, maxDistance, ignoreWalls);
        }
        if (bestVector == null) {
            bestVector = getNearestReachablePoint(entity, Math.max(maxDistance, 6.0f), true);
        }
        if (bestVector == null) {
            bestVector = box.getCenter();
        }
        double boxDist = boxDistance(eye, box);
        double jitterScale = Math.min(1.0D, Math.max(0.22D, boxDist / 2.2D));
        Vec3d jitter = offset.add(AttackRandomization.aimJitter()).multiply(jitterScale);
        Box clampBox = boxDist < maxDistance - 0.28D ? box.contract(0.05D, 0.0D, 0.05D) : box;
        return new Pair<>(clampInside(bestVector.add(jitter), clampBox), box);
    }

    private void collectCandidatePoints(Box box, Vec3d eye, float maxDistance, List<Vec3d> out) {
        out.clear();
        Vec3d center = box.getCenter();
        double maxDistSq = (double) maxDistance * (double) maxDistance;
        double boxDist = boxDistance(eye, box);
        boolean edgeReach = boxDist >= maxDistance - 0.24D;
        double maxInset = Math.min(0.16D, Math.min(box.getLengthX(), box.getLengthZ()) * 0.35D);
        double ratio = 1.0D - Math.min(1.0D, boxDist / Math.max(1.0D, maxDistance - 0.24D));
        double hInset = edgeReach ? INSET : Math.max(0.11D, Math.min(maxInset, 0.11D + ratio * 0.08D));
        double minX = Math.min(box.minX + hInset, center.x);
        double maxX = Math.max(box.maxX - hInset, center.x);
        double minZ = Math.min(box.minZ + hInset, center.z);
        double maxZ = Math.max(box.maxZ - hInset, center.z);
        double nearX = clamp(eye.x, minX, maxX);
        double nearZ = clamp(eye.z, minZ, maxZ);
        double midX = (center.x + nearX) * 0.5D;
        double midZ = (center.z + nearZ) * 0.5D;

        double minY = Math.min(box.minY + INSET, center.y);
        double maxY = Math.max(box.maxY - INSET, center.y);
        double spanY = Math.max(maxY - minY, 0.08D);
        double stepY = Math.max(spanY / 6.0D, 0.08D);

        for (double y = minY; y <= maxY + 1.0E-4D; y += stepY) {
            double py = Math.min(y, maxY);
            Vec3d n = new Vec3d(nearX, py, nearZ);
            if (eye.squaredDistanceTo(n) <= maxDistSq) out.add(n);
            Vec3d m = new Vec3d(midX, py, midZ);
            if (m.squaredDistanceTo(n) > 9.0E-4D && eye.squaredDistanceTo(m) <= maxDistSq) out.add(m);
            Vec3d c = new Vec3d(center.x, py, center.z);
            if (c.squaredDistanceTo(m) > 9.0E-4D && eye.squaredDistanceTo(c) <= maxDistSq) out.add(c);
        }
    }

    private Vec3d pickBestVisibleVector(List<Vec3d> candidatePoints, Vec3d eye, Angle initialAngle, Box box, float maxDistance, boolean ignoreWalls) {
        int count = candidatePoints.size();
        if (count == 0) return null;
        if (reusableScores.length < count) {
            reusableScores = new double[count];
            reusableRejected = new boolean[count];
        }
        double boxDist = boxDistance(eye, box);
        boolean edgeReach = boxDist >= maxDistance - 0.24D;
        double idealY = clamp(eye.y - 0.12, box.minY + box.getLengthY() * 0.35, box.minY + box.getLengthY() * 0.78);
        double centerX = (box.minX + box.maxX) * 0.5D;
        double centerZ = (box.minZ + box.maxZ) * 0.5D;
        double centerWeight = boxDist < 1.6D ? 8.5D : 3.8D;
        for (int i = 0; i < count; i++) {
            Vec3d pt = candidatePoints.get(i);
            double angDiff = calculateRotationDifference(eye, pt, initialAngle);
            double dist = eye.distanceTo(pt);
            double yBias = Math.abs(pt.y - idealY) * 2.4;
            double hBias = edgeReach ? (dist - boxDist) * 16.0 : Math.hypot(pt.x - centerX, pt.z - centerZ) * centerWeight;
            double score = angDiff + yBias + hBias;
            if (i == lastIndex) score *= 0.78;
            reusableScores[i] = score;
            reusableRejected[i] = false;
        }

        for (int attempt = 0; attempt < count; attempt++) {
            int best = -1;
            double bestScore = Double.MAX_VALUE;
            for (int i = 0; i < count; i++) {
                if (!reusableRejected[i] && reusableScores[i] < bestScore) {
                    bestScore = reusableScores[i];
                    best = i;
                }
            }
            if (best < 0) return null;
            Vec3d chosen = candidatePoints.get(best);
            if (ignoreWalls || hasClearLineOfSight(eye, chosen)) {
                lastIndex = best;
                return chosen;
            }
            reusableRejected[best] = true;
        }
        return null;
    }

    private boolean hasClearLineOfSight(Vec3d startPoint, Vec3d endPoint) {
        HitResult hitResult = RaycastAngle.raycastBlocking(startPoint, endPoint, mc.player);
        return hitResult != null && !hitResult.getType().equals(HitResult.Type.BLOCK);
    }

    private Vec3d clampInside(Vec3d point, Box box) {
        double minX = box.minX + INSET;
        double maxX = box.maxX - INSET;
        double minY = box.minY + INSET;
        double maxY = box.maxY - INSET;
        double minZ = box.minZ + INSET;
        double maxZ = box.maxZ - INSET;
        return new Vec3d(
                clamp(point.x, Math.min(minX, maxX), Math.max(minX, maxX)),
                clamp(point.y, Math.min(minY, maxY), Math.max(minY, maxY)),
                clamp(point.z, Math.min(minZ, maxZ), Math.max(minZ, maxZ)));
    }

    public Pair<List<Vec3d>, Box> generateCandidatePoints(LivingEntity entity, float maxDistance, boolean ignoreWalls) {
        Box box = entity.getBoundingBox();
        Vec3d eye = mc.player.getEyePos();
        Vec3d center = box.getCenter();
        double boxDist = boxDistance(eye, box);
        boolean edgeReach = boxDist >= maxDistance - 0.24D;
        double maxInset = Math.min(0.16D, Math.min(box.getLengthX(), box.getLengthZ()) * 0.35D);
        double ratio = 1.0D - Math.min(1.0D, boxDist / Math.max(1.0D, maxDistance - 0.24D));
        double hInset = edgeReach ? INSET : Math.max(0.11D, Math.min(maxInset, 0.11D + ratio * 0.08D));
        double minX = Math.min(box.minX + hInset, center.x);
        double maxX = Math.max(box.maxX - hInset, center.x);
        double minZ = Math.min(box.minZ + hInset, center.z);
        double maxZ = Math.max(box.maxZ - hInset, center.z);
        double nearX = clamp(eye.x, minX, maxX);
        double nearZ = clamp(eye.z, minZ, maxZ);
        double midX = (center.x + nearX) * 0.5D;
        double midZ = (center.z + nearZ) * 0.5D;

        double minY = Math.min(box.minY + INSET, center.y);
        double maxY = Math.max(box.maxY - INSET, center.y);
        double spanY = Math.max(maxY - minY, 0.08D);
        double stepY = Math.max(spanY / 6.0D, 0.08D);

        List<Vec3d> list = new ArrayList<>(24);
        for (double y = minY; y <= maxY + 1.0E-4D; y += stepY) {
            double py = Math.min(y, maxY);
            Vec3d n = new Vec3d(nearX, py, nearZ);
            if (isValidPoint(eye, n, maxDistance, ignoreWalls)) list.add(n);
            Vec3d m = new Vec3d(midX, py, midZ);
            if (m.squaredDistanceTo(n) > 9.0E-4D && isValidPoint(eye, m, maxDistance, ignoreWalls)) list.add(m);
            Vec3d c = new Vec3d(center.x, py, center.z);
            if (c.squaredDistanceTo(m) > 9.0E-4D && isValidPoint(eye, c, maxDistance, ignoreWalls)) list.add(c);
        }
        if (list.isEmpty()) {
            Vec3d fallback = getNearestReachablePoint(entity, maxDistance, ignoreWalls);
            if (fallback != null) list = List.of(fallback);
        }
        return new Pair<>(list, box);
    }

    public boolean hasValidPoint(LivingEntity entity, float maxDistance, boolean ignoreWalls) {
        if (entity == null || mc.player == null) return false;
        return getNearestReachablePoint(entity, maxDistance, ignoreWalls) != null;
    }

    public Vec3d getNearestReachablePoint(LivingEntity entity, float maxDistance, boolean ignoreWalls) {
        if (entity == null || mc.player == null) return null;
        Vec3d eye = mc.player.getEyePos();
        Box box = entity.getBoundingBox();
        Vec3d clamped = clampInside(eye, box);
        if (isValidPoint(eye, clamped, maxDistance, ignoreWalls)) return clamped;

        Vec3d surface = new Vec3d(
                clamp(eye.x, box.minX, box.maxX),
                clamp(eye.y, box.minY, box.maxY),
                clamp(eye.z, box.minZ, box.maxZ));
        if (isValidPoint(eye, surface, maxDistance, ignoreWalls)) return clampInside(surface, box);

        Vec3d center = box.getCenter();
        double minY = Math.min(box.minY + INSET, center.y);
        double maxY = Math.max(box.maxY - INSET, center.y);
        double stepY = Math.max((maxY - minY) / 6.0D, 0.08D);
        Vec3d best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (double y = minY; y <= maxY + 1.0E-4D; y += stepY) {
            Vec3d p = new Vec3d(center.x, Math.min(y, maxY), center.z);
            double dSq = eye.squaredDistanceTo(p);
            if (dSq < bestDistSq && isValidPoint(eye, p, maxDistance, ignoreWalls)) {
                bestDistSq = dSq;
                best = p;
            }
        }
        return best;
    }

    private boolean isValidPoint(Vec3d startPoint, Vec3d endPoint, float maxDistance, boolean ignoreWalls) {
        if (startPoint == null || endPoint == null) return false;
        if (startPoint.squaredDistanceTo(endPoint) > maxDistance * maxDistance) return false;
        if (ignoreWalls) return true;
        HitResult hitResult = RaycastAngle.raycastBlocking(startPoint, endPoint, mc.player);
        return hitResult != null && !hitResult.getType().equals(HitResult.Type.BLOCK);
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private Vec3d findBestVector(List<Vec3d> candidatePoints, Angle initialAngle, Box box, float maxDistance) {
        if (candidatePoints.isEmpty()) return null;
        Vec3d eye = mc.player.getEyePos();
        double boxDist = boxDistance(eye, box);
        boolean edgeReach = boxDist >= maxDistance - 0.24D;
        double idealY = clamp(eye.y - 0.12, box.minY + box.getLengthY() * 0.35, box.minY + box.getLengthY() * 0.78);
        double centerX = (box.minX + box.maxX) * 0.5D;
        double centerZ = (box.minZ + box.maxZ) * 0.5D;
        double centerWeight = boxDist < 1.6D ? 8.5D : 3.8D;

        int best = -1;
        double bestScore = Double.MAX_VALUE;
        for (int i = 0; i < candidatePoints.size(); i++) {
            Vec3d pt = candidatePoints.get(i);
            double angDiff = calculateRotationDifference(eye, pt, initialAngle);
            double dist = eye.distanceTo(pt);
            double yBias = Math.abs(pt.y - idealY) * 2.4;
            double hBias = edgeReach ? (dist - boxDist) * 16.0 : Math.hypot(pt.x - centerX, pt.z - centerZ) * centerWeight;
            double score = angDiff + yBias + hBias;
            if (i == lastIndex) score *= 0.78;
            if (score < bestScore) {
                bestScore = score;
                best = i;
            }
        }
        lastIndex = best;
        return best >= 0 ? candidatePoints.get(best) : null;
    }

    private double boxDistance(Vec3d eye, Box box) {
        double dx = Math.max(0.0, Math.max(box.minX - eye.x, eye.x - box.maxX));
        double dy = Math.max(0.0, Math.max(box.minY - eye.y, eye.y - box.maxY));
        double dz = Math.max(0.0, Math.max(box.minZ - eye.z, eye.z - box.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private double calculateRotationDifference(Vec3d startPoint, Vec3d endPoint, Angle initialAngle) {
        Angle targetAngle = MathAngle.fromVec3d(endPoint.subtract(startPoint));
        Angle delta = MathAngle.calculateDelta(initialAngle, targetAngle);
        return Math.hypot(delta.getYaw(), delta.getPitch());
    }

    private void updateOffset(Vec3d velocity) {
        if (velocity == null) {
            offset = Vec3d.ZERO;
            return;
        }
        offset = new Vec3d(
                offset.x * 0.86 + gauss() * Math.abs(velocity.x) * 0.18,
                offset.y * 0.86 + gauss() * Math.abs(velocity.y) * 0.18,
                offset.z * 0.86 + gauss() * Math.abs(velocity.z) * 0.18);
    }

    private double gauss() {
        return Math.max(-2.2, Math.min(2.2, ThreadLocalRandom.current().nextGaussian()));
    }
}
