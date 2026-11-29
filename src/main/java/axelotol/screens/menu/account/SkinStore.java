package axelotol.screens.menu.account;

import com.google.common.collect.LinkedHashMultimap;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

final class SkinStore {
    record Saved(GameProfile profile, long time) {}
    private final java.util.function.Supplier<Path> directory;

    SkinStore(Path dir) {
        this(() -> dir);
    }

    SkinStore(java.util.function.Supplier<Path> directory) {
        this.directory = directory;
    }

    Saved read(UUID key) {
        Path file = directory.get().resolve(key + ".json");
        try {
            JsonObject data = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            var map = LinkedHashMultimap.<String, Property>create();
            String signature = data.has("signature") ? data.get("signature").getAsString() : null;
            map.put("textures", new Property("textures", data.get("texture").getAsString(), signature));
            GameProfile profile = new GameProfile(UUID.fromString(data.get("id").getAsString()), data.get("name").getAsString(), new PropertyMap(map));
            return new Saved(profile, Files.getLastModifiedTime(file).toMillis());
        } catch (Exception ignored) {
            return null;
        }
    }

    void write(UUID key, GameProfile profile) {
        synchronized (axelotol.util.config.storage.AxelotolPaths.class) {
            save(key, profile);
        }
    }

    private void save(UUID key, GameProfile profile) {
        if (axelotol.util.panic.SelfDestructGuard.isActive()) return;
        Path dir = directory.get();
        if (!axelotol.util.config.storage.SourceGuard.writable(dir)) return;
        var textures = profile.properties().get("textures");
        if (textures.isEmpty()) return;
        Property texture = textures.iterator().next();
        JsonObject data = new JsonObject();
        data.addProperty("id", profile.id().toString());
        data.addProperty("name", profile.name());
        data.addProperty("texture", texture.value());
        if (texture.signature() != null) data.addProperty("signature", texture.signature());
        try {
            Files.createDirectories(dir);
            Path temp = dir.resolve(key + ".tmp");
            Files.writeString(temp, data.toString());
            Files.move(temp, dir.resolve(key + ".json"), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ignored) {
        }
    }
}
