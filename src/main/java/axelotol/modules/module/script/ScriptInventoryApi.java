package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Identifier;
import axelotol.util.inventory.InventoryUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ScriptInventoryApi {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final int SIZE = 41;

    public int size() {
        return SIZE;
    }

    public int find(String id) {
        Item item = item(id);
        return item == null ? -1 : InventoryUtils.findItemAnywhere(item);
    }

    public int findHotbar(String id) {
        Item item = item(id);
        return item == null ? -1 : InventoryUtils.findItemInHotbar(item);
    }

    public int findInventory(String id) {
        Item item = item(id);
        return item == null ? -1 : InventoryUtils.findItemInInventory(item);
    }

    public boolean has(String id) {
        return find(id) >= 0;
    }

    public int total(String id) {
        Item item = item(id);
        if (item == null || MC.player == null) return 0;
        int sum = 0;
        for (int slot = 0; slot < SIZE; slot++) {
            ItemStack stack = stack(slot);
            if (stack.getItem() == item) sum += stack.getCount();
        }
        return sum;
    }

    public int firstEmpty() {
        for (int slot = 0; slot < 36; slot++) if (stack(slot).isEmpty()) return slot;
        return -1;
    }

    public List<String> ids() {
        List<String> list = new ArrayList<>();
        for (int slot = 0; slot < SIZE; slot++) list.add(id(slot));
        return list;
    }

    public String id(int slot) {
        ItemStack stack = stack(slot);
        return stack.isEmpty() ? "" : Registries.ITEM.getId(stack.getItem()).toString();
    }

    public String label(int slot) {
        ItemStack stack = stack(slot);
        return stack.isEmpty() ? "" : stack.getName().getString();
    }

    public int count(int slot) {
        return stack(slot).getCount();
    }

    public int stackSize(int slot) {
        return stack(slot).getMaxCount();
    }

    public boolean empty(int slot) {
        return stack(slot).isEmpty();
    }

    public boolean enchanted(int slot) {
        return stack(slot).hasEnchantments();
    }

    public double durability(int slot) {
        ItemStack stack = stack(slot);
        if (!stack.isDamageable() || stack.getMaxDamage() <= 0) return 1;
        return 1.0 - stack.getDamage() / (double) stack.getMaxDamage();
    }

    public int damage(int slot) {
        return stack(slot).getDamage();
    }

    public int maxDamage(int slot) {
        return stack(slot).getMaxDamage();
    }

    public String held() {
        return MC.player == null ? "" : stackId(MC.player.getMainHandStack());
    }

    public String offhand() {
        return MC.player == null ? "" : stackId(MC.player.getOffHandStack());
    }

    public String armor(String slot) {
        if (MC.player == null) return "";
        return stackId(MC.player.getEquippedStack(equipment(slot)));
    }

    public int selected() {
        return InventoryUtils.currentSlot();
    }

    public void swap(int from, int to) {
        InventoryUtils.swap(from, to);
    }

    public void hotbar(int invSlot, int hotbarSlot) {
        InventoryUtils.swapHotbar(invSlot, hotbarSlot);
    }

    public void toOffhand(int slot) {
        InventoryUtils.swapToOffhand(slot);
    }

    public void select(int hotbar) {
        InventoryUtils.selectSlot(hotbar);
    }

    public void selectSilent(int hotbar) {
        InventoryUtils.selectSlotSilent(hotbar);
    }

    public void saveSlot() {
        InventoryUtils.saveSlot();
    }

    public void restoreSlot() {
        InventoryUtils.restoreSlot();
    }

    public void click(int slot, int button, String type) {
        InventoryUtils.click(slot, button, action(type));
    }

    public void drop(int slot, boolean whole) {
        InventoryUtils.click(slot, whole ? 1 : 0, SlotActionType.THROW);
    }

    public void close() {
        if (MC.player != null) MC.player.closeHandledScreen();
    }

    public boolean eating() {
        return InventoryUtils.eating();
    }

    public int elytra() {
        return InventoryUtils.findElytraSlot();
    }

    public boolean hasElytra() {
        return InventoryUtils.hasElytra();
    }

    public boolean rotate(String id) {
        int slot = find(id);
        if (slot < 0 || MC.player == null) return false;
        if (slot <= 8) {
            InventoryUtils.selectSlot(slot);
            return true;
        }
        InventoryUtils.swapHotbar(slot, MC.player.getInventory().getSelectedSlot());
        return true;
    }

    private static String stackId(ItemStack stack) {
        return stack == null || stack.isEmpty() ? "" : Registries.ITEM.getId(stack.getItem()).toString();
    }

    private static Item item(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String id = raw.contains(":") ? raw : "minecraft:" + raw;
        Identifier ident = Identifier.tryParse(id);
        if (ident == null) return null;
        return Registries.ITEM.getOptionalValue(ident).orElse(null);
    }

    private static ItemStack stack(int slot) {
        if (MC.player == null || slot < 0) return ItemStack.EMPTY;
        return MC.player.getInventory().getStack(slot);
    }

    private static EquipmentSlot equipment(String slot) {
        if (slot == null) return EquipmentSlot.MAINHAND;
        return switch (slot.toLowerCase(Locale.ROOT)) {
            case "head", "helmet" -> EquipmentSlot.HEAD;
            case "chest", "chestplate" -> EquipmentSlot.CHEST;
            case "legs", "leggings" -> EquipmentSlot.LEGS;
            case "feet", "boots" -> EquipmentSlot.FEET;
            case "offhand" -> EquipmentSlot.OFFHAND;
            default -> EquipmentSlot.MAINHAND;
        };
    }

    private static SlotActionType action(String type) {
        if (type == null) return SlotActionType.PICKUP;
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "quick", "shift" -> SlotActionType.QUICK_MOVE;
            case "swap" -> SlotActionType.SWAP;
            case "throw" -> SlotActionType.THROW;
            case "clone" -> SlotActionType.CLONE;
            default -> SlotActionType.PICKUP;
        };
    }
}
