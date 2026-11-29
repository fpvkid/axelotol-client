package axelotol.util.auth;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import axelotol.util.config.storage.JsonStore;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;

public final class PasswordMigration {
    private PasswordMigration() {}

    public static void migrate(Path root, PasswordStore passwords) throws IOException {
        if (!passwords.persistent() || !Files.isDirectory(root)) return;
        try (var paths = Files.walk(root)) {
            for (Path file : paths.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).toList()) {
                String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
                if (!name.endsWith(".json") && !name.endsWith(".json.bak")) continue;
                JsonStore store = new JsonStore(file);
                JsonElement json;
                try { json = JsonParser.parseString(Files.readString(file)); }
                catch (com.google.gson.JsonParseException e) { continue; }
                if (scrub(json, passwords, "legacy\n" + file.toAbsolutePath().normalize()) && !store.write(json)) {
                    throw new IOException("Не удалось убрать открытый пароль из конфигурации");
                }
            }
        }
    }

    static boolean scrub(JsonElement element, PasswordStore passwords, String archive) {
        if (element == null || !element.isJsonObject()) return false;
        JsonObject root = element.getAsJsonObject();
        boolean changed = false;
        for (String wrapper : new String[]{"units", "modules"}) {
            if (root.has(wrapper)) changed |= scrub(root.get(wrapper), passwords, archive);
        }
        if (!root.has("AutoAuth") || !root.get("AutoAuth").isJsonObject()) return changed;
        JsonObject auth = root.getAsJsonObject("AutoAuth");
        if (!auth.has("settings") || !auth.get("settings").isJsonObject()) return changed;
        JsonObject settings = auth.getAsJsonObject("settings");
        JsonElement value = settings.get("Пароль");
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return changed;
        String secret = value.getAsString().trim();
        if (!secret.isEmpty()) passwords.put(archive, secret);
        settings.remove("Пароль");
        return true;
    }
}
