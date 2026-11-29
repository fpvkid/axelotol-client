package axelotol.util.inventory;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.ScreenHandler;
import axelotol.modules.impl.movement.GuiMove;
import net.minecraft.util.Hand;
import net.minecraft.client.network.PendingUpdateManager;
import axelotol.mixin.ClientWorldAccessor;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

public final class InventoryUtils {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
    };
    private static final int HOTBAR_SIZE = 9;
    private static final int MAIN_INVENTORY_END = 36;
    private static final int FULL_INVENTORY_SIZE = 46;

    private static int savedSlot = -1;

    private InventoryUtils() {}

    public static int findItemInHotbar(Item item) {
        if (mc.player == null) return -1;
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.getItem() == item) {
                return i;
            }
        }
        return -1;
    }

    public static boolean eating() {
        ClientPlayerEntity player = mc.player;
        return player != null && player.isUsingItem() && player.getActiveItem().contains(DataComponentTypes.FOOD);
    }

    public static boolean holdingFood(Item mainHand, Item offHand) {
        ComponentType<FoodComponent> food = DataComponentTypes.FOOD;
        return mainHand.getComponents().contains(food) || offHand.getComponents().contains(food);
    }

    public static int findHotbarItem(Item item) {
        return findItemInHotbar(item);
    }

    public static int findItemInInventory(Item item) {
        if (mc.player == null) return -1;
        for (int i = HOTBAR_SIZE; i < MAIN_INVENTORY_END; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.getItem() == item) {
                return i;
            }
        }
        return -1;
    }

    public static int findItemAnywhere(Item item) {
        int hotbar = findItemInHotbar(item);
        if (hotbar != -1) return hotbar;
        return findItemInInventory(item);
    }

    public static InventoryResult find(Item item) {
        return find(stack -> stack.getItem() == item);
    }

    public static InventoryResult find(Item... items) {
        return find(Arrays.asList(items));
    }

    public static InventoryResult find(List<Item> items) {
        return find(stack -> items.contains(stack.getItem()));
    }

    public static boolean hasElytra() {
        if (mc.player == null) return false;
        return mc.player.getEquippedStack(EquipmentSlot.CHEST).get(DataComponentTypes.GLIDER) != null;
    }

    public static int findElytraSlot() {
        return findRawSlotByItem(Items.ELYTRA);
    }

    public static int findChestArmorSlot() {
        if (mc.player == null) return -1;
        for (int i = 0; i < FULL_INVENTORY_SIZE; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            EquippableComponent component = stack.get(DataComponentTypes.EQUIPPABLE);
            if (component != null && component.slot() == EquipmentSlot.CHEST && stack.getItem() != Items.ELYTRA) {
                return i;
            }
        }
        return -1;
    }

    private static int findRawSlotByItem(Item item) {
        if (mc.player == null) return -1;
        for (int i = 0; i < FULL_INVENTORY_SIZE; i++) {
            if (mc.player.getInventory().getStack(i).getItem() == item) {
                return i;
            }
        }
        return -1;
    }

    public static InventoryResult find(ItemSearcher searcher) {
        if (mc.player == null) return InventoryResult.notFound();

        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = mc.player.getEquippedStack(slot);
            if (isValid(stack) && searcher.matches(stack)) {
                return new InventoryResult(-2, true, stack);
            }
        }

        for (int i = 35; i >= 0; i--) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (isValid(stack) && searcher.matches(stack)) {
                int slot = i < HOTBAR_SIZE ? i + MAIN_INVENTORY_END : i;
                return InventoryResult.of(slot, stack);
            }
        }
        return InventoryResult.notFound();
    }

    public static InventoryResult findHotbar(Item item) {
        return findHotbar(stack -> stack.getItem() == item);
    }

    public static InventoryResult findHotbar(ItemSearcher searcher) {
        if (mc.player == null) return InventoryResult.notFound();
        for (int i = 0; i < HOTBAR_SIZE; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (isValid(stack) && searcher.matches(stack)) {
                return InventoryResult.of(i, stack);
            }
        }
        return InventoryResult.notFound();
    }

    public static Slot findSlot(Item item) {
        return findSlot(s -> s.getStack().getItem() == item, null);
    }

    public static Slot findSlot(Predicate<Slot> filter) {
        return findSlot(filter, null);
    }

    public static Slot findSlot(Predicate<Slot> filter, Comparator<Slot> comparator) {
        if (mc.player == null) return null;
        var stream = mc.player.currentScreenHandler.slots.stream().filter(filter);
        return comparator != null ? stream.max(comparator).orElse(null) : stream.findFirst().orElse(null);
    }

    public static Slot findSlot(Item item, Predicate<Slot> extraFilter, Comparator<Slot> comparator) {
        return findSlot(s -> s.getStack().getItem() == item && extraFilter.test(s), comparator);
    }

    private static Slot findSlotInRange(Item item, int startInclusive, int endExclusive) {
        if (mc.player == null) return null;
        for (Slot slot : mc.player.currentScreenHandler.slots) {
            if (slot.inventory == mc.player.getInventory()
                    && slot.getIndex() >= startInclusive && slot.getIndex() < endExclusive
                    && !slot.getStack().isEmpty() && slot.getStack().getItem() == item) {
                return slot;
            }
        }
        return null;
    }

    public static Slot findSlotInHotbar(Item item) {
        return findSlotInRange(item, 0, HOTBAR_SIZE);
    }

    public static Slot findSlotInInventory(Item item) {
        return findSlotInRange(item, HOTBAR_SIZE, MAIN_INVENTORY_END);
    }

    public static Slot findSlotAnywhere(Item item) {
        Slot hotbar = findSlotInHotbar(item);
        if (hotbar != null) return hotbar;
        return findSlotInInventory(item);
    }

    private static Slot locateTotemSlot(boolean enchanted) {
        if (mc.player == null) return null;
        for (Slot slot : mc.player.currentScreenHandler.slots) {
            if (slot.inventory == mc.player.getInventory() && !slot.getStack().isEmpty()
                    && slot.getStack().getItem() == Items.TOTEM_OF_UNDYING
                    && slot.getStack().hasEnchantments() == enchanted) {
                return slot;
            }
        }
        return null;
    }

    public static Slot findRegularTotemSlot() {
        return locateTotemSlot(false);
    }

    public static Slot findEnchantedTotemSlot() {
        return locateTotemSlot(true);
    }

    public static Slot findTotemSlot(boolean preferNonEnchanted) {
        Slot regular = findRegularTotemSlot();
        Slot enchanted = findEnchantedTotemSlot();
        if (preferNonEnchanted) {
            return regular != null ? regular : enchanted;
        }
        return enchanted != null ? enchanted : regular;
    }

    private static boolean offhandTotemMatches(boolean enchanted) {
        if (mc.player == null) return false;
        ItemStack offhand = mc.player.getOffHandStack();
        return offhand.getItem() == Items.TOTEM_OF_UNDYING && offhand.hasEnchantments() == enchanted;
    }

    public static boolean hasEnchantedTotemInOffhand() {
        return offhandTotemMatches(true);
    }

    public static boolean hasRegularTotemInOffhand() {
        return offhandTotemMatches(false);
    }

    public static boolean swap(int from, int to) {
        if (mc.player == null || mc.interactionManager == null) return false;
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (handler != mc.player.playerScreenHandler || !handler.getCursorStack().isEmpty()
                || from < 0 || to < 0 || from >= handler.slots.size() || to >= handler.slots.size() || from == to) return false;
        Slot first = handler.getSlot(from), second = handler.getSlot(to);
        if (!exchange(first, second)) return false;
        GuiMove gui = GuiMove.getInstance();
        if (gui != null && gui.isBusy()) return false;
        int firstKey = swapKey(first), secondKey = swapKey(second);
        int[] plan;
        if (secondKey >= 0) plan = new int[]{from, secondKey};
        else if (firstKey >= 0) plan = new int[]{to, firstKey};
        else {
            plan = null;
            for (int key = 0; key < 9; key++) {
                Slot bridge = inventorySlot(handler, key);
                if (bridge == null || !bridge.canTakeItems(mc.player) || !fits(bridge, first.getStack()) || !fits(bridge, second.getStack())) continue;
                if (fits(first, bridge.getStack())) plan = new int[]{from, key, to, key, from, key};
                else if (fits(second, bridge.getStack())) plan = new int[]{to, key, from, key, to, key};
                if (plan != null) break;
            }
            if (plan == null) return false;
        }
        int[] steps = plan;
        boolean[] done = {false};
        Runnable action = () -> {
            for (int i = 0; i < steps.length; i += 2) {
                if (mc.player.currentScreenHandler != handler || !handler.getCursorStack().isEmpty()
                        || !swapScreen(handler, steps[i], steps[i + 1])) return;
            }
            done[0] = true;
        };
        if (gui != null && gui.isState()) {
            if (!gui.swap(action, "Легитный")) return false;
        } else action.run();
        return done[0];
    }

    private static int swapKey(Slot slot) {
        if (slot.inventory != mc.player.getInventory()) return -1;
        int key = slot.getIndex();
        return key >= 0 && key < 9 || key == 40 ? key : -1;
    }

    private static Slot inventorySlot(ScreenHandler handler, int index) {
        for (Slot slot : handler.slots) {
            if (slot.inventory == mc.player.getInventory() && slot.getIndex() == index) return slot;
        }
        return null;
    }

    private static boolean fits(Slot slot, ItemStack stack) {
        return stack.isEmpty() || slot.canInsert(stack) && stack.getCount() <= slot.getMaxItemCount(stack);
    }

    private static boolean exchange(Slot first, Slot second) {
        return first.canTakeItems(mc.player) && second.canTakeItems(mc.player)
                && fits(first, second.getStack()) && fits(second, first.getStack());
    }

    public static boolean canSwap(ScreenHandler handler, int slot, int button) {
        if (mc.player == null || handler == null || slot < 0 || slot >= handler.slots.size()
                || !(button >= 0 && button < 9 || button == 40)) return false;
        Slot other = inventorySlot(handler, button);
        return other != null && exchange(handler.getSlot(slot), other);
    }

    private static boolean swapScreen(ScreenHandler handler, int slot, int button) {
        if (!canSwap(handler, slot, button)) return false;
        Slot first = handler.getSlot(slot), second = inventorySlot(handler, button);
        ItemStack before = first.getStack().copy(), after = second.getStack().copy();
        mc.interactionManager.clickSlot(handler.syncId, slot, button, SlotActionType.SWAP, mc.player);
        return ItemStack.areEqual(first.getStack(), after) && ItemStack.areEqual(second.getStack(), before);
    }

    public static void swapHotbar(int slot, int hotbarSlot) {
        click(slot, hotbarSlot, SlotActionType.SWAP);
    }

    public static void swapToOffhand(int slot) {
        click(slot, 40, SlotActionType.SWAP);
    }

    public static void swapToOffhand(Slot slot) {
        if (slot != null && mc.player != null && mc.interactionManager != null
                && mc.player.currentScreenHandler.getCursorStack().isEmpty()) swapScreen(mc.player.currentScreenHandler, slot.id, 40);
    }

    public static void swapOffhandWithSlot(int slotId) {
        if (mc.player == null || slotId < 0 || slotId >= mc.player.currentScreenHandler.slots.size()) return;
        swapToOffhand(mc.player.currentScreenHandler.getSlot(slotId));
    }

    public static void moveToSlot(int from, int to) {
        swap(from, to);
    }

    public static void click(int slot, int button, SlotActionType type) {
        if (mc.player == null || mc.interactionManager == null || slot == -1) return;

        int screenSlot = slot;
        if (type == SlotActionType.SWAP) {
            if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) return;
            Slot source = inventorySlot(mc.player.currentScreenHandler, slot);
            if (source == null) return;
            screenSlot = source.id;
            if (!canSwap(mc.player.currentScreenHandler, screenSlot, button)) return;
        }

        if (mc.player.isSprinting()) {
            mc.player.setSprinting(false);
            mc.options.sprintKey.setPressed(false);
        }

        mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, screenSlot, button, type, mc.player);
    }

    public static void selectSlot(int slot) {
        if (mc.player == null || slot < 0 || slot > 8) return;
        if (mc.player.getInventory().getSelectedSlot() != slot) {
            mc.player.getInventory().setSelectedSlot(slot);
        }
    }

    public static void selectSlotSilent(int slot) {
        if (mc.player == null || mc.getNetworkHandler() == null || slot < 0 || slot > 8) return;
        axelotol.util.string.PlayerInteractionHelper.silentSlot(slot);
    }

    public static void saveSlot() {
        if (mc.player != null) {
            savedSlot = mc.player.getInventory().getSelectedSlot();
        }
    }

    public static void restoreSlot() {
        if (savedSlot != -1) {
            selectSlot(savedSlot);
            savedSlot = -1;
        }
    }

    public static void restoreSlotSilent() {
        if (savedSlot != -1) {
            selectSlotSilent(savedSlot);
            savedSlot = -1;
        }
    }

    public static void silentUseHotbarItem(int hotbarSlot) {
        if (mc.player == null || mc.getNetworkHandler() == null) return;

        int currentSlot = mc.player.getInventory().getSelectedSlot();
        if (hotbarSlot != currentSlot) {
            axelotol.util.string.PlayerInteractionHelper.silentSlot(hotbarSlot);
        }

        sendUsePacket(Hand.MAIN_HAND);

        if (hotbarSlot != currentSlot) {
            axelotol.util.string.PlayerInteractionHelper.silentSlot(currentSlot);
        }
    }

    public static void silentSwapUseAndReturn(int inventorySlot) {
        if (mc.player == null || mc.getNetworkHandler() == null) return;

        int currentHotbarSlot = mc.player.getInventory().getSelectedSlot();
        click(inventorySlot, currentHotbarSlot, SlotActionType.SWAP);
        sendUsePacket(Hand.MAIN_HAND);
        click(inventorySlot, currentHotbarSlot, SlotActionType.SWAP);
    }

    public static void silentUseItem(Item item) {
        if (mc.player == null) return;

        int hotbarSlot = findItemInHotbar(item);
        if (hotbarSlot != -1) {
            silentUseHotbarItem(hotbarSlot);
            return;
        }

        int invSlot = findItemInInventory(item);
        if (invSlot != -1) {
            silentSwapUseAndReturn(wrapSlot(invSlot));
        }
    }

    public static void sendUsePacket(Hand hand) {
        if (mc.player == null || mc.getNetworkHandler() == null || mc.world == null) return;

        axelotol.modules.impl.combat.kkkshkea.Angle outgoing =
                axelotol.modules.impl.combat.kkkshkea.AngleConnection.INSTANCE.getOutgoingAngle();
        float useYaw = outgoing != null ? outgoing.getYaw() : mc.player.getYaw();
        float usePitch = outgoing != null ? outgoing.getPitch() : mc.player.getPitch();

        try {
            ClientWorldAccessor worldAccessor = (ClientWorldAccessor) mc.world;
            PendingUpdateManager pendingUpdateManager = worldAccessor.getPendingUpdateManager().incrementSequence();
            int sequence = pendingUpdateManager.getSequence();
            mc.getNetworkHandler().sendPacket(new PlayerInteractItemC2SPacket(
                    hand, sequence, useYaw, usePitch));
            pendingUpdateManager.close();
        } catch (Exception e) {
            mc.getNetworkHandler().sendPacket(new PlayerInteractItemC2SPacket(
                    hand, 0, useYaw, usePitch));
        }
    }

    public static void use(Hand hand) {
        if (mc.player == null || mc.interactionManager == null) return;
        mc.interactionManager.interactItem(mc.player, hand);
    }

    public static void closeScreen() {
        if (mc.player == null || mc.getNetworkHandler() == null) return;
        if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) return;
        GuiMove gui = GuiMove.getInstance();
        if (gui != null && gui.isBusy()) return;
        if (mc.currentScreen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?>
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler) return;
        mc.getNetworkHandler().sendPacket(new CloseHandledScreenC2SPacket(mc.player.currentScreenHandler.syncId));
    }

    public static boolean isScreenOpen() {
        return mc.currentScreen != null && !(mc.currentScreen instanceof ChatScreen);
    }

    public static int wrapSlot(int slot) {
        if (slot < 0 || slot > 40) return -1;
        if (slot < HOTBAR_SIZE) return slot + MAIN_INVENTORY_END;
        if (slot < MAIN_INVENTORY_END) return slot;
        return slot == 40 ? 45 : 44 - slot;
    }

    public static int currentSlot() {
        return mc.player != null ? mc.player.getInventory().getSelectedSlot() : 0;
    }

    public static ItemStack offhandStack() {
        return mc.player != null ? mc.player.getOffHandStack() : ItemStack.EMPTY;
    }

    public static ItemStack mainhandStack() {
        return mc.player != null ? mc.player.getMainHandStack() : ItemStack.EMPTY;
    }

    public static boolean hasTotemInOffhand() {
        return mc.player != null && mc.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING;
    }

    public static Item getOffhandItem() {
        return mc.player != null ? mc.player.getOffHandStack().getItem() : Items.AIR;
    }

    private static boolean isValid(ItemStack stack) {
        if (stack.isEmpty()) return false;
        int maxDamage = stack.getMaxDamage();
        return maxDamage <= 0 || stack.getDamage() < maxDamage - 10;
    }
}
