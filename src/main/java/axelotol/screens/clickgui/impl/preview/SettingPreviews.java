package axelotol.screens.clickgui.impl.preview;

import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.setting.Setting;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class SettingPreviews {

    private static final Map<String, SettingPreview> REGISTRY = new HashMap<>();

    static {
        register("hud", new HudPreview());
        register("esp", new EspPreview());
        register("crosshair", new CrosshairPreview());
        register("skytracker", new SkyTrackerPreview());
        register("skeleton", new SkeletonPreview());
        register("blockoverlay", new BlockOverlayPreview());
        register("blockesp", new BlockEspPreview());
        register("chinahat", new ChinaHatPreview());
        register("cape", new CapePreview());
        register("плащи", new CapePreview());
        register("knifeskins", new KnifePreview());
        register("ножи", new KnifePreview());
        register("accessories", new AccessoryPreview());
        register("аксессуары", new AccessoryPreview());
        register("питомцы", new CosmeticPreview());
        register("armorshader", new ArmorShaderPreview());
        register("tnttimer", new TntTimerPreview());
        register("ambience", new AmbiencePreview());
    }

    private SettingPreviews() {
    }

    private static void register(String moduleName, SettingPreview preview) {
        REGISTRY.put(moduleName, preview);
    }

    public static SettingPreview of(ModuleStructure module) {
        if (module == null || module.getName() == null) return null;
        return REGISTRY.get(module.getName().toLowerCase(Locale.ROOT));
    }

    public static SelectSetting select(ModuleStructure module, String name) {
        Setting setting = module == null ? null : module.get(name);
        return setting instanceof SelectSetting select ? select : null;
    }

    public static MultiSelectSetting multi(ModuleStructure module, String name) {
        Setting setting = module == null ? null : module.get(name);
        return setting instanceof MultiSelectSetting multi ? multi : null;
    }

    public static ColorSetting color(ModuleStructure module, String name) {
        Setting setting = module == null ? null : module.get(name);
        return setting instanceof ColorSetting color ? color : null;
    }

    public static SliderSettings slider(ModuleStructure module, String name) {
        Setting setting = module == null ? null : module.get(name);
        return setting instanceof SliderSettings slider ? slider : null;
    }

    public static BooleanSetting bool(ModuleStructure module, String name) {
        Setting setting = module == null ? null : module.get(name);
        return setting instanceof BooleanSetting bool ? bool : null;
    }

    public static boolean selected(SelectSetting setting, String option) {
        return setting != null && setting.isSelected(option);
    }

    public static boolean selected(MultiSelectSetting setting, String option) {
        return setting != null && setting.isSelected(option);
    }

    public static boolean on(BooleanSetting setting, boolean fallback) {
        return setting == null ? fallback : setting.isValue();
    }

    public static float value(SliderSettings setting, float fallback) {
        return setting == null ? fallback : setting.getValue();
    }

    public static int opaqueOf(ColorSetting setting, int fallback) {
        return setting == null ? fallback : setting.getColorNoAlpha();
    }

    public static float sweep(long periodMs) {
        return (System.currentTimeMillis() % periodMs) / (float) periodMs;
    }
}
