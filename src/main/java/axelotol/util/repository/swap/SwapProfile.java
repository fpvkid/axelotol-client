package axelotol.util.repository.swap;

import com.mojang.authlib.GameProfile;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.item.ItemStack;

import java.util.UUID;

public record SwapProfile(String name, UUID id, String texture) {

    public static SwapProfile of(ItemStack stack) {
        ProfileComponent component = stack.get(DataComponentTypes.PROFILE);
        if (component == null) return null;
        GameProfile profile = component.getGameProfile();
        String stackName = stack.getName().getString();
        if (profile == null) return new SwapProfile(stackName, null, null);
        String texture = null;
        var textures = profile.properties().get("textures");
        if (textures != null) {
            for (var property : textures) {
                texture = property.value();
                break;
            }
        }
        String pName = profile.name() != null && !profile.name().isEmpty() ? profile.name() : stackName;
        return new SwapProfile(pName, profile.id(), texture);
    }

    public void applyTo(ItemStack stack) {
        UUID profileId = id != null ? id : UUID.nameUUIDFromBytes(
                ("axelotol:" + (name != null ? name : "")).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var map = com.google.common.collect.LinkedHashMultimap.<String, com.mojang.authlib.properties.Property>create();
        if (texture != null && !texture.isEmpty()) {
            map.put("textures", new com.mojang.authlib.properties.Property("textures", texture));
        }
        stack.set(DataComponentTypes.PROFILE, ProfileComponent.ofStatic(new GameProfile(profileId, name != null ? name : "", new com.mojang.authlib.properties.PropertyMap(map))));
    }

    public String key() {
        if (texture != null && !texture.isEmpty()) return texture;
        if (id != null) return id.toString();
        return name != null ? name : "";
    }
}
