package axelotol.util.config.unit;

import axelotol.util.config.storage.StorageLog;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ConfigRegistry {

    private static final Map<String, ConfigUnit> UNITS = new LinkedHashMap<>();

    private ConfigRegistry() {
    }

    public static void register(ConfigUnit unit) {
        if (unit == null) {
            return;
        }
        synchronized (UNITS) {
            ConfigUnit previous = UNITS.put(unit.id().toLowerCase(Locale.ROOT), unit);
            if (previous != null && previous != unit) {
                StorageLog.warn("Дублирующая регистрация конфигурации: " + unit.id());
            }
        }
    }

    public static List<ConfigUnit> units() {
        synchronized (UNITS) {
            return new ArrayList<>(UNITS.values());
        }
    }

    public static ConfigUnit unit(String id) {
        if (id == null) {
            return null;
        }
        synchronized (UNITS) {
            return UNITS.get(id.toLowerCase(Locale.ROOT));
        }
    }

    public static List<ConfigUnit> profileUnits() {
        List<ConfigUnit> out = new ArrayList<>();
        for (ConfigUnit unit : units()) {
            if (unit.partOfProfile()) {
                out.add(unit);
            }
        }
        return out;
    }

    public static int loadAll() {
        int loaded = 0;
        for (ConfigUnit unit : units()) {
            try {
                unit.load();
                loaded++;
            } catch (Exception exception) {
                StorageLog.error("Загрузка " + unit.id() + " не удалась", exception);
            }
        }
        return loaded;
    }

    public static int saveAll() {
        int saved = 0;
        for (ConfigUnit unit : units()) {
            try {
                if (unit.save()) {
                    saved++;
                }
            } catch (Exception exception) {
                StorageLog.error("Сохранение " + unit.id() + " не удалось", exception);
            }
        }
        return saved;
    }

    public static int saveDirty() {
        int saved = 0;
        for (ConfigUnit unit : units()) {
            if (!(unit instanceof JsonConfigUnit json)) {
                continue;
            }
            try {
                if (json.saveIfDirty()) {
                    saved++;
                }
            } catch (Exception exception) {
                StorageLog.error("Сохранение " + unit.id() + " не удалось", exception);
            }
        }
        return saved;
    }

    public static boolean hasDirty() {
        for (ConfigUnit unit : units()) {
            if (unit instanceof JsonConfigUnit json && json.isDirty()) {
                return true;
            }
        }
        return false;
    }

    public static void resetAll() {
        for (ConfigUnit unit : units()) {
            try {
                unit.reset();
            } catch (Exception exception) {
                StorageLog.error("Сброс " + unit.id() + " не удался", exception);
            }
        }
    }
}
