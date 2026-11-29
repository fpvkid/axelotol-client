package axelotol.util.config.impl.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import axelotol.modules.impl.cosmetics.Accessories;
import axelotol.modules.impl.cosmetics.Pets;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.impl.render.Cape;
import axelotol.util.config.storage.JsonStore;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.unit.JsonConfigUnit;

import java.util.ArrayList;
import java.util.List;

public final class CosmeticsConfig extends JsonConfigUnit {

    private static CosmeticsConfig instance;

    private CosmeticsConfig() {
        super("cosmetics", "Аксессуары и питомцы", AxelotolPaths.data("cosmetics.json"));
    }

    public static synchronized CosmeticsConfig getInstance() {
        if (instance == null) instance = new CosmeticsConfig();
        return instance;
    }

    public static void watch(ModuleStructure module) {
        for (var setting : module.settings()) setting.onChange(() -> {
            sync(module);
            getInstance().markDirty();
        });
    }

    public static void sync() {
        sync(Accessories.getInstance());
        sync(Cape.getInstance());
    }

    public static void sync(ModuleStructure module) {
        SelectSetting choice = module instanceof Accessories acc ? acc.head : module instanceof Cape cape ? cape.cape : null;
        if (choice != null) module.setState(!choice.isSelected("Нет"));
    }

    @Override
    public JsonElement export() {
        JsonObject root = new JsonObject();
        Accessories acc = Accessories.getInstance();
        if (acc != null) {
            JsonObject a = new JsonObject();
            a.addProperty("head", acc.head.getSelected());
            a.addProperty("scale", acc.scale.getValue());
            a.addProperty("yOffset", acc.yOffset.getValue());
            a.addProperty("zOffset", acc.zOffset.getValue());
            JsonArray targets = new JsonArray();
            for (String t : acc.targets.getSelected()) targets.add(t);
            a.add("targets", targets);
            root.add("accessories", a);
        }
        Cape cape = Cape.getInstance();
        if (cape != null) {
            JsonObject c = new JsonObject();
            c.addProperty("cape", cape.cape.getSelected());
            c.addProperty("physics", cape.physics.isValue());
            JsonArray display = new JsonArray();
            for (String d : cape.display.getSelected()) display.add(d);
            c.add("display", display);
            root.add("cape", c);
        }
        saveModel(root, "pets", Pets.getInstance());
        return root;
    }

    @Override
    public void apply(JsonElement element) {
        if (element == null || !element.isJsonObject()) return;
        JsonObject root = element.getAsJsonObject();
        Accessories acc = Accessories.getInstance();
        JsonObject a = JsonStore.optObject(root, "accessories");
        if (acc != null && a != null) {
            String head = JsonStore.optString(a, "head", null);
            if (head != null) acc.head.selected(head);
            if (a.has("scale")) acc.scale.setValue(JsonStore.optFloat(a, "scale", 1f));
            if (a.has("yOffset")) acc.yOffset.setValue(JsonStore.optFloat(a, "yOffset", 0f));
            if (a.has("zOffset")) acc.zOffset.setValue(JsonStore.optFloat(a, "zOffset", 0f));
            JsonArray targets = JsonStore.optArray(a, "targets");
            if (targets != null) {
                List<String> list = new ArrayList<>();
                for (JsonElement e : targets) {
                    if (e.isJsonPrimitive()) list.add(e.getAsString());
                }
                acc.targets.setSelected(list);
            }
            sync(acc);
        }
        Cape cape = Cape.getInstance();
        JsonObject c = JsonStore.optObject(root, "cape");
        if (cape != null && c != null) {
            String name = JsonStore.optString(c, "cape", null);
            if (name != null) cape.cape.selected(name);
            if (c.has("physics")) cape.physics.setValue(JsonStore.optBoolean(c, "physics", true));
            JsonArray display = JsonStore.optArray(c, "display");
            if (display != null) {
                List<String> list = new ArrayList<>();
                for (JsonElement e : display) {
                    if (e.isJsonPrimitive()) list.add(e.getAsString());
                }
                cape.display.setSelected(list);
            }
            sync(cape);
        }
        loadModel(root, "pets", Pets.getInstance());
    }

    private static void saveModel(JsonObject root, String key, ModuleStructure module) {
        if (module == null) return;
        JsonObject settings = new JsonObject();
        for (var setting : module.settings()) {
            if (setting instanceof SelectSetting select) settings.addProperty(setting.getName(), select.getSelected());
            else if (setting instanceof SliderSettings slider) settings.addProperty(setting.getName(), slider.getValue());
            else if (setting instanceof BooleanSetting toggle) settings.addProperty(setting.getName(), toggle.isValue());
            else if (setting instanceof MultiSelectSetting multi) {
                JsonArray values = new JsonArray();
                for (String value : multi.getSelected()) values.add(value);
                settings.add(setting.getName(), values);
            }
        }
        root.add(key, settings);
    }

    private static void loadModel(JsonObject root, String key, ModuleStructure module) {
        JsonObject settings = JsonStore.optObject(root, key);
        if (module == null || settings == null) return;
        for (var setting : module.settings()) {
            String name = setting.getName();
            if (!settings.has(name)) continue;
            if (setting instanceof SelectSetting select) select.selected(JsonStore.optString(settings, name, select.getSelected()));
            else if (setting instanceof SliderSettings slider) {
                float value = JsonStore.optFloat(settings, name, slider.getValue());
                if (Float.isFinite(value)) slider.setValue(value);
            }
            else if (setting instanceof BooleanSetting toggle) toggle.setValue(JsonStore.optBoolean(settings, name, toggle.isValue()));
            else if (setting instanceof MultiSelectSetting multi) {
                JsonArray values = JsonStore.optArray(settings, name);
                if (values == null) continue;
                List<String> selected = new ArrayList<>();
                for (JsonElement value : values) if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) selected.add(value.getAsString());
                multi.setSelected(selected);
            }
        }
    }

    @Override
    public void reset() {
        Accessories acc = Accessories.getInstance();
        if (acc != null) {
            acc.head.selected("Очки");
            acc.scale.setValue(1.0f);
            acc.yOffset.setValue(0.0f);
            acc.zOffset.setValue(0.0f);
            acc.targets.setSelected(List.of("Себя"));
            acc.setState(true);
        }
        Cape cape = Cape.getInstance();
        if (cape != null) {
            cape.cape.selected("Axelotol");
            cape.physics.setValue(true);
            cape.display.setSelected(List.of("Себя"));
            cape.setState(true);
        }
        Pets pets = Pets.getInstance();
        if (pets != null) {
            for (var setting : pets.settings()) setting.reset();
            pets.setState(true);
        }
        markDirty();
    }
}
