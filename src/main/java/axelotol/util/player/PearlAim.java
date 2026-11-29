package axelotol.util.player;

import net.minecraft.util.math.Vec3d;

public final class PearlAim {
    public record Shot(Vec3d velocity, int ticks, double error) {}
    private static final double DRAG = (double) 0.99F;

    private PearlAim() {}

    public static Vec3d step(Vec3d velocity) {
        return velocity.subtract(0, 0.03, 0).multiply(DRAG);
    }

    public static Shot solve(Vec3d start, Vec3d inherited, Vec3d target, Vec3d motion) {
        Shot best = null;
        double scale = 0;
        double drag = 1;
        Vec3d gravity = Vec3d.ZERO;
        Vec3d fall = Vec3d.ZERO;
        for (int ticks = 1; ticks <= 60; ticks++) {
            drag *= DRAG;
            scale += drag;
            gravity = step(gravity);
            fall = fall.add(gravity);
            Vec3d offset = target.add(motion.multiply(ticks)).subtract(start).subtract(fall);
            Vec3d direction = offset.multiply(1 / scale).subtract(inherited);
            if (direction.lengthSquared() < 1.0E-8) continue;
            Vec3d shot = direction.normalize().multiply(1.5);
            double error = shot.add(inherited).multiply(scale).squaredDistanceTo(offset);
            if (best == null || error + ticks * 0.002 < best.error() + best.ticks() * 0.002) {
                best = new Shot(shot, ticks, error);
            }
        }
        return best;
    }
}
