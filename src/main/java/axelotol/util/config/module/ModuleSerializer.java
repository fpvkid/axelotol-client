package axelotol.util.config.module;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import axelotol.AxelotolClient;
import axelotol.modules.module.ModuleRepository;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.setting.Setting;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.util.config.storage.JsonStore;
import axelotol.util.config.storage.StorageLog;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;

public final class ModuleSerializer {

    public static final int FORMAT_VERSION = 3;

    private final Map<String, JsonElement> unknownModules = new LinkedHashMap<>();
    private final Map<ModuleStructure, Boolean> pending = new ConcurrentHashMap<>();
    private final BooleanSupplier authorized;

    public ModuleSerializer() {
        this(() -> true);
    }

    ModuleSerializer(BooleanSupplier authorized) {
        this.authorized = authorized;
    }

    public void applyState(ModuleStructure module, boolean enabled) {
        if (module.isTransientState()) {
            pending.remove(module);
            return;
        }
        if (enabled && (!authorized.getAsBoolean() || axelotol.util.panic.SelfDestructGuard.isActive())) {
            pending.put(module, true);
            return;
        }
        pending.remove(module);
        module.setState(enabled);
    }

    public void applyPending() {
        if (!authorized.getAsBoolean() || axelotol.util.panic.SelfDestructGuard.isActive()) return;
        for (ModuleStructure module : List.copyOf(pending.keySet())) applyState(module, true);
    }

    public JsonObject serialize() {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT_VERSION);
        root.addProperty("client", axelotol.AxelotolClient.CLIENT_NAME);
        root.addProperty("version", axelotol.AxelotolClient.VERSION);
        root.addProperty("savedAt", System.currentTimeMillis());

        JsonObject modules = new JsonObject();
        ModuleRepository repository = repository();
        if (repository != null) {
            for (ModuleStructure module : repository.modules()) {
                modules.add(module.getName(), serializeModule(module));
            }
        }
        for (Map.Entry<String, JsonElement> entry : unknownModules.entrySet()) {
            if (!modules.has(entry.getKey())) {
                modules.add(entry.getKey(), entry.getValue());
            }
        }
        root.add("modules", modules);
        return root;
    }

    public void deserialize(JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            StorageLog.warn("modules: неверный формат конфигурации");
            return;
        }
        JsonObject root = element.getAsJsonObject();
        JsonObject modules = JsonStore.optObject(root, "modules");
        if (modules == null) {
            modules = root;
        }
        ModuleRepository repository = repository();
        if (repository == null) {
            StorageLog.warn("modules: репозиторий недоступен");
            return;
        }
        List<String> known = new ArrayList<>();
        for (ModuleStructure module : repository.modules()) {
            known.add(module.getName());
            JsonObject moduleJson = JsonStore.optObject(modules, module.getName());
            if ("CrystalAura".equals(module.getName())) {
                known.add("AutoExplosion");
                known.add("AutoCrystal");
                known.add("AutoAnchor");
                if (moduleJson == null) moduleJson = JsonStore.optObject(modules, "AutoExplosion");
                if (moduleJson == null) moduleJson = explosion(modules);
            }
            if (moduleJson != null) {
                deserializeModule(module, moduleJson);
            }
        }
        unknownModules.clear();
        for (String key : modules.keySet()) {
            if (!known.contains(key)) {
                unknownModules.put(key, modules.get(key));
            }
        }
        if (!unknownModules.isEmpty()) {
            StorageLog.debug("modules: сохранено неизвестных записей: " + unknownModules.size());
        }
    }

    private JsonObject serializeModule(ModuleStructure module) {
        JsonObject json = new JsonObject();
        json.addProperty("enabled", !module.isTransientState() && (pending.containsKey(module) || module.isState()));
        json.addProperty("key", module.getKey());
        json.addProperty("type", module.getType());
        json.addProperty("bindModifiers", module.getBindModifiers());
        json.addProperty("favorite", module.isFavorite());
        json.add("settings", serializeSettings(module.settings()));
        return json;
    }

    static JsonObject explosion(JsonObject modules) {
        JsonObject crystal = JsonStore.optObject(modules, "AutoCrystal");
        JsonObject anchor = JsonStore.optObject(modules, "AutoAnchor");
        if (crystal == null) return anchor == null ? null : anchor.deepCopy();
        JsonObject result = crystal.deepCopy();
        if (anchor == null) return result;
        result.addProperty("enabled", JsonStore.optBoolean(crystal, "enabled", false) || JsonStore.optBoolean(anchor, "enabled", false));
        JsonObject settings = JsonStore.optObject(result, "settings");
        JsonObject old = JsonStore.optObject(anchor, "settings");
        if (settings != null && old != null && old.has("Задержка зарядки")) settings.add("Задержка зарядки", old.get("Задержка зарядки").deepCopy());
        return result;
    }

    private JsonObject serializeSettings(List<Setting> settings) {
        JsonObject json = new JsonObject();
        if (settings == null) {
            return json;
        }
        for (Setting setting : settings) {
            if (setting == null || setting.getName() == null) {
                continue;
            }
            JsonElement value = serializeSetting(setting);
            if (value != null) {
                json.add(setting.getName(), value);
            }
        }
        return json;
    }

    private JsonElement serializeSetting(Setting setting) {
        if (setting instanceof axelotol.modules.module.setting.implement.PasswordSetting) return null;
        if (setting instanceof BooleanSetting value) {
            return new JsonPrimitive(value.isValue());
        }
        if (setting instanceof SliderSettings value) {
            return new JsonPrimitive(value.getValue());
        }
        if (setting instanceof BindSetting value) {
            JsonObject json = new JsonObject();
            json.addProperty("key", value.getKey());
            json.addProperty("type", value.getType());
            return json;
        }
        if (setting instanceof TextSetting value) {
            return new JsonPrimitive(value.getText() == null ? "" : value.getText());
        }
        if (setting instanceof SelectSetting value) {
            return new JsonPrimitive(value.getSelected() == null ? "" : value.getSelected());
        }
        if (setting instanceof ColorSetting value) {
            JsonObject json = new JsonObject();
            json.addProperty("mode", value.getColorMode());
            json.addProperty("hue", value.getHue());
            json.addProperty("saturation", value.getSaturation());
            json.addProperty("brightness", value.getBrightness());
            json.addProperty("alpha", value.getAlpha());
            return json;
        }
        if (setting instanceof MultiSelectSetting value) {
            JsonArray array = new JsonArray();
            List<String> selected = value.getSelected();
            if (selected != null) {
                for (String entry : selected) {
                    array.add(entry);
                }
            }
            return array;
        }
        if (setting instanceof GroupSetting value) {
            JsonObject json = new JsonObject();
            json.addProperty("value", value.isValue());
            json.add("subSettings", serializeSettings(value.getSubSettings()));
            return json;
        }
        return null;
    }

    private void deserializeModule(ModuleStructure module, JsonObject json) {
        try {
            module.setKey(JsonStore.optInt(json, "key", module.getKey()));
            module.setType(JsonStore.optInt(json, "type", module.getType()));
            module.setBindModifiers(JsonStore.optInt(json, "bindModifiers", module.getBindModifiers()));
            module.setFavorite(JsonStore.optBoolean(json, "favorite", module.isFavorite()));
        } catch (Exception exception) {
            StorageLog.warn("modules: " + module.getName() + " — заголовок повреждён: " + StorageLog.describe(exception));
        }
        JsonObject settings = JsonStore.optObject(json, "settings");
        if (settings != null) applySettings(module.getName(), module.settings(), settings);
        if (json.has("enabled")) applyState(module, JsonStore.optBoolean(json, "enabled", module.isState()));
        axelotol.util.config.impl.cosmetics.CosmeticsConfig.sync(module);
    }

    private void applySettings(String owner, List<Setting> settings, JsonObject json) {
        if (settings == null) {
            return;
        }
        for (Setting setting : settings) {
            if (setting == null || setting.getName() == null) {
                continue;
            }
            if (json.has(setting.getName())) {
                applySetting(owner, setting, json.get(setting.getName()));
            } else if ("BlockOverlay".equalsIgnoreCase(owner) && "Плотность".equals(setting.getName()) && json.has("Прозрачность")) {
                applySetting(owner, setting, json.get("Прозрачность"));
            } else if ("BlockOverlay".equalsIgnoreCase(owner) && "Скорость".equals(setting.getName()) && json.has("Анимация")) {
                applySetting(owner, setting, json.get("Анимация"));
            } else if (setting instanceof GroupSetting group) {
                applySettings(owner, group.getSubSettings(), json);
            }
        }
    }

    private void applySetting(String owner, Setting setting, JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        try {
            if (setting instanceof BooleanSetting value) {
                value.setValue(element.getAsBoolean());
                return;
            }
            if (setting instanceof SliderSettings value) {
                value.setValue((float) element.getAsDouble());
                return;
            }
            if (setting instanceof BindSetting value) {
                if (element.isJsonObject()) {
                    JsonObject json = element.getAsJsonObject();
                    value.setKey(JsonStore.optInt(json, "key", value.getKey()));
                    value.setType(JsonStore.optInt(json, "type", value.getType()));
                } else {
                    value.setKey(element.getAsInt());
                }
                return;
            }
            if (setting instanceof axelotol.modules.module.setting.implement.PasswordSetting value) {
                value.importLegacy(element.getAsString());
                return;
            }
            if (setting instanceof TextSetting value) {
                value.setText(element.getAsString());
                return;
            }
            if (setting instanceof SelectSetting value) {
                String selected = element.getAsString();
                if ("Hud".equals(owner) && "Тема".equals(setting.getName())) selected = axelotol.util.theme.ThemePresets.resolve(selected);
                value.selected(selected);
                return;
            }
            if (setting instanceof ColorSetting value) {
                applyColor(value, element);
                return;
            }
            if (setting instanceof MultiSelectSetting value) {
                if (element.isJsonArray()) {
                    List<String> selected = new ArrayList<>();
                    for (JsonElement entry : element.getAsJsonArray()) {
                        if (entry.isJsonPrimitive()) {
                            selected.add(entry.getAsString());
                        }
                    }
                    value.setSelected(selected);
                }
                return;
            }
            if (setting instanceof GroupSetting value && element.isJsonObject()) {
                JsonObject json = element.getAsJsonObject();
                value.setValue(JsonStore.optBoolean(json, "value", value.isValue()));
                JsonObject sub = JsonStore.optObject(json, "subSettings");
                if (sub != null) {
                    applySettings(owner, value.getSubSettings(), sub);
                }
            }
        } catch (Exception exception) {
            StorageLog.warn("modules: " + owner + "/" + setting.getName()
                    + " — значение отброшено: " + StorageLog.describe(exception));
        }
    }

    private void applyColor(ColorSetting setting, JsonElement element) {
        if (!element.isJsonObject()) {
            setting.setColor(element.getAsInt());
            return;
        }
        JsonObject json = element.getAsJsonObject();
        String mode = JsonStore.optString(json, "mode", JsonStore.optString(json, "colorMode", null));
        if (mode != null) {
            setting.setColorMode(mode);
        }
        setting.setHue(JsonStore.optFloat(json, "hue", setting.getHue()));
        setting.setSaturation(JsonStore.optFloat(json, "saturation", setting.getSaturation()));
        setting.setBrightness(JsonStore.optFloat(json, "brightness", setting.getBrightness()));
        float alpha = JsonStore.optFloat(json, "alpha", setting.getAlpha());
        setting.setAlpha(alpha <= 0f ? 1f : alpha);
    }

    public void reset() {
        pending.clear();
        unknownModules.clear();
        ModuleRepository repository = repository();
        if (repository == null) {
            return;
        }
        for (ModuleStructure module : repository.modules()) {
            module.resetDefaults();
        }
    }

    private static ModuleRepository repository() {
        AxelotolClient client = AxelotolClient.getInstance();
        if (client == null || client.getCore() == null) {
            return null;
        }
        return client.getCore().getModuleRepository();
    }
}
