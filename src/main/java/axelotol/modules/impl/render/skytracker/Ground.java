package axelotol.modules.impl.render.skytracker;

import net.minecraft.block.ShapeContext;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;

final class Ground {
    private Ground() {}

    static Vec3d find(BlockView world, Vec3d pos, ShapeContext context) {
        double bottom = world.getBottomY() - 0.05;
        double ceiling = Math.min(pos.y, world.getTopYInclusive() + 2.0);
        if (ceiling <= bottom) return null;
        double lift = Math.max(0.1, (ceiling - bottom) * 0.002);
        Vec3d start = new Vec3d(pos.x, ceiling + lift, pos.z);
        Vec3d end = new Vec3d(pos.x, bottom, pos.z);
        var hit = world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, context));
        return hit.getType() == HitResult.Type.BLOCK && !hit.isInsideBlock() && hit.getPos().y <= pos.y + 0.05
                ? hit.getPos() : null;
    }
}
