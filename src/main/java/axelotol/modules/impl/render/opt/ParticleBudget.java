package axelotol.modules.impl.render.opt;

import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;

public final class ParticleBudget {
    private static final double COMBAT_DIST_SQ = 20.0 * 20.0;
    private static long lastTick = Long.MIN_VALUE;
    private static int tickCount;

    private ParticleBudget() {}

    public static void reset() {
        lastTick = Long.MIN_VALUE;
        tickCount = 0;
    }

    public static boolean allowSpawn(ParticleType<?> type, double x, double y, double z,
                                     double camX, double camY, double camZ, long tick) {
        return allowSpawn(isCombat(type), type == ParticleTypes.BLOCK, x, y, z, camX, camY, camZ, tick);
    }

    public static boolean allowSpawn(boolean combat, boolean blockBreak, double x, double y, double z,
                                     double camX, double camY, double camZ, long tick) {
        if (OptConfig.stripDamage && blockBreak) return false;
        if (!OptConfig.active || !OptConfig.particleBudget) return true;
        double dx = x - camX;
        double dy = y - camY;
        double dz = z - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        if (combat) return distSq <= COMBAT_DIST_SQ;
        if (distSq > OptConfig.particleDistSq) return false;
        if (tick != lastTick) {
            lastTick = tick;
            tickCount = 0;
        }
        if (tickCount >= OptConfig.particleTickCap) return false;
        tickCount++;
        return true;
    }

    public static boolean allowRender(double x, double y, double z, double camX, double camY, double camZ) {
        if (!OptConfig.active || !OptConfig.particleBudget) return true;
        double dx = x - camX;
        double dy = y - camY;
        double dz = z - camZ;
        return dx * dx + dy * dy + dz * dz <= OptConfig.particleDistSq * 1.44;
    }

    private static boolean isCombat(ParticleType<?> type) {
        return type == ParticleTypes.CRIT
                || type == ParticleTypes.ENCHANTED_HIT
                || type == ParticleTypes.DAMAGE_INDICATOR
                || type == ParticleTypes.SWEEP_ATTACK;
    }
}
