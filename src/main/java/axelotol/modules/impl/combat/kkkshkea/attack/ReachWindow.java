package axelotol.modules.impl.combat.kkkshkea.attack;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class ReachWindow {
    private ReachWindow() {}

    public static boolean allows(double configured, double server, Vec3d sent, Vec3d eye, Vec3d look, Box box) {
        if (configured <= 3.0) return true;
        if (sent == null) return false;
        double range = Math.min(configured, server) - 0.01;
        return hits(box, sent, look, range) && hits(box, eye, look, range);
    }

    private static boolean hits(Box box, Vec3d eye, Vec3d look, double range) {
        return box.contains(eye) || box.raycast(eye, eye.add(look.multiply(range))).isPresent();
    }

    public static boolean flight(double configured, double server, Vec3d sent, Vec3d eye, Vec3d look, Box box) {
        if (sent == null || eye == null || look.lengthSquared() < 1.0e-8) return false;
        double range = Math.min(configured, server) - 0.03;
        return range > 0 && hits(box, sent, look, range) && hits(box, eye, look, range);
    }
}
