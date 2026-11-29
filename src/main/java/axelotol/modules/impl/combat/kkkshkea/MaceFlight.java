package axelotol.modules.impl.combat.kkkshkea;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import axelotol.modules.impl.combat.CombatLock;
import axelotol.modules.impl.combat.kkkkk;
import axelotol.util.IMinecraft;
import axelotol.util.inventory.InventoryUtils;

public final class MaceFlight implements IMinecraft {
    private final Drop drop = new Drop();
    private final kkkkk aura;
    private ClientWorld world;

    public MaceFlight(kkkkk aura) {
        this.aura = aura;
    }

    public void tick(LivingEntity target, boolean enabled, float range) {
        if (mc.player == null || mc.world == null || mc.world != world) {
            reset();
            world = mc.world;
            return;
        }
        boolean descent = drop.observe(mc.player.age, mc.player.getY(), mc.player.getVelocity().y);
        if (!enabled || !descent || !mc.player.isAlive() || mc.player.isOnGround() || mc.player.hasVehicle()
                || mc.player.isTouchingWater() || mc.player.isInLava() || mc.player.getAbilities().flying) return;
        if (!mc.player.getEquippedStack(EquipmentSlot.CHEST).contains(DataComponentTypes.GLIDER)) return;
        if (target == null || !target.isAlive() || target.isRemoved() || mc.player.distanceTo(target) > range
                || target.getY() > mc.player.getY() + 0.5) return;
        if (mc.interactionManager == null || mc.currentScreen != null
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty()) return;
        if (CombatLock.isUtilityBusy() || CombatLock.isTotemDanger() || CombatLock.isInteractionBlocked()
                || CombatLock.isEating() || CombatLock.hasPendingSlotRestore()) return;
        if (InventoryUtils.findItemInHotbar(Items.MACE) < 0) return;
        var chest = mc.player.playerScreenHandler.getSlot(6);
        if (!chest.canTakeItems(mc.player)) return;
        for (int slot = 0; slot < 36; slot++) {
            var stack = mc.player.getInventory().getStack(slot);
            var equip = stack.get(DataComponentTypes.EQUIPPABLE);
            if (equip == null || equip.slot() != EquipmentSlot.CHEST || stack.contains(DataComponentTypes.GLIDER)
                    || !chest.canInsert(stack)) continue;
            if (!CombatLock.tryLockAction(aura)) return;
            drop.attempt(mc.player.age);
            InventoryUtils.swap(InventoryUtils.wrapSlot(slot), 6);
            if (chest.hasStack() && !chest.getStack().contains(DataComponentTypes.GLIDER)) {
                drop.equipped();
                mc.player.stopGliding();
            }
            return;
        }
    }

    public boolean pending() {
        return mc.player != null && drop.pending(mc.player.age, mc.player.isOnGround(),
                mc.player.isGliding(), mc.player.fallDistance);
    }

    public void reset() {
        drop.reset();
        world = null;
    }

    static final class Drop {
        private int lastTick = Integer.MIN_VALUE;
        private int swapTick = Integer.MIN_VALUE;
        private double lastY;
        private boolean equipped;

        boolean observe(int tick, double y, double velocity) {
            boolean descending = lastTick != Integer.MIN_VALUE && tick == lastTick + 1
                    && y < lastY - 0.005 && velocity < -0.01;
            lastTick = tick;
            lastY = y;
            return descending && (swapTick == Integer.MIN_VALUE || tick - swapTick >= 10);
        }

        void attempt(int tick) {
            swapTick = tick;
            equipped = false;
        }

        void equipped() {
            equipped = true;
        }

        boolean pending(int tick, boolean grounded, boolean gliding, double fall) {
            if (swapTick == Integer.MIN_VALUE || tick < swapTick) return false;
            int elapsed = tick - swapTick;
            return elapsed <= 1 || equipped && elapsed < 10 && !grounded && !gliding && fall <= 1.5;
        }

        void reset() {
            lastTick = Integer.MIN_VALUE;
            swapTick = Integer.MIN_VALUE;
            lastY = 0;
            equipped = false;
        }
    }
}
