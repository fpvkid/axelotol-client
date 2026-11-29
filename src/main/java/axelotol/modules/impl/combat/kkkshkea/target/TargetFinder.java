package axelotol.modules.impl.combat.kkkshkea.target;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.combat.AntiBot;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.util.IMinecraft;
import axelotol.util.repository.friend.FriendUtils;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TargetFinder implements IMinecraft {
    final MultiPoint pointFinder = new MultiPoint();
    LivingEntity currentTarget;
    LivingEntity combatTarget;
    long lastCombatTimeMs;
    int targetGraceTicks = 0;
    int targetLockTicks = 0;

    private static final int GRACE_PERIOD = 20;
    private static final float RANGE_HYSTERESIS = 0.90f;
    private static final float SWITCH_DISTANCE_THRESHOLD = 1.35f;
    private static final long COMBAT_MEMORY_MS = 4500L;

    public TargetFinder() {
        this.currentTarget = null;
    }

    public void noteCombatTarget(LivingEntity entity) {
        if (entity != null && entity.isAlive()) {
            this.combatTarget = entity;
            this.lastCombatTimeMs = System.currentTimeMillis();
        }
    }

    public boolean isInActiveCombatWith(LivingEntity entity) {
        if (entity == null || combatTarget == null || !combatTarget.isAlive()) return false;
        return entity == combatTarget && System.currentTimeMillis() - lastCombatTimeMs <= COMBAT_MEMORY_MS;
    }

    private static double fastAcos(double x) {
        double negate = x < 0 ? 1.0 : 0.0;
        x = Math.abs(x);
        double ret = -0.0187293;
        ret = ret * x + 0.0742610;
        ret = ret * x - 0.2121144;
        ret = ret * x + 1.5707288;
        ret = ret * Math.sqrt(1.0 - x);
        ret = ret - 2.0 * negate * ret;
        return negate * Math.PI + ret;
    }

    private double cameraAngleDiff(LivingEntity entity) {
        if (mc.player == null || entity == null) return 180.0;
        double eyeX = mc.player.getX();
        double eyeY = mc.player.getEyeY();
        double eyeZ = mc.player.getZ();
        Box box = entity.getBoundingBox();
        double tx = (box.minX + box.maxX) * 0.5 - eyeX;
        double ty = (box.minY + box.maxY) * 0.5 - eyeY;
        double tz = (box.minZ + box.maxZ) * 0.5 - eyeZ;
        double lenSq = tx * tx + ty * ty + tz * tz;
        if (lenSq < 1.0E-6) return 0.0;
        double invLen = 1.0 / Math.sqrt(lenSq);
        tx *= invLen; ty *= invLen; tz *= invLen;
        float yaw = mc.player.getYaw() * 0.017453292f;
        float pitch = mc.player.getPitch() * 0.017453292f;
        double cx = -MathHelper.sin(yaw) * MathHelper.cos(pitch);
        double cy = -MathHelper.sin(pitch);
        double cz = MathHelper.cos(yaw) * MathHelper.cos(pitch);
        double dot = MathHelper.clamp(cx * tx + cy * ty + cz * tz, -1.0, 1.0);
        return Math.toDegrees(fastAcos(dot));
    }

    private float getDistance(Entity entity) {
        if (mc.player == null) return 1000f;
        double eyeX = mc.player.getX();
        double eyeY = mc.player.getEyeY();
        double eyeZ = mc.player.getZ();
        Box box = entity.getBoundingBox();
        double dx = Math.max(0, Math.max(box.minX - eyeX, eyeX - box.maxX));
        double dy = Math.max(0, Math.max(box.minY - eyeY, eyeY - box.maxY));
        double dz = Math.max(0, Math.max(box.minZ - eyeZ, eyeZ - box.maxZ));
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public LivingEntity findTarget(Iterable<? extends Entity> entities, float acquireRange, boolean ignoreWalls,
                                   Predicate<LivingEntity> filter) {
        kkkkk aura = kkkkk.getInstance();
        float attackRange = aura != null ? aura.effectiveReach() : 3.0f;
        if (currentTarget != null && !filter.test(currentTarget)) releaseTarget();
        if (currentTarget != null) {
            if (currentTarget.hurtTime > 0 && getDistance(currentTarget) <= attackRange + 0.8f) {
                noteCombatTarget(currentTarget);
            }
            if (!isTargetStillValid(currentTarget, acquireRange, ignoreWalls, filter)) {
                float dist = getDistance(currentTarget);
                if (currentTarget.isAlive() && currentTarget.getHealth() > 0
                        && targetGraceTicks > 0 && dist <= acquireRange + RANGE_HYSTERESIS + 0.5f) {
                    targetGraceTicks--;
                    return currentTarget;
                }
                releaseTarget();
            } else {
                targetGraceTicks = GRACE_PERIOD;
                targetLockTicks++;
            }
        }

        if (currentTarget != null) {
            float currentDist = getDistance(currentTarget);
            boolean locked = aura != null && aura.isState() && aura.isTargetLock();
            double currentViewAngle = cameraAngleDiff(currentTarget);
            boolean fightingCurrent = isInActiveCombatWith(currentTarget);

            if (locked) {
                if (currentDist <= attackRange + 0.85f) {
                    return currentTarget;
                }
                if (fightingCurrent && currentViewAngle <= 75.0 && currentDist <= acquireRange + RANGE_HYSTERESIS) {
                    return currentTarget;
                }
                if (currentViewAngle <= 45.0 && currentDist <= acquireRange + 0.50f) {
                    return currentTarget;
                }
            } else if (fightingCurrent && currentViewAngle <= 55.0 && currentDist <= attackRange + 1.05f) {
                return currentTarget;
            }

            LivingEntity better = scan(entities, acquireRange, ignoreWalls, filter, currentTarget);
            if (better != null) {
                float betterDist = getDistance(better);
                double betterViewAngle = cameraAngleDiff(better);
                boolean deliberateLookSwitch = currentViewAngle > 58.0 && betterViewAngle <= 20.0 && betterDist <= attackRange;
                if (!currentTarget.isGliding() && better.isGliding() && betterDist <= attackRange + 0.6f && currentDist > attackRange) {
                    setTarget(better);
                } else if (deliberateLookSwitch && currentDist > attackRange + 0.25f) {
                    setTarget(better);
                } else if (!locked && !fightingCurrent && betterDist <= attackRange && currentDist > attackRange + 0.5f) {
                    setTarget(better);
                } else if (!locked && !fightingCurrent
                        && betterDist < currentDist - SWITCH_DISTANCE_THRESHOLD
                        && betterViewAngle + 15.0 < currentViewAngle
                        && targetLockTicks > 14) {
                    setTarget(better);
                }
            }
            return currentTarget;
        }

        LivingEntity best = scan(entities, acquireRange, ignoreWalls, filter, null);
        if (best != null) {
            setTarget(best);
        }
        return currentTarget;
    }

    private LivingEntity scan(Iterable<? extends Entity> entities, float range, boolean ignoreWalls,
                              Predicate<LivingEntity> filter, LivingEntity exclude) {
        kkkkk aura = kkkkk.getInstance();
        float attackRange = aura.effectiveReach();
        String priority = aura.getTargetPriority().getSelected();
        if (ignoreWalls) {
            LivingEntity best = null;
            double bestScore = Double.MAX_VALUE;
            for (Entity entity : entities) {
                if (!(entity instanceof LivingEntity living) || living == exclude) continue;
                if (!filter.test(living)) continue;
                float dist = getDistance(living);
                if (dist > range) continue;
                double score = weight(living, dist, attackRange, priority);
                if (score < bestScore) {
                    bestScore = score;
                    best = living;
                }
            }
            return best;
        }

        LivingEntity c0 = null, c1 = null, c2 = null, c3 = null;
        double s0 = Double.MAX_VALUE, s1 = Double.MAX_VALUE, s2 = Double.MAX_VALUE, s3 = Double.MAX_VALUE;

        for (Entity entity : entities) {
            if (!(entity instanceof LivingEntity living) || living == exclude) continue;
            if (!filter.test(living)) continue;
            float dist = getDistance(living);
            if (dist > range) continue;
            double score = weight(living, dist, attackRange, priority);
            if (score < s0) {
                c3 = c2; s3 = s2;
                c2 = c1; s2 = s1;
                c1 = c0; s1 = s0;
                c0 = living; s0 = score;
            } else if (score < s1) {
                c3 = c2; s3 = s2;
                c2 = c1; s2 = s1;
                c1 = living; s1 = score;
            } else if (score < s2) {
                c3 = c2; s3 = s2;
                c2 = living; s2 = score;
            } else if (score < s3) {
                c3 = living; s3 = score;
            }
        }

        if (c0 != null && pointFinder.hasValidPoint(c0, range, false)) return c0;
        if (c1 != null && pointFinder.hasValidPoint(c1, range, false)) return c1;
        if (c2 != null && pointFinder.hasValidPoint(c2, range, false)) return c2;
        if (c3 != null && pointFinder.hasValidPoint(c3, range, false)) return c3;
        return null;
    }

    private double weight(LivingEntity entity, float dist, float attackRange, String priority) {
        double shared = 0;
        double angleDeg = cameraAngleDiff(entity);
        double viewScore = angleDeg * 0.085;
        if (mc.targetedEntity == entity || angleDeg <= 14.0) {
            viewScore -= 2.8;
        } else if (angleDeg <= 28.0) {
            viewScore -= 1.4;
        }
        double combatBonus = isInActiveCombatWith(entity) ? -4.8 : 0.0;
        if (entity == currentTarget) {
            combatBonus -= 2.2;
        }

        if (dist > attackRange) {
            if (isClosingGlider(entity, attackRange) && dist <= attackRange + 3.5f) {
                return dist + 0.8 + viewScore * 0.35 + combatBonus + shared;
            }
            if (isInActiveCombatWith(entity) && dist <= attackRange + 1.15f && angleDeg <= 45.0) {
                return dist + 1.6 + viewScore * 0.4 + combatBonus + shared;
            }
            return 1000.0 + dist + viewScore + combatBonus + shared;
        }
        return switch (priority) {
            case "По взгляду" -> angleDeg * 0.25 + dist * 0.35 + combatBonus + shared;
            case "Слабейшая" -> entity.getHealth() + entity.getAbsorptionAmount() + dist * 0.15 + viewScore * 0.5 + combatBonus + shared;
            case "Умная" -> {
                double score = dist * 0.85
                        + (entity.getHealth() + entity.getAbsorptionAmount()) * 0.18
                        + Math.min(20, entity.getArmor()) * 0.10
                        + viewScore
                        + combatBonus;
                if (entity.isBlocking()) score += 0.8;
                if (entity.hurtTime > 0) score -= 0.6;
                yield score + shared;
            }
            default -> dist + viewScore * 0.55 + combatBonus + shared;
        };
    }

    private boolean isClosingGlider(LivingEntity entity, float attackRange) {
        if (mc.player == null || entity == null || !entity.isGliding()) return false;
        if (getDistance(entity) <= attackRange + 1.25f) return true;
        Vec3d toPlayer = mc.player.getEntityPos().subtract(entity.getEntityPos());
        if (toPlayer.lengthSquared() < 1.0E-4) return true;
        Vec3d vel = entity.getEntityPos().subtract(entity.getLerpedPos(0f));
        if (vel.lengthSquared() < 1.0E-4) vel = entity.getVelocity();
        return vel.subtract(mc.player.getVelocity()).dotProduct(toPlayer.normalize()) > 0.18;
    }

    private boolean isTargetStillValid(LivingEntity entity, float acquireRange, boolean ignoreWalls,
                                       Predicate<LivingEntity> filter) {
        if (entity == null || !entity.isAlive() || entity.getHealth() <= 0) return false;
        if (!filter.test(entity)) return false;
        if (mc.player == null) return false;

        float keepRange = acquireRange + RANGE_HYSTERESIS;
        float dist = getDistance(entity);
        if (dist > keepRange) return false;

        if (!ignoreWalls) {
            return pointFinder.hasValidPoint(entity, keepRange, false);
        }
        return true;
    }

    private void setTarget(LivingEntity entity) {
        this.currentTarget = entity;
        this.targetGraceTicks = GRACE_PERIOD;
        this.targetLockTicks = 0;
    }

    public void releaseTarget() {
        this.currentTarget = null;
        this.targetGraceTicks = 0;
        this.targetLockTicks = 0;
    }

    @RequiredArgsConstructor
    @FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
    public static class EntityFilter {
        static final Set<String> PLAYER_KINDS = Set.of("Игроки", "Друзья", "Голые инвинки", "Инвизки");
        List<String> targetSettings;

        public boolean playersOnly() {
            return !targetSettings.isEmpty() && targetSettings.stream().allMatch(PLAYER_KINDS::contains);
        }

        public boolean isValid(LivingEntity entity) {
            if (mc.player == null || mc.world == null || !TargetRules.valid(entity, mc.player, mc.world::getEntityById)) return false;
            if (isBotPlayer(entity)) return false;
            return isValidEntityType(entity);
        }

        private boolean isBotPlayer(LivingEntity entity) {
            return entity instanceof PlayerEntity player && AntiBot.isBot(player);
        }

        private boolean isValidEntityType(LivingEntity entity) {
            if (entity instanceof PlayerEntity player) {
                if (FriendUtils.isFriend(player)) {
                    return targetSettings.contains("Друзья");
                }
                if (player.isInvisible()) {
                    boolean isNaked = player.getEquippedStack(EquipmentSlot.HEAD).isEmpty()
                            && player.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
                            && player.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
                            && player.getEquippedStack(EquipmentSlot.FEET).isEmpty();
                    if (isNaked) {
                        return targetSettings.contains("Голые инвинки") || targetSettings.contains("Инвизки");
                    } else {
                        return targetSettings.contains("Инвизки");
                    }
                }
                return targetSettings.contains("Игроки");
            }
            if (entity instanceof AnimalEntity) {
                return targetSettings.contains("Животные");
            }
            if (entity instanceof MobEntity) {
                return targetSettings.contains("Мобы");
            }
            if (entity instanceof ArmorStandEntity stand) {
                boolean hasArmor = !stand.getEquippedStack(EquipmentSlot.HEAD).isEmpty()
                        || !stand.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
                        || !stand.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
                        || !stand.getEquippedStack(EquipmentSlot.FEET).isEmpty();
                if (hasArmor) {
                    return targetSettings.contains("Стойки для брони");
                } else {
                    return targetSettings.contains("Стойки");
                }
            }
            return false;
        }
    }
}
