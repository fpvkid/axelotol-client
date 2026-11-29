package axelotol.util.config.profile;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import axelotol.util.config.storage.JsonStore;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.storage.StorageLog;
import axelotol.util.config.unit.ConfigRegistry;
import axelotol.util.config.unit.ConfigUnit;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class ProfileManager {

    public static final int FORMAT_VERSION = 3;

    public record ProfileInfo(String name, long savedAt, long size, int units, String client) {
    }

    private ProfileManager() {
    }

    public static Path directory() {
        return AxelotolPaths.profiles();
    }

    public static String active() {
        try {
            return axelotol.util.config.impl.client.ClientConfig.getInstance().getActiveProfile();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static void markActive(String name) {
        try {
            axelotol.util.config.impl.client.ClientConfig.getInstance().setActiveProfile(name);
        } catch (Throwable ignored) {
        }
    }

    public static int importLegacy() {
        Path legacyDir = AxelotolPaths.configs();
        if (!Files.isDirectory(legacyDir)) {
            return 0;
        }
        AxelotolPaths.ensureDirectory(directory());
        int imported = 0;
        List<Path> legacy = new ArrayList<>();
        try (Stream<Path> stream = Files.list(legacyDir)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
                    .filter(path -> !path.getFileName().toString().equalsIgnoreCase("autoconfig.json"))
                    .forEach(legacy::add);
        } catch (IOException exception) {
            StorageLog.error("Не удалось прочитать старые конфиги", exception);
            return 0;
        }

        for (Path source : legacy) {
            String fileName = source.getFileName().toString();
            String name = normalize(fileName.substring(0, fileName.length() - 5));
            Path target = AxelotolPaths.profile(name);
            try {
                if (!Files.exists(target)) {
                    Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
                    imported++;
                }
                if (axelotol.util.config.storage.SourceGuard.writable(source)) Files.deleteIfExists(source);
            } catch (IOException exception) {
                StorageLog.warn("Конфиг " + name + " не перенесён — " + StorageLog.describe(exception));
            }
        }
        if (imported > 0) {
            StorageLog.success("Перенесено конфигов в профили: " + imported);
        }
        return imported;
    }

    public static String normalize(String raw) {
        return AxelotolPaths.sanitizeFileName(raw);
    }

    public static boolean exists(String name) {
        return Files.isRegularFile(AxelotolPaths.profile(normalize(name)));
    }

    public static List<String> names() {
        List<String> names = new ArrayList<>();
        Path directory = directory();
        if (!Files.isDirectory(directory)) {
            return names;
        }
        try (Stream<Path> stream = Files.list(directory)) {
            stream.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> name.toLowerCase(Locale.ROOT).endsWith(".json"))
                    .map(name -> name.substring(0, name.length() - 5))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .forEach(names::add);
        } catch (IOException exception) {
            StorageLog.error("Не удалось прочитать список профилей", exception);
        }
        return names;
    }

    public static List<ProfileInfo> list() {
        List<ProfileInfo> out = new ArrayList<>();
        for (String name : names()) {
            out.add(info(name));
        }
        out.sort(Comparator.comparingLong(ProfileInfo::savedAt).reversed());
        return out;
    }

    public static ProfileInfo info(String rawName) {
        String name = normalize(rawName);
        JsonStore store = new JsonStore(AxelotolPaths.profile(name));
        long size = store.size();
        JsonObject root = store.readObject();
        if (root == null) {
            return new ProfileInfo(name, store.lastModified(), size, 0, "?");
        }
        JsonObject units = JsonStore.optObject(root, "units");
        int unitCount = units == null ? 1 : units.size();
        long savedAt = root.has("savedAt") ? JsonStore.optInt(root, "savedAt", 0) : store.lastModified();
        if (savedAt <= 0) {
            savedAt = store.lastModified();
        }
        try {
            if (root.has("savedAt")) {
                savedAt = root.get("savedAt").getAsLong();
            }
        } catch (Exception ignored) {
        }
        return new ProfileInfo(name, savedAt, size, unitCount, JsonStore.optString(root, "client", "?"));
    }

    public static boolean save(String rawName) {
        if (axelotol.util.panic.SelfDestructGuard.isActive()) return false;
        String name = normalize(rawName);
        AxelotolPaths.ensureDirectory(directory());

        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT_VERSION);
        root.addProperty("name", name);
        root.addProperty("savedAt", System.currentTimeMillis());
        root.addProperty("client", axelotol.AxelotolClient.CLIENT_NAME);
        root.addProperty("version", axelotol.AxelotolClient.VERSION);

        JsonObject units = new JsonObject();
        for (ConfigUnit unit : ConfigRegistry.profileUnits()) {
            try {
                JsonElement exported = unit.export();
                if (exported != null) {
                    units.add(unit.id(), exported);
                }
            } catch (Exception exception) {
                StorageLog.warn("Профиль " + name + ": пропущен блок " + unit.id() + " — "
                        + StorageLog.describe(exception));
            }
        }
        root.add("units", units);

        boolean written = new JsonStore(AxelotolPaths.profile(name)).write(root);
        if (written) {
            markActive(name);
            StorageLog.success("Профиль сохранён: " + name + " (" + units.size() + " блоков)");
        }
        return written;
    }

    public static boolean load(String rawName) {
        String name = normalize(rawName);
        Path file = AxelotolPaths.profile(name);
        if (!Files.isRegularFile(file)) {
            StorageLog.warn("Профиль не найден: " + name);
            return false;
        }
        JsonObject root = new JsonStore(file).readObject();
        if (root == null) {
            StorageLog.error("Профиль " + name + " повреждён");
            return false;
        }
        JsonObject units = JsonStore.optObject(root, "units");
        int applied = 0;
        if (units == null) {
            ConfigUnit modules = ConfigRegistry.unit("modules");
            if (modules != null) {
                modules.apply(root);
                applied++;
            }
            StorageLog.info("Профиль " + name + " загружен в устаревшем формате");
        } else {
            for (ConfigUnit unit : ConfigRegistry.profileUnits()) {
                JsonElement payload = units.get(unit.id());
                if (payload == null || payload.isJsonNull()) {
                    continue;
                }
                try {
                    unit.apply(payload);
                    applied++;
                } catch (Exception exception) {
                    StorageLog.warn("Профиль " + name + ": блок " + unit.id() + " не применён — "
                            + StorageLog.describe(exception));
                }
            }
        }
        markActive(name);
        ConfigRegistry.saveAll();
        axelotol.util.auth.AuthPasswords.migrate();
        axelotol.util.theme.Palette.refresh();
        axelotol.screens.clickgui.ClickGui gui = axelotol.screens.clickgui.ClickGui.INSTANCE;
        if (gui != null) gui.syncAll();
        StorageLog.success("Профиль загружен: " + name + " (" + applied + " блоков)");
        return applied > 0;
    }

    public static boolean delete(String rawName) {
        String name = normalize(rawName);
        boolean deleted = new JsonStore(AxelotolPaths.profile(name)).delete();
        if (deleted && name.equalsIgnoreCase(active())) {
            markActive("");
        }
        return deleted;
    }

    public static boolean rename(String fromRaw, String toRaw) {
        String from = normalize(fromRaw);
        String to = normalize(toRaw);
        if (from.equalsIgnoreCase(to)) {
            return false;
        }
        Path source = AxelotolPaths.profile(from);
        Path target = AxelotolPaths.profile(to);
        if (!Files.isRegularFile(source) || Files.exists(target)) {
            return false;
        }
        try {
            axelotol.util.config.storage.SourceGuard.check(source, target);
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
            return true;
        } catch (IOException exception) {
            StorageLog.error("Переименование профиля не удалось", exception);
            return false;
        }
    }

    public static boolean copy(String fromRaw, String toRaw) {
        String from = normalize(fromRaw);
        String to = normalize(toRaw);
        Path source = AxelotolPaths.profile(from);
        Path target = AxelotolPaths.profile(to);
        if (!Files.isRegularFile(source) || from.equalsIgnoreCase(to)) {
            return false;
        }
        try {
            AxelotolPaths.ensureDirectory(directory());
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException exception) {
            StorageLog.error("Копирование профиля не удалось", exception);
            return false;
        }
    }
}
