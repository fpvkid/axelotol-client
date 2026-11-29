package axelotol.modules.impl.combat.kkkshkea;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class FlightPath {
    private Vec3d pos;
    private Vec3d velocity = Vec3d.ZERO;
    private Vec3d acceleration = Vec3d.ZERO;
    private int age;

    public void reset() {
        pos = null;
        velocity = acceleration = Vec3d.ZERO;
    }

    public void update(Vec3d next, int tick) {
        if (pos != null && tick == age) return;
        int dt = tick - age;
        if (pos == null || dt < 1 || dt > 5 || next.squaredDistanceTo(pos) > 256) {
            velocity = acceleration = Vec3d.ZERO;
        } else {
            Vec3d raw = next.subtract(pos).multiply(1.0 / dt);
            Vec3d prev = velocity;
            velocity = velocity.multiply(0.3).add(raw.multiply(0.7));
            acceleration = limit(velocity.subtract(prev).multiply(1.0 / dt), 0.3);
        }
        pos = next;
        age = tick;
    }

    public Vec3d lead(Vec3d delta, double speed, double maxTicks) {
        double ticks = intercept(delta, velocity, Math.max(0.1, speed), maxTicks);
        return velocity.multiply(ticks).add(acceleration.multiply(0.25 * ticks * ticks));
    }

    public Vec3d velocity() {
        return velocity;
    }

    public static double intercept(Vec3d delta, Vec3d motion, double speed, double cap) {
        if (cap <= 0 || speed <= 0 || delta.lengthSquared() < 1.0e-8) return 0;
        double a = motion.lengthSquared() - speed * speed;
        double b = 2 * delta.dotProduct(motion);
        double c = delta.lengthSquared();
        double t = c / Math.max(0.01, speed * speed);
        t = Math.sqrt(t);
        if (Math.abs(a) < 1.0e-8) {
            if (b < -1.0e-8) t = -c / b;
        } else {
            double d = b * b - 4 * a * c;
            if (d >= 0) {
                double root = Math.sqrt(d);
                double first = (-b - root) / (2 * a);
                double second = (-b + root) / (2 * a);
                if (first >= 0 && second >= 0) t = Math.min(first, second);
                else if (first >= 0 || second >= 0) t = Math.max(first, second);
            }
        }
        return MathHelper.clamp(t, 0, cap);
    }

    public static Vec3d point(Box box, Vec3d eye) {
        double inset = Math.min(0.06, Math.min(box.getLengthX(), Math.min(box.getLengthY(), box.getLengthZ())) * 0.2);
        return new Vec3d(MathHelper.clamp(eye.x, box.minX + inset, box.maxX - inset),
                MathHelper.clamp(eye.y, box.minY + inset, box.maxY - inset),
                MathHelper.clamp(eye.z, box.minZ + inset, box.maxZ - inset));
    }

    private static Vec3d limit(Vec3d value, double max) {
        return value.lengthSquared() > max * max ? value.normalize().multiply(max) : value;
    }
}
