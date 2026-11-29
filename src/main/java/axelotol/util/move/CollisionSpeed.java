package axelotol.util.move;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.AbstractTeam;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class CollisionSpeed {
    private static final int MAX_ENTITIES = 3;
    private static final double PER_ENTITY = 0.06;

    private CollisionSpeed() {}

    public static int countNearby(PlayerEntity player, World world) {
        int count = 0;

        for (var entity : world.getOtherEntities(player, player.getBoundingBox().expand(0.15),
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator()
                        && e.getType() != EntityType.ARMOR_STAND && e.getType() != EntityType.BAT
                        && e.getType() != EntityType.PARROT
                        && teamsAllowCollision(player.getScoreboardTeam(), e.getScoreboardTeam()))) {
            if (++count == MAX_ENTITIES) break;
        }
        return count;
    }

    private static boolean teamsAllowCollision(AbstractTeam first, AbstractTeam second) {
        return allowsCollision(first == null ? AbstractTeam.CollisionRule.ALWAYS : first.getCollisionRule(),
                second == null ? AbstractTeam.CollisionRule.ALWAYS : second.getCollisionRule(),
                first != null && first.isEqual(second));
    }

    static boolean allowsCollision(AbstractTeam.CollisionRule first, AbstractTeam.CollisionRule second, boolean sameTeam) {

        if (first == AbstractTeam.CollisionRule.NEVER || second == AbstractTeam.CollisionRule.NEVER) return false;
        if (sameTeam && (first == AbstractTeam.CollisionRule.PUSH_OWN_TEAM || second == AbstractTeam.CollisionRule.PUSH_OWN_TEAM)) return false;
        return sameTeam || (first != AbstractTeam.CollisionRule.PUSH_OTHER_TEAMS && second != AbstractTeam.CollisionRule.PUSH_OTHER_TEAMS);
    }

    public static Vec3d accelerate(Vec3d velocity, double directionX, double directionZ, int nearby) {
        double length = Math.hypot(directionX, directionZ);
        if (nearby <= 0 || length < 1.0e-7 || !Double.isFinite(length)) return velocity;
        double scale = PER_ENTITY * Math.min(nearby, MAX_ENTITIES) / length;
        return velocity.add(directionX * scale, 0, directionZ * scale);
    }
}
