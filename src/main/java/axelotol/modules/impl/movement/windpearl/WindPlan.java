package axelotol.modules.impl.movement.windpearl;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import axelotol.util.player.PearlAim;

public final class WindPlan {
    public record Shot(int delay, int ticks, Vec3d velocity, double height, double error) {}

    private WindPlan() {}

    public static Shot solve(Vec3d pearl, Vec3d velocity, int age, Vec3d origin, Vec3d inherited, double targetY) {
        Vec3d[] path = new Vec3d[65];
        path[0] = pearl;
        int length = 1;
        while (length < path.length) {
            velocity = PearlAim.step(velocity);
            if (velocity.y <= 0) break;
            path[length] = path[length - 1].add(velocity);
            length++;
        }
        Shot best = null;
        for (int delay = 0; delay < Math.min(32, length - 2); delay++) {
            Vec3d start = origin.add(inherited.multiply(delay));
            for (int impact = delay + 2; impact < length; impact++) {
                if (Math.abs(path[impact - 1].y - targetY) > 2) continue;
                int flight = impact - delay - 1;
                Vec3d middle = path[impact - 1].lerp(path[impact], 0.5);
                Vec3d direction = middle.subtract(start).multiply(1.0 / flight).subtract(inherited);
                if (direction.lengthSquared() < 1.0E-8) continue;
                Vec3d shot = direction.normalize().multiply(1.5);
                Vec3d wind = shot.add(inherited);
                for (int tick = delay + 1; tick < length; tick++) {
                    Vec3d position = start.add(wind.multiply(tick - delay - 1));
                    double margin = Math.max(0, Math.min(0.3, (age + tick - 2) / 20.0));
                    Box box = new Box(position.x - 0.15625, position.y - 0.15, position.z - 0.15625,
                            position.x + 0.15625, position.y + 0.1625, position.z + 0.15625).expand(margin);
                    if (!box.contains(path[tick - 1]) && box.raycast(path[tick - 1], path[tick]).isEmpty()) continue;
                    double height = path[tick - 1].y;
                    double error = Math.abs(height - targetY);
                    if (best == null || error + tick * 0.001 < best.error() + best.ticks() * 0.001) {
                        best = new Shot(delay, tick, shot, height, error);
                    }
                    break;
                }
            }
        }
        return best;
    }
}
