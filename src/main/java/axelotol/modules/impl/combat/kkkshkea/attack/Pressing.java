package axelotol.modules.impl.combat.kkkshkea.attack;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.MathHelper;
import axelotol.util.IMinecraft;
import axelotol.util.tps.TPSCalculate;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class Pressing implements IMinecraft {

    private static final float BASE_PARTIAL = 0.5f;

    public static final float VANILLA_CHARGE = 0.9f;
    public static final float CRIT_CHARGE_FLOOR = 0.915f;
    public static final float FULL_CHARGE_FLOOR = 0.945f;

    long lastClickTime = System.currentTimeMillis();
    float cooldownFloorCached = -1f;
    int clickSerial = 0;
    float requiredProgress = -1f;
    boolean tpsSyncEnabled = false;
    boolean critMode = false;
    String speedMode = "Адаптивная";

    float smoothTps = 1.0f;
    int steadyTpsTicks = 0;

    public void setRequiredProgress(float required) {
        this.requiredProgress = required;
    }

    public void clearRequiredProgress() {
        this.requiredProgress = -1f;
    }

    public float trueProgress() {
        return mc.player == null ? 0f : mc.player.getAttackCooldownProgress(0f);
    }

    public float humanizationSlack() {
        if (critMode) return 0f;
        if (cooldownFloorCached < 0f) {
            cooldownFloorCached = AttackRandomization.cooldownFloor();
        }
        return MathHelper.clamp(VANILLA_CHARGE - cooldownFloorCached, 0f, 0.03f);
    }

    public void setTpsSyncEnabled(boolean enabled) {
        this.tpsSyncEnabled = enabled;
    }

    public void setSpeedMode(String mode) {
        this.speedMode = mode;
    }

    public void setCritMode(boolean enabled) {
        this.critMode = enabled;
    }

    public boolean isCritMode() {
        return critMode;
    }

    private float clampToCritFloor(float floor) {
        return critMode ? Math.max(floor, CRIT_CHARGE_FLOOR) : floor;
    }

    public boolean isFullyCharged() {
        return mc.player != null && attackProgress() > VANILLA_CHARGE;
    }

    public float tpsRatio() {
        if (!tpsSyncEnabled)
            return 1.0f;
        TPSCalculate tps = TPSCalculate.getInstance();
        if (tps == null)
            return smoothTps;

        float ratio = tps.getTickRatio();
        if (Math.abs(ratio - smoothTps) < 0.02f) {
            steadyTpsTicks = Math.min(20, steadyTpsTicks + 1);
        } else {
            steadyTpsTicks = 0;
        }

        float weight = steadyTpsTicks > 10 ? 0.9f : 0.6f;
        smoothTps = smoothTps * weight + ratio * (1f - weight);
        return smoothTps;
    }

    public boolean isServerTickStable() {
        if (!tpsSyncEnabled)
            return true;
        TPSCalculate tps = TPSCalculate.getInstance();
        return tps == null || !tps.isLagSpike();
    }

    public boolean isServerChargeReady(float requiredProgress) {
        if (mc.player == null)
            return false;

        float ratio = tpsRatio();
        if (ratio <= 1.02f)
            return true;

        float cooldownTicks = cooldownTicksOf(mc.player.getMainHandStack());
        float requiredMs = cooldownTicks * MathHelper.clamp(requiredProgress, 0f, 1f) * 50f * ratio;
        return lastClickPassed() >= requiredMs;
    }

    public boolean isCooldownComplete(int ticks) {
        if (mc.player == null)
            return false;

        float adjustedTicks = ticks * tpsRatio();
        float progress = mc.player.getAttackCooldownProgress(BASE_PARTIAL + adjustedTicks);
        float floor;
        if (requiredProgress >= 0f) {
            floor = clampToCritFloor(requiredProgress);
        } else {
            if (cooldownFloorCached < 0f) {
                cooldownFloorCached = AttackRandomization.cooldownFloor();
            }
            floor = clampToCritFloor(ticks == 0 ? resolveInstantFloor() : cooldownFloorCached);
        }

        if (progress < floor) {
            return false;
        }

        return ticks > 0 || isServerChargeReady(floor);
    }

    private float resolveInstantFloor() {
        return clampToCritFloor(switch (speedMode) {
            case "Полный урон" -> FULL_CHARGE_FLOOR;
            case "Стандартная" -> 0.912f;
            case "Ускоренная" -> 0.885f;
            default -> 0.905f;
        });
    }

    public boolean isShieldBreakReady() {
        if (mc.player == null) {
            return false;
        }
        float threshold = switch (speedMode) {
            case "Стандартная" -> 0.25f;
            case "Ускоренная" -> 0.10f;
            case "Адаптивная" -> 0.15f;
            default -> 0.20f;
        };
        return mc.player.getAttackCooldownProgress(BASE_PARTIAL) >= threshold && lastClickPassed() >= 25 * tpsRatio();
    }

    public boolean isShieldBreakReady(ItemStack axeStack) {
        if (mc.player == null) {
            return false;
        }
        if (axeStack == null || axeStack.isEmpty()) {
            return isShieldBreakReady();
        }
        float threshold = switch (speedMode) {
            case "Стандартная" -> 0.25f;
            case "Ускоренная" -> 0.10f;
            case "Адаптивная" -> 0.15f;
            default -> 0.20f;
        };
        return chargeRatioFor(axeStack) >= threshold && lastClickPassed() >= 25 * tpsRatio();
    }

    public float progressCeilingFor(ItemStack stack) {
        if (mc.player == null) {
            return 1f;
        }
        if (stack == null || stack.isEmpty() || stack == mc.player.getMainHandStack()) {
            return 1f;
        }
        float heldTicks = cooldownTicksOf(mc.player.getMainHandStack());
        float targetTicks = cooldownTicksOf(stack);
        if (targetTicks <= 0f) {
            return 1f;
        }
        return Math.min(1f, (heldTicks + BASE_PARTIAL) / targetTicks);
    }

    public float chargeRatioFor(ItemStack stack) {
        float ceiling = progressCeilingFor(stack);
        if (ceiling <= 0f) {
            return 0f;
        }
        return Math.min(1f, progressFor(stack) / ceiling);
    }

    public float attackSpeedOf(ItemStack stack) {
        float base = 4.0f;
        if (mc.player != null) {
            float current = (float) mc.player.getAttributeValue(EntityAttributes.ATTACK_SPEED);
            base = current - itemAttackSpeedBonus(mc.player.getMainHandStack());
        }
        return Math.max(0.1f, base + itemAttackSpeedBonus(stack));
    }

    private float itemAttackSpeedBonus(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0f;
        }
        AttributeModifiersComponent modifiers = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (modifiers == null) {
            return 0f;
        }
        float bonus = 0f;
        for (AttributeModifiersComponent.Entry entry : modifiers.modifiers()) {
            if (!entry.attribute().matches(EntityAttributes.ATTACK_SPEED)) {
                continue;
            }
            AttributeModifierSlot slot = entry.slot();
            if (slot != AttributeModifierSlot.ANY && slot != AttributeModifierSlot.HAND
                    && slot != AttributeModifierSlot.MAINHAND) {
                continue;
            }
            if (entry.modifier().operation() == EntityAttributeModifier.Operation.ADD_VALUE) {
                bonus += (float) entry.modifier().value();
            }
        }
        return bonus;
    }

    public float cooldownTicksOf(ItemStack stack) {
        return Math.max(1f, 20f / attackSpeedOf(stack));
    }

    public float ticksSinceAttack() {
        float byTime = lastClickPassed() / 50f;
        if (mc.player == null) {
            return byTime;
        }
        float held = mc.player.getAttackCooldownProgress(0) * cooldownTicksOf(mc.player.getMainHandStack());
        return Math.max(byTime, held);
    }

    public float progressFor(ItemStack stack) {
        if (mc.player == null) return 0f;
        if (stack == null || stack.isEmpty() || stack == mc.player.getMainHandStack()) {
            return mc.player.getAttackCooldownProgress(BASE_PARTIAL);
        }
        float heldTicks = mc.player.getAttackCooldownProgress(0) * cooldownTicksOf(mc.player.getMainHandStack());
        float targetTicks = cooldownTicksOf(stack);
        return Math.min(1.0f, (heldTicks + BASE_PARTIAL) / targetTicks);
    }

    public float attackProgress() {
        if (mc.player == null) return 0f;
        return mc.player.getAttackCooldownProgress(BASE_PARTIAL);
    }

    public boolean isMaceFastAttack() {
        if (mc.player == null) return false;
        float threshold = switch (speedMode) {
            case "Стандартная" -> 0.78f;
            case "Ускоренная" -> 0.70f;
            case "Адаптивная" -> 0.73f;
            default -> 0.75f;
        };
        return attackProgress() >= threshold;
    }

    public boolean isMaceSmashCooldownReady(float minProgress) {
        if (!isHoldingMace() || mc.player == null)
            return false;
        return attackProgress() >= minProgress;
    }

    public long lastClickPassed() {
        return System.currentTimeMillis() - lastClickTime;
    }

    public void markAttack() {
        recalculate();
    }

    public boolean isAttackProgressAtLeast(float threshold, int ticks) {
        if (mc.player == null)
            return false;
        float adjustedTicks = ticks * tpsRatio();
        return mc.player.getAttackCooldownProgress(BASE_PARTIAL + adjustedTicks) >= threshold;
    }

    public void recalculate() {
        lastClickTime = System.currentTimeMillis();
        cooldownFloorCached = -1f;
        clickSerial++;
    }

    public int clickSerial() {
        return clickSerial;
    }

    public void invalidateFloor() {
        cooldownFloorCached = -1f;
    }

    public boolean isHoldingMace() {
        if (mc.player == null)
            return false;
        return mc.player.getMainHandStack().isOf(Items.MACE);
    }

    public boolean isWeapon() {
        if (mc.player == null)
            return false;
        ItemStack mainHand = mc.player.getMainHandStack();
        if (mainHand.isEmpty())
            return false;
        String itemName = mainHand.getItem().getTranslationKey().toLowerCase();
        return itemName.contains("sword") || itemName.contains("axe") || itemName.contains("trident");
    }

    public boolean isHoldingAxe() {
        if (mc.player == null)
            return false;
        return mc.player.getMainHandStack().getItem() instanceof AxeItem;
    }

    public int findAxeInHotbar() {
        return findBestAxeInHotbar();
    }

    public int findBestAxeInHotbar() {
        if (mc.player == null) {
            return -1;
        }
        int bestSlot = -1;
        float bestScore = -1f;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty() || !(stack.getItem() instanceof AxeItem)) {
                continue;
            }
            float score = axeMaterialScore(stack);
            if (score > bestScore) {
                bestScore = score;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private float axeMaterialScore(ItemStack stack) {
        String path = Registries.ITEM.getId(stack.getItem()).getPath();
        float material = switch (path) {
            case "netherite_axe" -> 6f;
            case "diamond_axe" -> 5f;
            case "iron_axe" -> 4f;
            case "stone_axe" -> 3f;
            case "golden_axe" -> 2f;
            case "wooden_axe" -> 1f;
            default -> 0.5f;
        };
        return material + stack.getDamage() * -0.0001f;
    }

    public int findMaceInHotbar() {
        if (mc.player == null)
            return -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.isOf(Items.MACE)) {
                return i;
            }
        }
        return -1;
    }

    public boolean isMaceSmashSpamReady() {
        return lastClickPassed() >= 38 * tpsRatio();
    }
}