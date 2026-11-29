package axelotol.modules.module.script;

import axelotol.AxelotolClient;
import axelotol.modules.module.ModuleRepository;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.setting.Setting;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.util.config.module.ModulesConfig;
import axelotol.util.config.profile.ProfileManager;

import java.util.ArrayList;
import java.util.List;

public final class ScriptConfigApi {

    public List<String> modules() {
        List<String> names = new ArrayList<>();
        ModuleRepository repository = repository();
        if (repository != null) for (ModuleStructure module : repository.allModules()) names.add(module.getName());
        return names;
    }

    public boolean enabled(String moduleName) {
        ModuleStructure module = module(moduleName);
        return module != null && module.isState();
    }

    public String category(String moduleName) {
        ModuleStructure module = module(moduleName);
        return module == null || module.getCategory() == null ? "" : module.getCategory().name();
    }

    public int bind(String moduleName) {
        ModuleStructure module = module(moduleName);
        return module == null ? -1 : module.getKey();
    }

    public boolean setBind(String moduleName, int key) {
        ModuleStructure module = module(moduleName);
        if (module == null) return false;
        module.setKey(key);
        return true;
    }

    public List<String> settings(String moduleName) {
        List<String> names = new ArrayList<>();
        ModuleStructure module = module(moduleName);
        if (module == null) return names;
        for (Setting setting : module.settings()) names.add(setting.getName());
        return names;
    }

    public boolean has(String moduleName, String settingName) {
        return setting(moduleName, settingName) != null;
    }

    public String type(String moduleName, String settingName) {
        Setting setting = setting(moduleName, settingName);
        if (setting instanceof BooleanSetting) return "bool";
        if (setting instanceof SliderSettings) return "slider";
        if (setting instanceof SelectSetting) return "select";
        if (setting instanceof MultiSelectSetting) return "multi";
        if (setting instanceof TextSetting) return "text";
        if (setting instanceof ColorSetting) return "color";
        if (setting instanceof BindSetting) return "bind";
        if (setting instanceof ButtonSetting) return "button";
        if (setting instanceof GroupSetting) return "group";
        return "";
    }

    public Object get(String moduleName, String settingName) {
        Setting setting = setting(moduleName, settingName);
        if (setting instanceof axelotol.modules.module.setting.implement.PasswordSetting) return null;
        if (setting instanceof BooleanSetting value) return value.isValue();
        if (setting instanceof SliderSettings value) return (double) value.getValue();
        if (setting instanceof SelectSetting value) return value.getSelected();
        if (setting instanceof MultiSelectSetting value) return new ArrayList<>(value.getSelected());
        if (setting instanceof TextSetting value) return value.getText();
        if (setting instanceof ColorSetting value) return value.getColor();
        if (setting instanceof BindSetting value) return value.getKey();
        return null;
    }

    public boolean set(String moduleName, String settingName, Object value) {
        Setting setting = setting(moduleName, settingName);
        if (setting instanceof axelotol.modules.module.setting.implement.PasswordSetting) return false;
        if (setting == null || value == null) return false;
        if (setting instanceof BooleanSetting target) {
            target.setValue(truth(value));
            return true;
        }
        if (setting instanceof SliderSettings target) {
            target.setValue((float) number(value, target.getValue()));
            return true;
        }
        if (setting instanceof SelectSetting target) {
            String text = String.valueOf(value);
            if (!target.getList().contains(text)) return false;
            target.setSelected(text);
            return true;
        }
        if (setting instanceof MultiSelectSetting target) {
            List<String> picked = new ArrayList<>();
            if (value instanceof List<?> list) {
                for (Object entry : list) if (target.getList().contains(String.valueOf(entry))) picked.add(String.valueOf(entry));
            } else if (target.getList().contains(String.valueOf(value))) {
                picked.add(String.valueOf(value));
            }
            target.setSelected(picked);
            return true;
        }
        if (setting instanceof TextSetting target) {
            target.setText(String.valueOf(value));
            return true;
        }
        if (setting instanceof ColorSetting target) {
            target.setColor((int) (((long) number(value, target.getColor())) & 0xFFFFFFFFL));
            return true;
        }
        if (setting instanceof BindSetting target) {
            target.setKey((int) number(value, target.getKey()));
            return true;
        }
        return false;
    }

    public boolean toggle(String moduleName, String settingName) {
        Setting setting = setting(moduleName, settingName);
        if (setting instanceof BooleanSetting target) {
            target.setValue(!target.isValue());
            return target.isValue();
        }
        return false;
    }

    public boolean pick(String moduleName, String settingName, String option) {
        Setting setting = setting(moduleName, settingName);
        if (setting instanceof MultiSelectSetting target) {
            target.toggle(option);
            return target.isSelected(option);
        }
        return false;
    }

    public List<String> options(String moduleName, String settingName) {
        Setting setting = setting(moduleName, settingName);
        if (setting instanceof SelectSetting value) return new ArrayList<>(value.getList());
        if (setting instanceof MultiSelectSetting value) return new ArrayList<>(value.getList());
        return new ArrayList<>();
    }

    public double min(String moduleName, String settingName) {
        Setting setting = setting(moduleName, settingName);
        return setting instanceof SliderSettings value ? value.getMin() : 0;
    }

    public double max(String moduleName, String settingName) {
        Setting setting = setting(moduleName, settingName);
        return setting instanceof SliderSettings value ? value.getMax() : 0;
    }

    public String describe(String moduleName, String settingName) {
        Setting setting = setting(moduleName, settingName);
        return setting == null || setting.getDescription() == null ? "" : setting.getDescription();
    }

    public void save() {
        ModulesConfig.getInstance().markDirty();
    }

    public String profile() {
        return ProfileManager.active();
    }

    public List<String> profiles() {
        return ProfileManager.names();
    }

    public boolean saveProfile(String name) {
        return ProfileManager.save(name);
    }

    public boolean loadProfile(String name) {
        return ProfileManager.load(name);
    }

    private static Setting setting(String moduleName, String settingName) {
        ModuleStructure module = module(moduleName);
        return module == null ? null : module.get(settingName);
    }

    private static ModuleStructure module(String moduleName) {
        ModuleRepository repository = repository();
        return repository == null ? null : repository.findByName(moduleName);
    }

    private static ModuleRepository repository() {
        AxelotolClient client = AxelotolClient.getInstance();
        return client == null || client.getCore() == null ? null : client.getCore().getModuleRepository();
    }

    private static boolean truth(Object value) {
        if (value instanceof Boolean bool) return bool;
        if (value instanceof Number number) return number.doubleValue() != 0;
        return Boolean.parseBoolean(String.valueOf(value));
    }

    private static double number(Object value, double fallback) {
        if (value instanceof Number number) return number.doubleValue();
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }
}
