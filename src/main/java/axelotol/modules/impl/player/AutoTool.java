package axelotol.modules.impl.player;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.BlockPos;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.BlockBreakingEvent;
import axelotol.events.impl.TickEvent;
import axelotol.modules.impl.combat.CombatLock;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.string.PlayerInteractionHelper;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "AutoTool", category = ModuleCategory.PLAYER, description = "Автоматически выбирает подходящий инструмент")
public class AutoTool extends ModuleStructure {
    final BooleanSetting silentSwap = new BooleanSetting("Скрытая смена", "Не менять выбранный слот на экране")
            .setValue(false);
    final BooleanSetting fromInventory = new BooleanSetting("С инвентаря", "Искать и свапать инструмент из инвентаря")
            .setValue(true);
    final BooleanSetting protectDurability = new BooleanSetting("Беречь инструмент", "Не выбирать почти сломанные инструменты")
            .setValue(true);
    final SliderSettings minimumDurability = new SliderSettings("Мин. прочность", "Минимальный остаток прочности инструмента в процентах")
            .range(1, 40).setValue(8)
            .visible(protectDurability::isValue);
    final SliderSettings restoreDelay = new SliderSettings("Возврат слота", "Задержка возврата исходного предмета после добычи")
            .range(50, 500).setValue(140);

    long lastBreakingTime;
    BlockPos breakingPos;
    int originalSlot = -1;
    int toolHotbarSlot = -1;
    int invSlot = -1;
    boolean active;

    public AutoTool() {
        settings(silentSwap, fromInventory, protectDurability, minimumDurability, restoreDelay);
    }

    public boolean holdsSilentSlot() {
        return isState() && active && silentSwap.isValue() && invSlot == -1 && toolHotbarSlot >= 0;
    }

    @Override
    public void activate() {
        clearState();
    }

    @Override
    public void deactivate() {
        if (active) {
            if (mc.interactionManager != null && mc.interactionManager.isBreakingBlock()) {
                mc.interactionManager.cancelBlockBreaking();
            }
            restoreOriginalSlot();
            clearState();
        }
    }

    @EventHandler
    public void onBlockBreaking(BlockBreakingEvent event) {
        if (axelotol.modules.impl.combat.CombatLock.isAutomatedMining()) return;
        if (mc.player == null || mc.world == null || mc.player.isCreative() || InventoryUtils.isScreenOpen()) return;
        BlockPos pos = event.blockPos();
        if (pos == null) return;
        BlockState state = mc.world.getBlockState(pos);
        if (state.isAir()) return;

        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        if (active) {
            int currentExpected = invSlot != -1 ? originalSlot : (silentSwap.isValue() ? originalSlot : toolHotbarSlot);
            if (selectedSlot != currentExpected) {
                if (mc.interactionManager != null && mc.interactionManager.isBreakingBlock()) {
                    mc.interactionManager.cancelBlockBreaking();
                }
                restoreOriginalSlot();
                clearState();
                return;
            }
            int heldSlot = invSlot != -1 ? originalSlot : toolHotbarSlot;
            ItemStack heldStack = mc.player.getInventory().getStack(heldSlot);
            if (hasEnoughDurability(heldStack) && score(heldStack, state) > 1.001) {
                breakingPos = pos.toImmutable();
                lastBreakingTime = System.currentTimeMillis();
                return;
            }
            if (mc.interactionManager != null && mc.interactionManager.isBreakingBlock()) {
                breakingPos = pos.toImmutable();
                lastBreakingTime = System.currentTimeMillis();
                return;
            }
        }

        int bestSlot = findBestTool(state);
        if (bestSlot == -1) {
            if (active && mc.interactionManager != null && !mc.interactionManager.isBreakingBlock()) {
                restoreOriginalSlot();
                clearState();
            }
            return;
        }

        if (!active) {
            if (bestSlot == selectedSlot) return;
            originalSlot = selectedSlot;
            active = true;
            equipTool(bestSlot);
        } else if (mc.interactionManager != null && !mc.interactionManager.isBreakingBlock()) {
            int currentTool = invSlot != -1 ? invSlot : toolHotbarSlot;
            if (bestSlot != currentTool) {
                restoreOriginalSlot();
                equipTool(bestSlot);
            }
        }
        breakingPos = pos.toImmutable();
        lastBreakingTime = System.currentTimeMillis();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (axelotol.modules.impl.combat.CombatLock.isAutomatedMining()) return;
        if (!active) return;
        if (mc.player == null || mc.world == null) {
            clearState();
            return;
        }
        if (mc.interactionManager != null && mc.interactionManager.isBreakingBlock()) {
            lastBreakingTime = System.currentTimeMillis();
            return;
        }
        if (mc.options.attackKey.isPressed() && breakingPos != null
                && !mc.world.getBlockState(breakingPos).isAir()
                && !mc.world.getBlockState(breakingPos).isReplaceable()
                && mc.player.getEyePos().distanceTo(breakingPos.toCenterPos()) <= mc.player.getBlockInteractionRange() + 0.5) {
            lastBreakingTime = System.currentTimeMillis();
            return;
        }
        if (InventoryUtils.isScreenOpen()) {
            restoreOriginalSlot();
            clearState();
            return;
        }
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        int currentExpected = invSlot != -1 ? originalSlot : (silentSwap.isValue() ? originalSlot : toolHotbarSlot);
        if (selectedSlot != currentExpected) {
            restoreOriginalSlot();
            clearState();
            return;
        }
        if (System.currentTimeMillis() - lastBreakingTime >= restoreDelay.getInt()) {
            restoreOriginalSlot();
            clearState();
        }
    }

    private int findBestTool(BlockState state) {
        int selected = mc.player.getInventory().getSelectedSlot();
        int best = selected;
        ItemStack selectedStack = mc.player.getInventory().getStack(selected);
        double bestScore = hasEnoughDurability(selectedStack) ? score(selectedStack, state) : 1.0;

        int limit = fromInventory.isValue() ? 36 : 9;
        boolean needDrop = false;
        for (int slot = 0; slot < limit; slot++) {
            if (slot == selected) continue;
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isEmpty() || !hasEnoughDurability(stack)) continue;
            double score = score(stack, state);
            if (score <= bestScore + 0.001) continue;
            if (slot >= 9 && !CombatLock.canSafeInvSwap(slot, selected)) {
                if (CombatLock.isInvStructurallySwappable(slot, selected)) needDrop = true;
                continue;
            }
            best = slot;
            bestScore = score;
        }
        if (needDrop && best < 9) CombatLock.requestSprintDrop(false);
        return bestScore > 1.001 ? best : -1;
    }

    private double score(ItemStack stack, BlockState state) {
        if (stack.isEmpty()) return 1.0;
        double speed = stack.getMiningSpeedMultiplier(state);
        if (speed <= 1.0 && !stack.isSuitableFor(state)) return 1.0;
        int eff = enchantLevel(stack, Enchantments.EFFICIENCY);
        if (speed > 1.0 && eff > 0) {
            speed += eff * eff + 1.0;
        }
        if (state.isOf(Blocks.ENDER_CHEST)) {
            int silk = enchantLevel(stack, Enchantments.SILK_TOUCH);
            if (silk > 0) speed += 500.0;
        }
        if (stack.isSuitableFor(state)) speed += 1000.0;
        if (stack.isDamageable() && stack.getMaxDamage() > 0) {
            speed += (stack.getMaxDamage() - stack.getDamage()) / (double) stack.getMaxDamage() * 0.001;
        }
        return speed;
    }

    private int enchantLevel(ItemStack stack, RegistryKey<Enchantment> key) {
        ItemEnchantmentsComponent enchants = stack.get(DataComponentTypes.ENCHANTMENTS);
        if (enchants == null || enchants.isEmpty()) return 0;
        for (RegistryEntry<Enchantment> entry : enchants.getEnchantments()) {
            if (entry.matchesKey(key)) return enchants.getLevel(entry);
        }
        return 0;
    }

    private boolean hasEnoughDurability(ItemStack stack) {
        if (!protectDurability.isValue() || !stack.isDamageable()) return true;
        int maxDamage = stack.getMaxDamage();
        if (maxDamage <= 0) return true;
        int remaining = maxDamage - stack.getDamage();
        return remaining * 100.0f / maxDamage >= minimumDurability.getValue();
    }

    private void equipTool(int slot) {
        if (slot >= 9) {
            if (swapInventory(slot, originalSlot)) {
                invSlot = slot;
                toolHotbarSlot = originalSlot;
            } else {
                clearState();
            }
        } else {
            invSlot = -1;
            toolHotbarSlot = slot;
            selectTool(slot);
        }
    }

    private boolean swapInventory(int inv, int hotbar) {
        if (mc.player == null || mc.getNetworkHandler() == null || mc.interactionManager == null) return false;
        if (!CombatLock.canSafeInvSwap(inv, hotbar)) return false;
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, inv, hotbar, SlotActionType.SWAP, mc.player);
        return true;
    }

    private void selectTool(int slot) {
        if (silentSwap.isValue()) {
            syncSlot(slot);
        } else {
            mc.player.getInventory().setSelectedSlot(slot);
            syncSlot(slot);
        }
    }

    private void restoreOriginalSlot() {
        if (!active || mc.player == null) return;
        if (invSlot != -1) {
            if (originalSlot >= 0 && originalSlot < 9 && mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
                if (!swapInventory(invSlot, originalSlot)) {
                    CombatLock.deferMiningRestore(originalSlot, originalSlot, invSlot, false);
                }
            }
            invSlot = -1;
        } else if (originalSlot >= 0 && originalSlot < 9) {
            if (!silentSwap.isValue()) {
                mc.player.getInventory().setSelectedSlot(originalSlot);
            }
            syncSlot(originalSlot);
        }
    }

    private void syncSlot(int slot) {
        if (mc.getNetworkHandler() != null && slot >= 0 && slot < 9) {
            PlayerInteractionHelper.silentSlot(slot);
        }
    }

    private void clearState() {
        active = false;
        breakingPos = null;
        originalSlot = -1;
        toolHotbarSlot = -1;
        invSlot = -1;
        lastBreakingTime = 0L;
    }
}
