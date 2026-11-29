package axelotol.util.move;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class HardGate {

    public static final double RANGE = 1.0D;

    private HardGate() {}

    public static boolean active(PlayerEntity player) {
        return nearest(player) != null;
    }

    public static Entity nearest(PlayerEntity player) {
        if (player == null || player.getEntityWorld() == null) return null;
        Entity root = player.getRootVehicle();
        Box area = player.getBoundingBox().expand(RANGE);
        Entity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : player.getEntityWorld().getOtherEntities(player, area, HardGate::isGate)) {
            if (entity.isRemoved()) continue;
            if (entity.getRootVehicle() == root) continue;
            if (!entity.getBoundingBox().intersects(area)) continue;
            double distance = entity.squaredDistanceTo(player);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = entity;
            }
        }
        return best;
    }

    public static double distance(PlayerEntity player) {
        Entity gate = nearest(player);
        if (gate == null) return Double.MAX_VALUE;
        return Math.sqrt(gate.squaredDistanceTo(player));
    }

    public static Vec3d center(PlayerEntity player) {
        Entity gate = nearest(player);
        return gate != null ? gate.getBoundingBox().getCenter() : player.getEyePos();
    }

    private static boolean isGate(Entity entity) {
        if (entity instanceof AbstractBoatEntity) return true;
        String path = Registries.ENTITY_TYPE.getId(entity.getType()).getPath();
        return path.equals("shulker") || path.equals("happy_ghast");
    }
}
