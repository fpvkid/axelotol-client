package axelotol.util.player;

import net.minecraft.item.Item;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import axelotol.util.IMinecraft;
import axelotol.util.inventory.InventoryUtils;
import axelotol.util.string.PlayerInteractionHelper;

public final class ThrowItem implements IMinecraft {
    private ThrowItem() {}

    public static boolean ready(Item item, boolean inventory) {
        if (mc.player == null || mc.interactionManager == null || mc.currentScreen != null) return false;
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty() || mc.player.isUsingItem()) return false;
        var stack = mc.player.getOffHandStack();
        if (!stack.isOf(item)) {
            int slot = find(item, inventory);
            if (slot < 0) return false;
            stack = mc.player.getInventory().getStack(slot);
        }
        return !mc.player.getItemCooldownManager().isCoolingDown(stack);
    }

    public static boolean use(Item item, Angle angle, boolean inventory) {
        if (!ready(item, inventory)) return false;
        if (mc.player.getOffHandStack().isOf(item)) {
            PlayerInteractionHelper.interactItem(Hand.OFF_HAND, angle);
            mc.player.swingHand(Hand.OFF_HAND);
            return true;
        }
        int slot = find(item, inventory);
        int savedSlot = mc.player.getInventory().getSelectedSlot();
        if (slot >= 9) InventoryUtils.click(slot, savedSlot, SlotActionType.SWAP);
        int handSlot = slot < 9 ? slot : savedSlot;
        InventoryUtils.selectSlot(handSlot);
        PlayerInteractionHelper.silentSlot(handSlot);
        PlayerInteractionHelper.interactItem(Hand.MAIN_HAND, angle);
        mc.player.swingHand(Hand.MAIN_HAND);
        if (slot >= 9) InventoryUtils.click(slot, savedSlot, SlotActionType.SWAP);
        InventoryUtils.selectSlot(savedSlot);
        PlayerInteractionHelper.silentSlot(savedSlot);
        return true;
    }

    private static int find(Item item, boolean inventory) {
        int slot = InventoryUtils.findItemInHotbar(item);
        return slot < 0 && inventory ? InventoryUtils.findItemInInventory(item) : slot;
    }
}
