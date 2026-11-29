package axelotol.util.crash;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.misc.AntiCrash;

public final class AntiCrashGuard {
    private static final double MAX_COORD = 3.0E7;
    private static final float MAX_ANGLE = 1.0E7f;

    private static AntiCrash cached;
    private static int particlesThisTick;
    private static int blockedParticles;
    private static boolean queueParticleClear;

    private AntiCrashGuard() {}

    public static void beginTick(AntiCrash module) {
        if (module != null && module.isState()) {
            cached = module;
        } else {
            cached = null;
        }
        particlesThisTick = 0;
        blockedParticles = 0;
    }

    public static void finishTick() {
        if (cached == null) return;
        int maxParticles = cached.maxParticlesPerTick.getInt();
        if (blockedParticles >= 20 || particlesThisTick >= maxParticles) {
            queueParticleClear = true;
        }
    }

    public static boolean consumeQueuedParticleClear() {
        if (!queueParticleClear) return false;
        queueParticleClear = false;
        return active();
    }

    public static boolean active() {
        return cached != null && cached.isState();
    }

    public static boolean protects(String key) {
        return active() && cached.protections.isSelected(key);
    }

    public static boolean isInvalidDouble(double value) {
        return Double.isNaN(value) || Double.isInfinite(value) || Math.abs(value) > MAX_COORD;
    }

    public static boolean isInvalidFloat(float value) {
        return Float.isNaN(value) || Float.isInfinite(value) || Math.abs(value) > MAX_ANGLE;
    }

    public static boolean isInvalidVec(Vec3d vec) {
        return vec == null || isInvalidDouble(vec.x) || isInvalidDouble(vec.y) || isInvalidDouble(vec.z);
    }

    public static boolean isInvalidEntity(Entity entity) {
        if (entity == null || entity.getType() == null) return true;
        Vec3d pos = entity.getEntityPos();
        if (isInvalidVec(pos)) return true;
        if (isInvalidFloat(entity.getYaw()) || isInvalidFloat(entity.getPitch())) return true;
        try {
            Box box = entity.getBoundingBox();
            if (box == null) return true;
            if (isInvalidDouble(box.minX) || isInvalidDouble(box.maxX)
                    || isInvalidDouble(box.minY) || isInvalidDouble(box.maxY)
                    || isInvalidDouble(box.minZ) || isInvalidDouble(box.maxZ)) {
                return true;
            }
            double size = Math.max(box.getLengthX(), Math.max(box.getLengthY(), box.getLengthZ()));
            if (size > 4096.0 || size < 0.0) return true;
        } catch (Throwable ignored) {
            return true;
        }
        return false;
    }

    public static boolean shouldBlockParticlePacket(int count) {
        if (!protects("Партиклы")) return false;
        int amount = Math.max(1, count);
        int maxPacket = cached.maxPacketParticles.getInt();
        if (amount > maxPacket) {
            blockedParticles += amount;
            return true;
        }
        return shouldBlockParticles(amount);
    }

    public static boolean shouldBlockParticles(int amount) {
        if (!protects("Партиклы") || amount <= 0) return false;
        int max = cached.maxParticlesPerTick.getInt();
        if (particlesThisTick + amount > max) {
            blockedParticles += amount;
            return true;
        }
        particlesThisTick += amount;
        return false;
    }

    public static int blockedParticlesThisTick() {
        return blockedParticles;
    }

    public static void notifyBlocked(String reason) {
        if (cached != null) {
            cached.notifyBlocked(reason);
        }
    }
}
