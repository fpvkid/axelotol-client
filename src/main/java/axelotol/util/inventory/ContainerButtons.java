package axelotol.util.inventory;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import axelotol.modules.impl.misc.ContainerButtonsModule;
import axelotol.util.Instance;

import java.util.ArrayList;
import java.util.List;

public final class ContainerButtons {

    private ContainerButtons() {
    }

    public static void takeAll(MinecraftClient mc) {
        performAction(mc, ActionType.TAKE_ALL);
    }

    public static void dropAll(MinecraftClient mc) {
        performAction(mc, ActionType.DROP_ALL);
    }

    public static void storeAll(MinecraftClient mc) {
        performAction(mc, ActionType.STORE_ALL);
    }

    private enum ActionType { TAKE_ALL, DROP_ALL, STORE_ALL }

    private static void performAction(MinecraftClient mc, ActionType type) {
        ClientPlayerEntity player = mc.player;
        if (player == null || player.currentScreenHandler == null) return;

        ContainerButtonsModule module = Instance.get(ContainerButtonsModule.class);
        boolean legit = module != null && module.isState() && module.getActionMode().isSelected("Легит");
        int delay = module != null ? (int) module.getLegitDelay().getValue() : 50;
        List<Slot> actionable = filterSlots(snapshotSlots(player), player, type);
        if (actionable.isEmpty()) return;

        if (!legit) {
            for (Slot slot : actionable) {
                clickSlot(mc, player, slot, type);
            }
        } else {
            new Thread(() -> {
                for (int i = 0; i < actionable.size(); i++) {
                    if (player.currentScreenHandler == null) break;
                    clickSlot(mc, player, actionable.get(i), type);
                    if (i < actionable.size() - 1) {
                        try {
                            Thread.sleep(delay);
                        } catch (InterruptedException ignored) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                    }
                }
            }, "ContainerButtons-Legit").start();
        }
    }

    private static List<Slot> filterSlots(List<Slot> all, ClientPlayerEntity player, ActionType type) {
        List<Slot> result = new ArrayList<>();
        for (Slot slot : all) {
            if (!slot.hasStack()) continue;
            switch (type) {
                case TAKE_ALL, DROP_ALL -> {
                    if (slot.inventory != player.getInventory()) result.add(slot);
                }
                case STORE_ALL -> {
                    if (slot.inventory == player.getInventory()) result.add(slot);
                }
            }
        }
        return result;
    }

    private static void clickSlot(MinecraftClient mc, ClientPlayerEntity player, Slot slot, ActionType type) {
        switch (type) {
            case TAKE_ALL -> mc.interactionManager.clickSlot(
                    player.currentScreenHandler.syncId, slot.id, 0, SlotActionType.QUICK_MOVE, player);
            case DROP_ALL -> mc.interactionManager.clickSlot(
                    player.currentScreenHandler.syncId, slot.id, 1, SlotActionType.THROW, player);
            case STORE_ALL -> mc.interactionManager.clickSlot(
                    player.currentScreenHandler.syncId, slot.id, 0, SlotActionType.QUICK_MOVE, player);
        }
    }

    private static List<Slot> snapshotSlots(ClientPlayerEntity player) {
        return new ArrayList<>(player.currentScreenHandler.slots);
    }
}
