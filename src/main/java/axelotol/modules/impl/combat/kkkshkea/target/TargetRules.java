package axelotol.modules.impl.combat.kkkshkea.target;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import java.util.function.IntFunction;

public final class TargetRules {
    private TargetRules() {}

    public static boolean valid(LivingEntity entity, Entity local, IntFunction<Entity> lookup) {
        if (entity == null || entity == local || entity.isRemoved() || !entity.isAlive() || entity.getHealth() <= 0
                || entity.isSpectator() || !entity.canHit()) return false;
        if (entity instanceof MobEntity && (entity.isInvisible() || entity.isInvulnerable())) return false;
        return lookup.apply(entity.getId()) == entity;
    }
}
