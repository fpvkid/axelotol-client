package axelotol.modules.impl.combat;

import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.WitherSkullEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.BedItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import axelotol.modules.impl.combat.crystal.CrystalDamage;
import axelotol.util.IMinecraft;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.repository.friend.FriendUtils;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class SmartTotemBrain implements IMinecraft {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final Direction[] HORIZONTAL_DIRS = {
            Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    public record Decision(boolean equipTotem, boolean urgent, boolean immediateEmergency, boolean allowReturn, String reason) {}

    private record DamageSample(long timeMs, float amount) {}

    private final ArrayDeque<Long> crystalEventTimes = new ArrayDeque<>();
    private final ArrayDeque<DamageSample> recentDamage = new ArrayDeque<>();
    private final Map<Integer, Double> enemyLastY = new HashMap<>();
    private final Map<Integer, Double> enemyFallStartY = new HashMap<>();

    private long crystalCombatUntilMs;
    private long burstCrystalUntilMs;
    private long preCrystalUntilMs;
    private long windChargeAlertUntilMs;
    private long returnLockUntilMs;
    private long lastSelfPopMs;
    private long safeSinceMs;

    private float lastTrackedEffectiveHp = -1f;
    private float selfFallStartY;
    private boolean selfWasFalling;

    private BlockPos hotObsidianPos;
    private long hotObsidianUntilMs;

    private PlayerEntity dangerousFallingPlayer;
    private PlayerEntity dangerousElytraPlayer;

    public void reset() {
        crystalEventTimes.clear();
        recentDamage.clear();
        enemyLastY.clear();
        enemyFallStartY.clear();
        crystalCombatUntilMs = 0L;
        burstCrystalUntilMs = 0L;
        preCrystalUntilMs = 0L;
        windChargeAlertUntilMs = 0L;
        returnLockUntilMs = 0L;
        lastSelfPopMs = 0L;
        safeSinceMs = 0L;
        lastTrackedEffectiveHp = -1f;
        selfFallStartY = 0f;
        selfWasFalling = false;
        hotObsidianPos = null;
        hotObsidianUntilMs = 0L;
        dangerousFallingPlayer = null;
        dangerousElytraPlayer = null;
    }

    public PlayerEntity getDangerousFallingPlayer() {
        return dangerousFallingPlayer;
    }

    public PlayerEntity getDangerousElytraPlayer() {
        return dangerousElytraPlayer;
    }

    public void onSelfTotemPop() {
        long now = System.currentTimeMillis();
        lastSelfPopMs = now;
        returnLockUntilMs = Math.max(returnLockUntilMs, now + 3200L);
        safeSinceMs = 0L;
        if (hasHostilePlayerWithin(12.0) || now < crystalCombatUntilMs) {
            crystalCombatUntilMs = Math.max(crystalCombatUntilMs, now + 3800L);
            burstCrystalUntilMs = Math.max(burstCrystalUntilMs, now + 3200L);
        }
    }

    public boolean onEntitySpawnPacket(EntityType<?> type, double x, double y, double z) {
        if (mc.player == null || mc.world == null) return false;
        double distSq = mc.player.squaredDistanceTo(x, y, z);
        if (distSq > 196.0) return false;

        long now = System.currentTimeMillis();
        if (type == EntityType.END_CRYSTAL) {
            recordCrystalPulse(now);
            crystalCombatUntilMs = Math.max(crystalCombatUntilMs, now + 3600L);
            returnLockUntilMs = Math.max(returnLockUntilMs, now + 2400L);
            safeSinceMs = 0L;
            return true;
        }
        if (type == EntityType.WIND_CHARGE || type == EntityType.BREEZE_WIND_CHARGE) {
            if (distSq <= 100.0 && hasHostilePlayerWithin(11.0)) {
                windChargeAlertUntilMs = Math.max(windChargeAlertUntilMs, now + 2400L);
                safeSinceMs = 0L;
                return true;
            }
            return false;
        }
        if (type == EntityType.TNT || type == EntityType.TNT_MINECART
                || type == EntityType.WITHER_SKULL || type == EntityType.FIREBALL) {
            returnLockUntilMs = Math.max(returnLockUntilMs, now + 1800L);
            safeSinceMs = 0L;
            return true;
        }
        return false;
    }

    public boolean onExplosionPacket(Vec3d center) {
        if (mc.player == null || center == null) return false;
        if (mc.player.squaredDistanceTo(center) > 196.0) return false;
        long now = System.currentTimeMillis();
        recordCrystalPulse(now);
        crystalCombatUntilMs = Math.max(crystalCombatUntilMs, now + 3500L);
        returnLockUntilMs = Math.max(returnLockUntilMs, now + 2400L);
        safeSinceMs = 0L;
        return true;
    }

    public boolean onSelfVelocityPacket(Vec3d vel) {
        if (mc.player == null || vel == null) return false;
        if (vel.lengthSquared() < 0.36) return false;
        if (!hasHostilePlayerWithin(11.0)) return false;
        safeSinceMs = 0L;
        return mc.player.getHealth() + mc.player.getAbsorptionAmount() <= 14.0f
                || System.currentTimeMillis() < crystalCombatUntilMs;
    }

    public boolean onBlockChanged(BlockPos pos, BlockState state) {
        if (mc.player == null || mc.world == null || pos == null || state == null) return false;
        boolean crystalBase = state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK);
        boolean anchor = state.isOf(Blocks.RESPAWN_ANCHOR);
        boolean bed = state.getBlock() instanceof BedBlock && mc.world.getRegistryKey() != World.OVERWORLD;
        if (!crystalBase && !anchor && !bed) return false;

        double distSq = mc.player.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        if (distSq > 64.0) return false;

        long now = System.currentTimeMillis();
        if (bed) {
            float dmg = CrystalDamage.damage(pos.toCenterPos(), mc.player, mc.player.getBoundingBox(), pos, null, 5.0f);
            if (dmg >= 3.5f || hasHostilePlayerWithin(8.5)) {
                preCrystalUntilMs = Math.max(preCrystalUntilMs, now + 2600L);
                returnLockUntilMs = Math.max(returnLockUntilMs, now + 2000L);
                safeSinceMs = 0L;
                return true;
            }
            return false;
        }

        if (anchor && mc.world.getRegistryKey() != World.NETHER) {
            int charges = state.get(RespawnAnchorBlock.CHARGES);
            if (charges > 0 || hasHostilePlayerWithin(9.0)) {
                float dmg = calcAnchorDamage(pos, mc.player.getBoundingBox());
                if (dmg >= 3.5f || charges > 0) {
                    preCrystalUntilMs = Math.max(preCrystalUntilMs, now + 2600L);
                    crystalCombatUntilMs = Math.max(crystalCombatUntilMs, now + 3000L);
                    returnLockUntilMs = Math.max(returnLockUntilMs, now + 2000L);
                    safeSinceMs = 0L;
                    return true;
                }
            }
            return false;
        }

        if (crystalBase && hasHostilePlayerWithin(10.0)) {
            Vec3d crystalPos = new Vec3d(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
            float dmg = Math.max(
                    CrystalDamage.damage(crystalPos, mc.player, mc.player.getBoundingBox(), null, pos, 6.0f, null, false),
                    CrystalDamage.damage(crystalPos, mc.player, mc.player.getBoundingBox(), null, pos, 6.0f, null, true)
            );
            float effHp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
            if (dmg >= 4.0f || dmg * 2.2f >= effHp) {
                hotObsidianPos = pos.toImmutable();
                hotObsidianUntilMs = now + 2800L;
                preCrystalUntilMs = Math.max(preCrystalUntilMs, now + 2800L);
                crystalCombatUntilMs = Math.max(crystalCombatUntilMs, now + 3400L);
                returnLockUntilMs = Math.max(returnLockUntilMs, now + 2200L);
                safeSinceMs = 0L;
                return true;
            }
        }
        return false;
    }

    public boolean onHealthPacket(float newHealth) {
        if (mc.player == null) return false;
        long now = System.currentTimeMillis();
        float eff = newHealth + mc.player.getAbsorptionAmount();
        if (lastTrackedEffectiveHp > eff + 0.25f) {
            float lost = lastTrackedEffectiveHp - eff;
            recentDamage.addLast(new DamageSample(now, lost));
            pruneDamage(now);
            if (lost >= 4.0f) {
                returnLockUntilMs = Math.max(returnLockUntilMs, now + 1600L);
                safeSinceMs = 0L;
                lastTrackedEffectiveHp = eff;
                return true;
            }
        }
        lastTrackedEffectiveHp = eff;
        return newHealth <= 6.0f || eff <= 9.0f;
    }

    public boolean onHostileEquipmentChanged(int entityId, ItemStack stack) {
        if (mc.player == null || mc.world == null || stack == null || stack.isEmpty()) return false;
        Entity entity = mc.world.getEntityById(entityId);
        if (!(entity instanceof PlayerEntity other) || other == mc.player || FriendUtils.isFriend(other)) return false;
        if (mc.player.squaredDistanceTo(other) > 100.0) return false;

        Item item = stack.getItem();
        if (isExplosiveIntentItem(item) || item == Items.MACE || isChargedCrossbow(stack)) {
            long now = System.currentTimeMillis();
            if (isExplosiveIntentItem(item)) {
                preCrystalUntilMs = Math.max(preCrystalUntilMs, now + 2200L);
                crystalCombatUntilMs = Math.max(crystalCombatUntilMs, now + 2600L);
            }
            safeSinceMs = 0L;
            return true;
        }
        return false;
    }

    public static int pingExtraLeadTicks(int pingMs, boolean hasSlowInventorySwap) {
        int pingTicks = Math.clamp((Math.max(0, pingMs) + 35) / 50, 0, 5);
        return pingTicks + (hasSlowInventorySwap ? 2 : 0);
    }

    public static float computeEffectiveExplosiveThreat(
            float maxSingleCrystal,
            float secondCrystalUnobstructed,
            int activeCrystals,
            float otherExplosiveDmg,
            float anchorDmg,
            float bedDmg,
            boolean burstCrystalActive,
            boolean elytraWorn,
            boolean fragileArmor,
            int pingMs) {
        float crystalThreat = 0f;
        if (activeCrystals >= 2) {
            crystalThreat = Math.max(maxSingleCrystal * 2.15f, maxSingleCrystal + secondCrystalUnobstructed * 0.95f);
        } else if (activeCrystals == 1) {
            float followUpFactor = burstCrystalActive ? 1.25f : (pingMs >= 65 ? 0.65f : 0.35f);
            crystalThreat = Math.max(maxSingleCrystal * (burstCrystalActive ? 2.25f : 1.30f),
                    maxSingleCrystal + secondCrystalUnobstructed * followUpFactor);
        }
        float total = crystalThreat + otherExplosiveDmg + anchorDmg + bedDmg;
        if (elytraWorn) total *= 1.25f;
        else if (fragileArmor) total *= 1.18f;
        return total;
    }

    public static boolean isPreCrystalLethal(
            float potentialObsidianDmg,
            float hypotheticalFeetDmg,
            float effectiveHp,
            boolean holdingHead,
            boolean burstCrystalActive,
            boolean crystalCombatActive,
            boolean enemyCrystalIntent,
            boolean enemyVeryClose,
            boolean elytraWorn,
            boolean fragileArmor,
            boolean hasHotbarTotem,
            int pingMs) {
        float gearScale = elytraWorn ? 1.25f : (fragileArmor ? 1.16f : 1.0f);
        float swapMargin = (hasHotbarTotem ? 2.0f : 4.2f) + Math.min(3.5f, Math.max(0, pingMs) * 0.02f);
        float headAdjust = holdingHead ? -1.0f : 1.2f;
        float margin = Math.max(1.8f, swapMargin + headAdjust);

        if (potentialObsidianDmg > 0.5f) {
            float scaledSingle = potentialObsidianDmg * gearScale;
            if (scaledSingle >= effectiveHp - margin) {
                return true;
            }
            if (burstCrystalActive || crystalCombatActive || enemyCrystalIntent) {
                float burstMult = burstCrystalActive ? 2.45f : (crystalCombatActive ? 1.95f : 1.75f);
                float projectedBurst = scaledSingle * burstMult;
                if (projectedBurst >= effectiveHp - (holdingHead ? 1.8f : 3.8f)) {
                    return true;
                }
                if (burstCrystalActive && scaledSingle >= 4.2f) {
                    return true;
                }
            }
        }

        if (enemyVeryClose && hypotheticalFeetDmg > 0.5f) {
            float scaledHypo = hypotheticalFeetDmg * gearScale;
            if ((burstCrystalActive || enemyCrystalIntent) && scaledHypo * 1.65f >= effectiveHp - margin) {
                return true;
            }
            if (!hasHotbarTotem && (crystalCombatActive || pingMs >= 75) && scaledHypo >= effectiveHp - margin) {
                return true;
            }
        }
        return false;
    }

    public static boolean isSilentMaceFallThreat(
            double horizontalDist,
            double fallDist,
            double velY,
            boolean holdingMace,
            boolean recentWindCharge) {
        if (horizontalDist > 7.5) return false;
        if (holdingMace && (fallDist >= 1.45 || velY < -0.32)) return true;
        if (recentWindCharge && (fallDist >= 1.55 || velY < -0.35)) return true;
        return horizontalDist <= 6.8 && fallDist >= 2.25 && velY < -0.20;
    }

    public Decision evaluate(boolean preserveHeadOption, boolean hasHotbarTotem, boolean slowSwapMode) {
        if (mc.player == null || mc.world == null) {
            return new Decision(false, false, false, false, "");
        }

        long now = System.currentTimeMillis();
        pruneCrystalPulses(now);
        pruneDamage(now);
        trackSelfFall();

        int pingMs = getPingMs();
        int leadTicks = Math.clamp(2 + pingExtraLeadTicks(pingMs, slowSwapMode && !hasHotbarTotem) / 2, 2, 5);

        float health = mc.player.getHealth();
        float absorption = mc.player.getAbsorptionAmount();
        float effectiveHp = health + absorption;

        if (lastTrackedEffectiveHp > effectiveHp + 0.25f) {
            recentDamage.addLast(new DamageSample(now, lastTrackedEffectiveHp - effectiveHp));
        }
        lastTrackedEffectiveHp = effectiveHp;

        boolean holdingHead = preserveHeadOption && mc.player.getOffHandStack().getItem() == Items.PLAYER_HEAD;
        boolean elytraWorn = InventoryUtils.hasElytra();
        boolean fragileArmor = hasFragileOrMissingArmor();

        Box currentBox = mc.player.getBoundingBox();
        Vec3d vel = mc.player.getVelocity();
        Box predictedBox = currentBox.offset(
                MathHelper.clamp(vel.x * leadTicks, -2.2, 2.2),
                MathHelper.clamp(vel.y * leadTicks, -2.2, 2.2),
                MathHelper.clamp(vel.z * leadTicks, -2.2, 2.2)
        );

        boolean justPopped = (now - lastSelfPopMs) < 2400L;
        if (justPopped && (hasHostilePlayerWithin(12.0) || now < crystalCombatUntilMs)) {
            markThreat(now);
            return new Decision(true, true, true, false, "post-pop");
        }
        if (health <= 4.2f || effectiveHp <= 4.8f || mc.player.getY() < mc.world.getBottomY() + 2.0) {
            markThreat(now);
            return new Decision(true, true, true, false, "critical-hp");
        }

        float maxSingleCrystal = 0f;
        float maxUnobstructedCrystal = 0f;
        float totalCrystalDmg = 0f;
        int activeCrystals = 0;
        float otherExplosiveDmg = 0f;

        for (Entity entity : mc.world.getEntities()) {
            if (!entity.isAlive() || entity == mc.player) continue;
            double distSq = mc.player.squaredDistanceTo(entity);
            if (distSq > 196.0) continue;

            if (entity instanceof EndCrystalEntity) {
                Vec3d cPos = entity.getEntityPos();
                float dNow = worstExplosionDamage(cPos, currentBox, predictedBox, null, 6.0f, false);
                float dAfterCover = worstExplosionDamage(cPos, currentBox, predictedBox, null, 6.0f, true);
                if (dNow > 0.4f || dAfterCover > 1.0f) {
                    activeCrystals++;
                    totalCrystalDmg += dNow;
                    if (dNow > maxSingleCrystal) maxSingleCrystal = dNow;
                    if (dAfterCover > maxUnobstructedCrystal) maxUnobstructedCrystal = dAfterCover;
                }
            } else if (entity instanceof TntEntity) {
                otherExplosiveDmg += worstExplosionDamage(entity.getEntityPos(), currentBox, predictedBox, null, 4.0f, false);
            } else if (entity instanceof TntMinecartEntity) {
                otherExplosiveDmg += worstExplosionDamage(entity.getEntityPos(), currentBox, predictedBox, null, 5.0f, true) * 1.25f;
            } else if (entity instanceof CreeperEntity creeper && (creeper.isIgnited() || creeper.getFuseSpeed() > 0) && distSq <= 64.0) {
                float power = creeper.isCharged() ? 6.0f : 3.0f;
                otherExplosiveDmg += worstExplosionDamage(creeper.getEntityPos(), currentBox, predictedBox, null, power, false);
            } else if ((entity instanceof WitherSkullEntity || entity instanceof FireballEntity) && distSq <= 100.0) {
                float power = entity instanceof FireballEntity ? 2.0f : 1.0f;
                otherExplosiveDmg += worstExplosionDamage(entity.getEntityPos(), currentBox, predictedBox, null, power, false) + 4.5f;
            }
        }

        if (activeCrystals >= 2) {
            burstCrystalUntilMs = Math.max(burstCrystalUntilMs, now + 4200L);
            crystalCombatUntilMs = Math.max(crystalCombatUntilMs, now + 3600L);
        } else if (activeCrystals == 1 && (maxSingleCrystal >= 3.5f || maxUnobstructedCrystal >= 5.5f)) {
            crystalCombatUntilMs = Math.max(crystalCombatUntilMs, now + 3000L);
        }

        boolean burstCrystalActive = now < burstCrystalUntilMs;
        boolean crystalCombatActive = now < crystalCombatUntilMs || burstCrystalActive;

        float anchorDmg = 0f;
        float bedDmg = 0f;
        boolean hostileNear = hasHostilePlayerWithin(8.5);
        boolean nether = mc.world.getRegistryKey() == World.NETHER;
        boolean overworld = mc.world.getRegistryKey() == World.OVERWORLD;
        BlockPos center = mc.player.getBlockPos();
        for (int x = -5; x <= 5; x++) {
            for (int y = -3; y <= 4; y++) {
                for (int z = -5; z <= 5; z++) {
                    BlockPos pos = center.add(x, y, z);
                    BlockState st = mc.world.getBlockState(pos);
                    if (!nether && st.isOf(Blocks.RESPAWN_ANCHOR)) {
                        int charges = st.get(RespawnAnchorBlock.CHARGES);
                        if (charges <= 0 && !hostileNear) continue;
                        float d = Math.max(calcAnchorDamage(pos, currentBox), calcAnchorDamage(pos, predictedBox));
                        if (charges == 0) d *= 0.85f;
                        if (d > anchorDmg) anchorDmg = d;
                    } else if (!overworld && st.getBlock() instanceof BedBlock && hostileNear) {
                        float d = worstExplosionDamage(pos.toCenterPos(), currentBox, predictedBox, pos, 5.0f, false);
                        if (d > bedDmg) bedDmg = d;
                    }
                }
            }
        }

        float totalExplosiveThreat = Math.max(
                totalCrystalDmg + otherExplosiveDmg + anchorDmg + bedDmg,
                computeEffectiveExplosiveThreat(
                        maxSingleCrystal, maxUnobstructedCrystal, activeCrystals,
                        otherExplosiveDmg, anchorDmg, bedDmg,
                        burstCrystalActive, elytraWorn, fragileArmor, pingMs)
        );

        float explosiveMargin = (holdingHead ? 2.5f : 4.2f) + (hasHotbarTotem ? 0.0f : 1.5f);
        if (totalExplosiveThreat >= effectiveHp - explosiveMargin
                || (burstCrystalActive && activeCrystals >= 1 && maxSingleCrystal >= 4.0f)
                || (activeCrystals >= 2 && totalCrystalDmg >= effectiveHp * 0.50f)) {
            markThreat(now);
            boolean immediate = totalExplosiveThreat >= effectiveHp - 2.0f
                    || maxSingleCrystal >= effectiveHp - 1.5f
                    || (burstCrystalActive && activeCrystals >= 1);
            return new Decision(true, true, immediate, false, "explosive");
        }

        dangerousFallingPlayer = null;
        dangerousElytraPlayer = null;
        float maxMeleeThreat = 0f;
        float crossbowThreat = 0f;
        boolean enemyCrystalIntent = false;
        boolean enemyClose = false;
        boolean enemyVeryClose = false;
        boolean oneshotPlayerThreat = false;
        boolean windChargeAlert = now < windChargeAlertUntilMs;

        Set<Integer> activeIds = new HashSet<>();
        for (PlayerEntity other : mc.world.getPlayers()) {
            if (other == mc.player || !other.isAlive() || other.isSpectator()) continue;
            activeIds.add(other.getId());
            if (FriendUtils.isFriend(other)) continue;

            trackEnemyFall(other);
            double dist = mc.player.distanceTo(other);
            if (dist > 24.0) continue;

            if (dist <= 10.0) enemyClose = true;
            if (dist <= 6.6) enemyVeryClose = true;

            ItemStack mainStack = other.getMainHandStack();
            ItemStack offStack = other.getOffHandStack();
            if (dist <= 9.0 && (isExplosiveIntentItem(mainStack.getItem()) || isExplosiveIntentItem(offStack.getItem()))) {
                enemyCrystalIntent = true;
            }

            if (dist <= 11.0 && (isChargedCrossbow(mainStack) || isChargedCrossbow(offStack))) {
                crossbowThreat = Math.max(crossbowThreat, dist <= 5.5 ? 14.5f : 11.0f);
            }

            if (isFallingOneshotThreat(other, windChargeAlert)) {
                dangerousFallingPlayer = other;
                oneshotPlayerThreat = true;
            }

            if (isElytraDiveThreat(other, dist)) {
                dangerousElytraPlayer = other;
                oneshotPlayerThreat = true;
            }

            if (dist <= 5.5) {
                float melee = estimateIncomingMeleeCrit(other);
                if (melee > maxMeleeThreat) maxMeleeThreat = melee;
            }
        }
        enemyLastY.keySet().retainAll(activeIds);
        enemyFallStartY.keySet().retainAll(activeIds);

        if (oneshotPlayerThreat) {
            markThreat(now);
            return new Decision(true, true, true, false, "oneshot-player");
        }

        if (enemyClose) {
            float potentialObsidian = scanPotentialCrystalThreat(currentBox, predictedBox, now);
            float hypotheticalFeet = (enemyVeryClose && (burstCrystalActive || crystalCombatActive
                    || enemyCrystalIntent || now < preCrystalUntilMs || !hasHotbarTotem))
                    ? scanHypotheticalFeetCrystalThreat(currentBox)
                    : 0f;

            if (isPreCrystalLethal(
                    potentialObsidian, hypotheticalFeet, effectiveHp, holdingHead,
                    burstCrystalActive, crystalCombatActive || now < preCrystalUntilMs,
                    enemyCrystalIntent, enemyVeryClose, elytraWorn, fragileArmor, hasHotbarTotem, pingMs)) {
                markThreat(now);
                boolean immediate = potentialObsidian >= effectiveHp - 2.0f || (burstCrystalActive && enemyVeryClose);
                return new Decision(true, true, immediate, false, "pre-crystal");
            }

            if (burstCrystalActive && enemyVeryClose) {
                markThreat(now);
                return new Decision(true, true, false, false, "burst-crystal-lock");
            }
        }

        float projThreat = Math.max(scanIncomingProjectiles(currentBox), crossbowThreat);

        float fallDmg = estimateRealFallDamage();
        if (fallDmg >= effectiveHp - 2.5f) {
            markThreat(now);
            return new Decision(true, true, fallDmg >= effectiveHp - 1.2f, false, "fall");
        }
        if (elytraWorn && mc.player.isGliding()) {
            double speed = vel.length();
            if (health <= 7.5f || (speed > 0.90 && effectiveHp <= 14.0f && isHeadingIntoWall(vel))) {
                markThreat(now);
                return new Decision(true, true, true, false, "elytra-crash");
            }
        }

        float burstDps = sumRecentDamage();
        float singleHitThreat = Math.max(maxMeleeThreat, projThreat);
        float combinedCombatThreat = singleHitThreat + Math.min(burstDps * 0.55f, 7.5f);
        if (elytraWorn || fragileArmor) {
            combinedCombatThreat *= 1.18f;
        }

        float combatMargin = (holdingHead ? 2.4f : 3.8f) + (hasHotbarTotem ? 0.0f : 1.0f);
        float minCombatFloor = holdingHead ? 5.8f : 7.5f;

        if (singleHitThreat > 0.5f && (effectiveHp <= combinedCombatThreat + combatMargin || effectiveHp <= minCombatFloor)) {
            markThreat(now);
            boolean urgent = effectiveHp <= singleHitThreat + 2.5f;
            boolean immediate = effectiveHp <= singleHitThreat + 1.0f;
            return new Decision(true, urgent, immediate, false, "combat-lethal");
        }

        if (burstDps >= 5.0f && effectiveHp <= burstDps + 4.2f) {
            markThreat(now);
            return new Decision(true, true, effectiveHp <= burstDps + 1.5f, false, "dps-burst");
        }

        if (safeSinceMs == 0L) {
            safeSinceMs = now;
        }

        boolean lockedByTimers = now < returnLockUntilMs || now < crystalCombatUntilMs || now < burstCrystalUntilMs;
        boolean safeHoldPassed = (now - safeSinceMs) >= 850L;
        boolean hpStableForReturn = effectiveHp > Math.max(minCombatFloor + 3.0f, combinedCombatThreat + combatMargin + 3.0f)
                && health > 8.0f;

        boolean allowReturn = !lockedByTimers && safeHoldPassed && hpStableForReturn
                && activeCrystals == 0 && anchorDmg < 1.0f && bedDmg < 1.0f && !enemyCrystalIntent;

        return new Decision(false, false, false, allowReturn, "safe");
    }

    private void markThreat(long now) {
        safeSinceMs = 0L;
        returnLockUntilMs = Math.max(returnLockUntilMs, now + 850L);
    }

    private void recordCrystalPulse(long now) {
        crystalEventTimes.addLast(now);
        pruneCrystalPulses(now);
        if (crystalEventTimes.size() >= 2) {
            burstCrystalUntilMs = Math.max(burstCrystalUntilMs, now + 4200L);
        }
    }

    private void pruneCrystalPulses(long now) {
        while (!crystalEventTimes.isEmpty() && now - crystalEventTimes.peekFirst() > 1400L) {
            crystalEventTimes.removeFirst();
        }
    }

    private void pruneDamage(long now) {
        while (!recentDamage.isEmpty() && now - recentDamage.peekFirst().timeMs() > 900L) {
            recentDamage.removeFirst();
        }
    }

    private float sumRecentDamage() {
        float sum = 0f;
        for (DamageSample s : recentDamage) {
            sum += s.amount();
        }
        return sum;
    }

    private int getPingMs() {
        if (mc.getNetworkHandler() == null || mc.player == null) return 0;
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 0 : Math.max(0, entry.getLatency());
    }

    private float worstExplosionDamage(Vec3d source, Box currBox, Box predBox, BlockPos ignored,
                                       float power, boolean ignoreDestructibleTerrain) {
        float d1 = CrystalDamage.damage(source, mc.player, currBox, ignored, null, power, null, ignoreDestructibleTerrain);
        float d2 = CrystalDamage.damage(source, mc.player, predBox, ignored, null, power, null, ignoreDestructibleTerrain);
        return Math.max(d1, d2);
    }

    private float calcAnchorDamage(BlockPos pos, Box box) {
        return CrystalDamage.damage(pos.toCenterPos(), mc.player, box, pos, null, 5.0f, null, true);
    }

    private float scanPotentialCrystalThreat(Box currBox, Box predBox, long now) {
        float worst = 0f;
        if (hotObsidianPos != null && now < hotObsidianUntilMs) {
            BlockState st = mc.world.getBlockState(hotObsidianPos);
            if ((st.isOf(Blocks.OBSIDIAN) || st.isOf(Blocks.BEDROCK)) && canPlaceCrystalOn(hotObsidianPos)) {
                Vec3d cPos = new Vec3d(hotObsidianPos.getX() + 0.5, hotObsidianPos.getY() + 1.0, hotObsidianPos.getZ() + 0.5);
                worst = Math.max(worst, worstExplosionDamage(cPos, currBox, predBox, null, 6.0f, true));
            }
        }

        BlockPos center = mc.player.getBlockPos();
        int raycastBudget = 12;
        for (int x = -4; x <= 4; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -4; z <= 4; z++) {
                    if (x * x + z * z > 20) continue;
                    BlockPos pos = center.add(x, y, z);
                    BlockState state = mc.world.getBlockState(pos);
                    if (!state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK)) continue;
                    if (!canPlaceCrystalOn(pos)) continue;

                    Vec3d cPos = new Vec3d(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                    if (!isReachableByAnyHostile(cPos, 6.2)) continue;

                    float maxPossible = CrystalDamage.maxDamage(cPos, mc.player, currBox, 6.0f);
                    if (maxPossible <= worst || maxPossible < 4.0f) continue;

                    if (raycastBudget-- <= 0) return worst;
                    float dmg = worstExplosionDamage(cPos, currBox, predBox, null, 6.0f, false);
                    if (dmg > worst) worst = dmg;
                }
            }
        }
        return worst;
    }

    private float scanHypotheticalFeetCrystalThreat(Box currBox) {
        float worst = 0f;
        BlockPos feet = mc.player.getBlockPos();
        for (Direction dir : HORIZONTAL_DIRS) {
            BlockPos base = feet.offset(dir).down();
            BlockState baseState = mc.world.getBlockState(base);
            if (!baseState.isReplaceable() && !baseState.isOf(Blocks.OBSIDIAN) && !baseState.isOf(Blocks.BEDROCK)) {
                continue;
            }
            if (!canPlaceCrystalOn(base)) continue;
            Vec3d cPos = new Vec3d(base.getX() + 0.5, base.getY() + 1.0, base.getZ() + 0.5);
            if (!isReachableByAnyHostile(cPos, 5.6)) continue;
            float dmg = CrystalDamage.damage(cPos, mc.player, currBox, null, base, 6.0f, null, false);
            if (dmg > worst) worst = dmg;
        }
        return worst;
    }

    private boolean canPlaceCrystalOn(BlockPos base) {
        BlockPos up = base.up();
        if (!mc.world.getBlockState(up).isAir()) return false;
        Box box = new Box(up.getX(), up.getY(), up.getZ(), up.getX() + 1.0, up.getY() + 2.0, up.getZ() + 1.0);
        return mc.world.getOtherEntities(null, box, e -> e.isAlive() && !(e instanceof EndCrystalEntity)).isEmpty();
    }

    private boolean isReachableByAnyHostile(Vec3d pos, double range) {
        double rangeSq = range * range;
        for (PlayerEntity other : mc.world.getPlayers()) {
            if (other == mc.player || !other.isAlive() || other.isSpectator() || FriendUtils.isFriend(other)) continue;
            if (other.getEyePos().squaredDistanceTo(pos) <= rangeSq) return true;
        }
        return false;
    }

    private boolean hasHostilePlayerWithin(double range) {
        double rangeSq = range * range;
        for (PlayerEntity other : mc.world.getPlayers()) {
            if (other == mc.player || !other.isAlive() || other.isSpectator() || FriendUtils.isFriend(other)) continue;
            if (mc.player.squaredDistanceTo(other) <= rangeSq) return true;
        }
        return false;
    }

    private static boolean isExplosiveIntentItem(Item item) {
        return item == Items.END_CRYSTAL
                || item == Items.OBSIDIAN
                || item == Items.RESPAWN_ANCHOR
                || item == Items.GLOWSTONE
                || item == Items.TNT_MINECART
                || item == Items.WIND_CHARGE
                || item instanceof BedItem;
    }

    private static boolean isChargedCrossbow(ItemStack stack) {
        if (stack == null || !stack.isOf(Items.CROSSBOW)) return false;
        ChargedProjectilesComponent charged = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
        return charged != null && !charged.isEmpty();
    }

    private float estimateIncomingMeleeCrit(PlayerEntity attacker) {
        ItemStack weapon = attacker.getMainHandStack();
        double base = 1.0;

        AttributeModifiersComponent mods = weapon.getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        for (var entry : mods.modifiers()) {
            if (entry.attribute().equals(EntityAttributes.ATTACK_DAMAGE)) {
                base += entry.modifier().value();
            }
        }

        int sharp = 0;
        int density = 0;
        int breach = 0;
        ItemEnchantmentsComponent ench = weapon.getOrDefault(DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
        for (var e : ench.getEnchantments()) {
            if (e.matchesKey(Enchantments.SHARPNESS)) sharp = ench.getLevel(e);
            else if (e.matchesKey(Enchantments.DENSITY)) density = ench.getLevel(e);
            else if (e.matchesKey(Enchantments.BREACH)) breach = ench.getLevel(e);
        }

        double strengthBonus = 0.0;
        if (attacker.hasStatusEffect(StatusEffects.STRENGTH)) {
            strengthBonus = 3.0 * (attacker.getStatusEffect(StatusEffects.STRENGTH).getAmplifier() + 1);
        } else if (base >= 7.0) {
            strengthBonus = 3.0;
        }

        double raw = (base + strengthBonus) * 1.5;
        if (sharp > 0) raw += 0.5 * sharp + 0.5;

        if (weapon.getItem() == Items.MACE) {
            Double fallStart = enemyFallStartY.get(attacker.getId());
            double fall = fallStart != null ? Math.max(0.0, fallStart - attacker.getY()) : 0.0;
            if (fall >= 1.5) {
                double smash;
                if (fall <= 3.0) smash = 4.0 * fall;
                else if (fall <= 8.0) smash = 12.0 + 2.0 * (fall - 3.0);
                else smash = 22.0 + (fall - 8.0);
                raw += smash + density * 0.5 * fall;
            }
        }

        return reducePlayerDamage((float) raw, breach * 0.15f, false);
    }

    private float scanIncomingProjectiles(Box playerBox) {
        float worst = 0f;
        Vec3d myCenter = playerBox.getCenter();
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof PersistentProjectileEntity proj) || !proj.isAlive()) continue;
            if (proj.isOnGround()) continue;
            double dist = proj.getEntityPos().distanceTo(myCenter);
            if (dist > 14.0) continue;
            Vec3d v = proj.getVelocity();
            double speed = v.length();
            if (speed < 0.7) continue;
            Vec3d toMe = myCenter.subtract(proj.getEntityPos()).normalize();
            if (v.normalize().dotProduct(toMe) < 0.82) continue;
            float raw = (float) Math.min(26.0, speed * 5.2 + 5.0);
            float dmg = reducePlayerDamage(raw, 0f, false);
            if (dmg > worst) worst = dmg;
        }
        return worst;
    }

    private float estimateRealFallDamage() {
        if (mc.player.isOnGround() || mc.player.isTouchingWater() || mc.player.isClimbing()
                || mc.player.isGliding() || mc.player.hasStatusEffect(StatusEffects.SLOW_FALLING)) {
            return 0f;
        }
        if (mc.player.getVelocity().y >= -0.15) return 0f;
        float dist = Math.max((float) mc.player.fallDistance, selfFallStartY - (float) mc.player.getY());
        if (dist <= 3.2f) return 0f;
        float raw = dist - 3.0f;
        return reducePlayerDamage(raw, 0f, true);
    }

    private float reducePlayerDamage(float raw, float armorBypass, boolean isFall) {
        if (raw <= 0f || mc.player == null) return 0f;
        float dmg = raw;

        if (!isFall) {
            float armor = (float) mc.player.getArmor() * Math.max(0f, 1f - armorBypass);
            float toughness = (float) mc.player.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
            dmg = DamageUtil.getDamageLeft(mc.player, dmg, mc.world.getDamageSources().generic(), armor, toughness);
        }

        if (mc.player.hasStatusEffect(StatusEffects.RESISTANCE)) {
            int amp = mc.player.getStatusEffect(StatusEffects.RESISTANCE).getAmplifier() + 1;
            dmg *= Math.max(0f, 1f - amp * 0.2f);
        }

        int epf = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = mc.player.getEquippedStack(slot);
            if (piece.isEmpty()) continue;
            ItemEnchantmentsComponent ench = piece.getOrDefault(DataComponentTypes.ENCHANTMENTS, ItemEnchantmentsComponent.DEFAULT);
            for (var e : ench.getEnchantments()) {
                if (e.matchesKey(Enchantments.PROTECTION)) epf += ench.getLevel(e);
                else if (isFall && e.matchesKey(Enchantments.FEATHER_FALLING)) epf += 3 * ench.getLevel(e);
            }
        }
        dmg *= 1f - Math.min(20, epf) / 25f;
        return Math.max(0f, dmg);
    }

    private boolean hasFragileOrMissingArmor() {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = mc.player.getEquippedStack(slot);
            if (piece.isEmpty()) return true;
            if (piece.isDamageable() && piece.getMaxDamage() - piece.getDamage() <= Math.max(12, (int) (piece.getMaxDamage() * 0.12f))) {
                return true;
            }
        }
        return false;
    }

    private boolean isHeadingIntoWall(Vec3d vel) {
        if (vel.lengthSquared() < 0.01) return false;
        Vec3d start = mc.player.getEyePos();
        Vec3d end = start.add(vel.normalize().multiply(3.2));
        var hit = mc.world.raycast(new net.minecraft.world.RaycastContext(
                start, end,
                net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                net.minecraft.world.RaycastContext.FluidHandling.NONE,
                mc.player
        ));
        return hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK;
    }

    private void trackSelfFall() {
        boolean falling = mc.player.getVelocity().y < -0.1
                && !mc.player.isOnGround()
                && !mc.player.isClimbing()
                && !mc.player.isTouchingWater()
                && !mc.player.isGliding();
        if (falling && !selfWasFalling) {
            selfFallStartY = (float) mc.player.getY();
        }
        if (mc.player.isOnGround() || mc.player.isTouchingWater() || mc.player.isClimbing() || mc.player.isGliding()) {
            selfFallStartY = (float) mc.player.getY();
        }
        selfWasFalling = falling;
    }

    private void trackEnemyFall(PlayerEntity player) {
        int id = player.getId();
        double y = player.getY();
        Double lastY = enemyLastY.get(id);
        boolean down = lastY != null && y < lastY - 0.01;
        boolean safe = player.isOnGround() || player.isTouchingWater() || player.isClimbing();
        if (down && !safe && !player.isGliding()) {
            enemyFallStartY.putIfAbsent(id, lastY);
        } else if (safe) {
            enemyFallStartY.remove(id);
        } else if (lastY != null && y > lastY + 0.02) {
            Double prevStart = enemyFallStartY.get(id);
            if (prevStart == null || y > prevStart) {
                enemyFallStartY.put(id, y);
            }
        }
        enemyLastY.put(id, y);
    }

    private boolean isFallingOneshotThreat(PlayerEntity player, boolean windChargeAlert) {
        if (player.isGliding()) return false;
        Vec3d myPos = mc.player.getEntityPos();
        double dx = player.getX() - myPos.x;
        double dz = player.getZ() - myPos.z;
        double hDist = Math.hypot(dx, dz);
        if (hDist > 7.5 || player.getY() < myPos.y - 0.5 || player.getY() > myPos.y + 55.0) return false;
        Double start = enemyFallStartY.get(player.getId());
        double fall = start != null ? Math.max(0.0, start - player.getY()) : player.fallDistance;
        double velY = player.getY() - player.lastY;
        boolean holdingMace = player.getMainHandStack().getItem() == Items.MACE
                || player.getOffHandStack().getItem() == Items.MACE;
        return isSilentMaceFallThreat(hDist, fall, velY, holdingMace, windChargeAlert);
    }

    private boolean isElytraDiveThreat(PlayerEntity player, double distance) {
        if (!player.isGliding() || distance > 22.0) return false;
        Vec3d vel = player.getVelocity();
        double speed = vel.length();
        if (speed < 0.75) return false;
        Vec3d toMe = mc.player.getEntityPos().subtract(player.getEntityPos()).normalize();
        if (vel.normalize().dotProduct(toMe) <= 0.25) return false;
        double t = distance / speed;
        if (t < 2.8) return true;
        Vec3d pred = player.getEntityPos().add(vel.multiply(t));
        return pred.distanceTo(mc.player.getEntityPos()) < 6.5;
    }
}
