package axelotol.util.repository.swap;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public record SwapEntry(Item item, SwapProfile profile) {

    public static SwapEntry of(ItemStack stack) {
        return stack.isEmpty() ? null : new SwapEntry(stack.getItem(), SwapProfile.of(stack));
    }

    public static SwapEntry parse(String id, String name, String uuid, String texture) {
        Identifier key = id == null ? null : Identifier.tryParse(id);
        if (key == null) return null;
        Item item = Registries.ITEM.getOptionalValue(key).orElse(null);
        if (item == null || item == Items.AIR) return null;
        SwapProfile profile = null;
        if (texture != null || uuid != null || name != null) {
            java.util.UUID parsed = null;
            if (uuid != null) {
                try {
                    parsed = java.util.UUID.fromString(uuid);
                } catch (IllegalArgumentException ignored) {
                }
            }
            profile = new SwapProfile(name, parsed, texture);
        }
        return new SwapEntry(item, profile);
    }

    public ItemStack stack() {
        ItemStack stack = new ItemStack(item);
        if (profile != null) profile.applyTo(stack);
        return stack;
    }

    public String id() {
        return Registries.ITEM.getId(item).toString();
    }

    public static SwapEntry of(Item item) {
        return item == null || item == Items.AIR ? null : new SwapEntry(item, null);
    }

    public int count(ClientPlayerEntity player) {
        if (player == null) return 0;
        int total = 0;
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (matches(stack)) total += stack.getCount();
        }
        return total;
    }

    public boolean isOffhand(ClientPlayerEntity player) {
        return player != null && matches(player.getOffHandStack());
    }

    public boolean matches(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() == item && (profile == null || same(of(stack)));
    }

    public ItemStack display(ClientPlayerEntity player) {
        if (player != null) {
            for (int i = 0; i < player.getInventory().size(); i++) {
                ItemStack stack = player.getInventory().getStack(i);
                if (matches(stack)) return stack.copyWithCount(1);
            }
        }
        return stack();
    }

    public float cooldown(ClientPlayerEntity player) {
        return player == null ? 0f : player.getItemCooldownManager().getCooldownProgress(stack(), 0f);
    }

    public boolean same(SwapEntry other) {
        if (other == null || other.item != item) return false;
        String a = profile == null ? "" : profile.key();
        String b = other.profile == null ? "" : other.profile.key();
        return a.equals(b);
    }
}
