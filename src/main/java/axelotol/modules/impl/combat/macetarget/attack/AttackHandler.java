package axelotol.modules.impl.combat.macetarget.attack;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.combat.CombatLock;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.string.PlayerInteractionHelper;

@Getter
@Setter
public class AttackHandler {
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private boolean pendingAttack = false;
    private boolean shouldDisableAfterAttack = false;
    private boolean pendingMaceFollowUp = false;
    private int restoreSlot = -1;
    private int lastHitTick = Integer.MIN_VALUE;

    public void tickRestore(boolean silentMode) {
        if (restoreSlot == -1 || mc.player == null) return;
        if (!silentMode) {
            InventoryUtils.selectSlot(restoreSlot);
        }
        PlayerInteractionHelper.silentSlot(restoreSlot);
        restoreSlot = -1;
        CombatLock.clearPendingRestoreSlot();
    }

    public boolean performAttack(LivingEntity target, boolean shieldBreakEnabled, boolean silentMode, float maxReach) {
        if (mc.player == null || mc.interactionManager == null || target == null || !target.isAlive()) return false;
        if (CombatLock.isInteractionBlocked() || CombatLock.isActionLocked()) return false;
        if (mc.player.age == lastHitTick) return false;
        if (!canHitTarget(target, maxReach, silentMode)) return false;

        int baseSlot = CombatLock.baselineSlot();
        int maceSlot = findBestMaceInHotbar();

        if (pendingMaceFollowUp) {
            pendingMaceFollowUp = false;
            if (maceSlot != -1) {
                executeSingleHit(target, maceSlot, baseSlot, silentMode);
                return true;
            }
        }

        if (shieldBreakEnabled && isBlockingAtPlayer(target)) {
            int axeSlot = findBestAxeInHotbar();
            if (axeSlot != -1) {
                executeSingleHit(target, axeSlot, baseSlot, silentMode);
                if (maceSlot != -1) {
                    pendingMaceFollowUp = true;
                }
                return !pendingMaceFollowUp;
            }
        }

        int attackSlot = maceSlot != -1 ? maceSlot : baseSlot;
        executeSingleHit(target, attackSlot, baseSlot, silentMode);
        return true;
    }

    private boolean isBlockingAtPlayer(LivingEntity target) {
        if (!target.isBlocking() && !(target.isUsingItem() && target.getActiveItem().isOf(Items.SHIELD))) {
            return false;
        }
        Vec3d toPlayer = mc.player.getEntityPos().subtract(target.getEntityPos());
        Vec3d horiz = new Vec3d(toPlayer.x, 0.0, toPlayer.z);
        if (horiz.lengthSquared() < 1.0E-4) return true;
        Vec3d facing = target.getRotationVector(0.0f, target.getHeadYaw());
        double dot = MathHelper.clamp(horiz.normalize().dotProduct(facing), -1.0, 1.0);
        return Math.acos(dot) <= Math.toRadians(95.0);
    }

    private void executeSingleHit(LivingEntity target, int slot, int baseSlot, boolean silentMode) {
        boolean swapped = slot >= 0 && slot != baseSlot;
        if (swapped) {
            if (!silentMode) {
                InventoryUtils.selectSlot(slot);
                restoreSlot = baseSlot;
                CombatLock.setPendingRestoreSlot(baseSlot);
            }
            PlayerInteractionHelper.silentSlot(slot);
        }

        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);
        lastHitTick = mc.player.age;
        CombatLock.lockMeleeAttack();

        if (swapped && silentMode) {
            PlayerInteractionHelper.silentSlot(baseSlot);
        }
    }

    private boolean canHitTarget(LivingEntity target, float maxReach, boolean silentMode) {
        Vec3d eye = mc.player.getEyePos();
        Box box = target.getBoundingBox().expand(0.14);
        double dx = Math.max(0.0, Math.max(box.minX - eye.x, eye.x - box.maxX));
        double dy = Math.max(0.0, Math.max(box.minY - eye.y, eye.y - box.maxY));
        double dz = Math.max(0.0, Math.max(box.minZ - eye.z, eye.z - box.maxZ));
        if (dx * dx + dy * dy + dz * dz > (maxReach + 0.4) * (maxReach + 0.4)) return false;

        if (silentMode) return true;
        Angle server = AngleConnection.INSTANCE.getServerAngle();
        Angle current = AngleConnection.INSTANCE.getCurrentAngle();
        if (server != null && (box.contains(eye) || box.raycast(eye, eye.add(server.toVector().multiply(maxReach + 0.6))).isPresent())) {
            return true;
        }
        return current != null && (box.contains(eye) || box.raycast(eye, eye.add(current.toVector().multiply(maxReach + 0.6))).isPresent());
    }

    private int findBestMaceInHotbar() {
        if (mc.player == null) return -1;
        int bestSlot = -1;
        float bestScore = -1.0f;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isOf(Items.MACE)) continue;
            float score = 10.0f
                    + enchantLevel(stack, Enchantments.DENSITY) * 3.5f
                    + enchantLevel(stack, Enchantments.BREACH) * 2.5f
                    + enchantLevel(stack, Enchantments.WIND_BURST) * 4.5f;
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private int findBestAxeInHotbar() {
        if (mc.player == null) return -1;
        int bestSlot = -1;
        double bestDmg = -1.0;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || !(stack.getItem() instanceof AxeItem)) continue;
            double dmg = baseAttackDamage(stack);
            if (dmg > bestDmg) {
                bestDmg = dmg;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private static double baseAttackDamage(ItemStack stack) {
        AttributeModifiersComponent modifiers = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (modifiers == null) return 1.0;
        double sum = 1.0;
        for (AttributeModifiersComponent.Entry entry : modifiers.modifiers()) {
            if (!entry.attribute().matches(EntityAttributes.ATTACK_DAMAGE)) continue;
            AttributeModifierSlot slot = entry.slot();
            if (slot != AttributeModifierSlot.ANY && slot != AttributeModifierSlot.HAND && slot != AttributeModifierSlot.MAINHAND) {
                continue;
            }
            if (entry.modifier().operation() == EntityAttributeModifier.Operation.ADD_VALUE) {
                sum += entry.modifier().value();
            }
        }
        return sum;
    }

    private static int enchantLevel(ItemStack stack, RegistryKey<Enchantment> key) {
        ItemEnchantmentsComponent enchants = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (enchants == null || enchants.isEmpty()) return 0;
        for (RegistryEntry<Enchantment> entry : enchants.getEnchantments()) {
            if (entry.matchesKey(key)) return enchants.getLevel(entry);
        }
        return 0;
    }

    public void reset() {
        pendingAttack = false;
        shouldDisableAfterAttack = false;
        pendingMaceFollowUp = false;
        restoreSlot = -1;
        lastHitTick = Integer.MIN_VALUE;
    }
}
