package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ScriptContainerApi {
    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public boolean open() {
        MinecraftClient mc = mc();
        return mc != null && mc.currentScreen instanceof HandledScreen<?>;
    }

    public String title() {
        MinecraftClient mc = mc();
        if (mc == null || !(mc.currentScreen instanceof HandledScreen<?> screen)) return "";
        return screen.getTitle().getString();
    }

    public int syncId() {
        ScreenHandler h = handler();
        return h == null ? -1 : h.syncId;
    }

    public int size() {
        ScreenHandler h = handler();
        return h == null ? 0 : h.slots.size();
    }

    public int containerSize() {
        ScreenHandler h = handler();
        if (h == null) return 0;
        int total = h.slots.size();
        return total > 36 ? total - 36 : total;
    }

    public Map<String, Object> slot(int index) {
        ScreenHandler h = handler();
        if (h == null || index < 0 || index >= h.slots.size()) return null;
        Slot s = h.slots.get(index);
        return describeStack(index, s.getStack());
    }

    public List<Map<String, Object>> items() {
        List<Map<String, Object>> out = new ArrayList<>();
        ScreenHandler h = handler();
        if (h == null) return out;
        for (int i = 0; i < h.slots.size(); i++) {
            ItemStack st = h.slots.get(i).getStack();
            if (!st.isEmpty()) out.add(describeStack(i, st));
        }
        return out;
    }

    public List<Map<String, Object>> containerItems() {
        List<Map<String, Object>> out = new ArrayList<>();
        ScreenHandler h = handler();
        if (h == null) return out;
        int limit = containerSize();
        for (int i = 0; i < limit; i++) {
            ItemStack st = h.slots.get(i).getStack();
            if (!st.isEmpty()) out.add(describeStack(i, st));
        }
        return out;
    }

    public int find(String query) {
        List<Map<String, Object>> all = findAll(query);
        return all.isEmpty() ? -1 : ((Number) all.get(0).get("slot")).intValue();
    }

    public List<Map<String, Object>> findAll(String query) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (query == null || query.isBlank()) return out;
        String needle = query.toLowerCase(Locale.ROOT);
        ScreenHandler h = handler();
        if (h == null) return out;
        for (int i = 0; i < h.slots.size(); i++) {
            ItemStack st = h.slots.get(i).getStack();
            if (st.isEmpty()) continue;
            if (matches(st, needle)) out.add(describeStack(i, st));
        }
        return out;
    }

    public List<Map<String, Object>> findByEnchant(String enchantQuery, int minLevel) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (enchantQuery == null || enchantQuery.isBlank()) return out;
        String needle = enchantQuery.toLowerCase(Locale.ROOT);
        ScreenHandler h = handler();
        if (h == null) return out;
        for (int i = 0; i < h.slots.size(); i++) {
            ItemStack st = h.slots.get(i).getStack();
            if (st.isEmpty()) continue;
            Map<String, Integer> ench = enchantsOf(st);
            boolean hit = false;
            for (Map.Entry<String, Integer> e : ench.entrySet()) {
                if (e.getKey().toLowerCase(Locale.ROOT).contains(needle) && e.getValue() >= minLevel) {
                    hit = true;
                    break;
                }
            }
            if (hit) out.add(describeStack(i, st));
        }
        return out;
    }

    public Map<String, Object> cursor() {
        ScreenHandler h = handler();
        if (h == null) return null;
        ItemStack st = h.getCursorStack();
        return st.isEmpty() ? null : describeStack(-1, st);
    }

    public boolean click(int slot, int button, String action) {
        MinecraftClient mc = mc();
        ScreenHandler h = handler();
        if (mc == null || mc.player == null || mc.interactionManager == null || h == null) return false;
        if (slot < 0 || slot >= h.slots.size()) return false;
        mc.interactionManager.clickSlot(h.syncId, slot, button, parseAction(action), mc.player);
        return true;
    }

    public boolean quickMove(int slot) {
        return click(slot, 0, "quick");
    }

    public boolean swap(int slot, int hotbarSlot) {
        return click(slot, Math.max(0, Math.min(8, hotbarSlot)), "swap");
    }

    public boolean drop(int slot, boolean wholeStack) {
        return click(slot, wholeStack ? 1 : 0, "throw");
    }

    public void close() {
        MinecraftClient mc = mc();
        if (mc != null && mc.player != null) mc.player.closeHandledScreen();
    }

    public Map<String, Object> itemInfo(int invSlot) {
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null || invSlot < 0 || invSlot >= 41) return null;
        ItemStack st = mc.player.getInventory().getStack(invSlot);
        return st.isEmpty() ? null : describeStack(invSlot, st);
    }

    public List<Map<String, Object>> armorInfo() {
        List<Map<String, Object>> out = new ArrayList<>();
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null) return out;
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        String[] names = {"head", "chest", "legs", "feet"};
        for (int i = 0; i < slots.length; i++) {
            ItemStack st = mc.player.getEquippedStack(slots[i]);
            Map<String, Object> info = describeStack(i, st);
            info.put("armorSlot", names[i]);
            out.add(info);
        }
        return out;
    }

    private static ScreenHandler handler() {
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null) return null;
        return mc.player.currentScreenHandler;
    }

    private static boolean matches(ItemStack st, String needle) {
        String id = Registries.ITEM.getId(st.getItem()).toString().toLowerCase(Locale.ROOT);
        if (id.contains(needle)) return true;
        if (st.getName().getString().toLowerCase(Locale.ROOT).contains(needle)) return true;
        for (String line : loreOf(st)) {
            if (line.toLowerCase(Locale.ROOT).contains(needle)) return true;
        }
        return false;
    }

    private static Map<String, Object> describeStack(int slot, ItemStack st) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("slot", slot);
        if (st == null || st.isEmpty()) {
            m.put("empty", true);
            m.put("id", "");
            m.put("name", "");
            m.put("count", 0);
            m.put("maxCount", 0);
            m.put("damage", 0);
            m.put("maxDamage", 0);
            m.put("durability", 1.0);
            m.put("enchanted", false);
            m.put("enchants", Map.of());
            m.put("lore", List.of());
            return m;
        }
        int dmg = st.getDamage();
        int maxDmg = st.getMaxDamage();
        double dur = st.isDamageable() && maxDmg > 0 ? 1.0 - (dmg / (double) maxDmg) : 1.0;
        m.put("empty", false);
        m.put("id", Registries.ITEM.getId(st.getItem()).toString());
        m.put("name", st.getName().getString());
        m.put("count", st.getCount());
        m.put("maxCount", st.getMaxCount());
        m.put("damage", dmg);
        m.put("maxDamage", maxDmg);
        m.put("durability", dur);
        m.put("enchanted", st.hasEnchantments());
        m.put("enchants", enchantsOf(st));
        m.put("lore", loreOf(st));
        return m;
    }

    private static List<String> loreOf(ItemStack st) {
        List<String> out = new ArrayList<>();
        LoreComponent lore = st.get(DataComponentTypes.LORE);
        if (lore != null) {
            for (Text line : lore.lines()) out.add(line.getString());
        }
        return out;
    }

    private static Map<String, Integer> enchantsOf(ItemStack st) {
        Map<String, Integer> out = new LinkedHashMap<>();
        ItemEnchantmentsComponent comp = st.getEnchantments();
        if (comp == null || comp.isEmpty()) return out;
        for (RegistryEntry<Enchantment> entry : comp.getEnchantments()) {
            String key = entry.getIdAsString();
            out.put(key, comp.getLevel(entry));
        }
        return out;
    }

    private static SlotActionType parseAction(String type) {
        if (type == null) return SlotActionType.PICKUP;
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "quick", "shift" -> SlotActionType.QUICK_MOVE;
            case "swap" -> SlotActionType.SWAP;
            case "throw", "drop" -> SlotActionType.THROW;
            case "clone" -> SlotActionType.CLONE;
            case "pickup_all" -> SlotActionType.PICKUP_ALL;
            default -> SlotActionType.PICKUP;
        };
    }
}
