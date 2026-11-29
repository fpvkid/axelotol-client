package axelotol.util.config.impl.theme;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import axelotol.modules.impl.render.Hud;
import axelotol.util.config.storage.JsonStore;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.unit.JsonConfigUnit;
import axelotol.util.theme.Palette;
import axelotol.util.theme.ThemePresets;

public final class ThemeConfig extends JsonConfigUnit {

    private static ThemeConfig instance;

    private ThemeConfig() {
        super("theme", "Тема интерфейса", AxelotolPaths.data("theme.json"));
    }

    public static synchronized ThemeConfig getInstance() {
        if (instance == null) instance = new ThemeConfig();
        return instance;
    }

    @Override
    public JsonElement export() {
        Hud hud = Hud.getInstance();
        JsonObject root = new JsonObject();
        String preset = hud != null ? hud.preset.getSelected() : ThemePresets.MICA;
        root.addProperty("preset", preset);
        root.addProperty("panelBlur", hud == null || hud.panelBlur.isValue());
        if (hud != null) {
            JsonObject colors = new JsonObject();
            colors.addProperty("accent", hud.accent.getColor());
            colors.addProperty("accentSoft", hud.accentSoft.getColor());
            colors.addProperty("surface", hud.surface.getColor());
            colors.addProperty("surfaceVariant", hud.surfaceVariant.getColor());
            colors.addProperty("outline", hud.outline.getColor());
            colors.addProperty("textPrimary", hud.textPrimary.getColor());
            colors.addProperty("textMuted", hud.textMuted.getColor());
            root.add("colors", colors);
        }
        return root;
    }

    @Override
    public void apply(JsonElement element) {
        if (element == null || !element.isJsonObject()) return;
        JsonObject root = element.getAsJsonObject();
        Hud hud = Hud.getInstance();
        if (hud == null) return;
        String preset = JsonStore.optString(root, "preset", null);
        if (preset != null && !preset.isBlank()) {
            hud.preset.selected(ThemePresets.resolve(preset));
        }
        if (root.has("panelBlur")) {
            hud.panelBlur.setValue(JsonStore.optBoolean(root, "panelBlur", true));
        }
        JsonObject colors = JsonStore.optObject(root, "colors");
        if (colors != null) {
            if (colors.has("accent")) hud.accent.setColor(colors.get("accent").getAsInt());
            if (colors.has("accentSoft")) hud.accentSoft.setColor(colors.get("accentSoft").getAsInt());
            if (colors.has("surface")) hud.surface.setColor(colors.get("surface").getAsInt());
            if (colors.has("surfaceVariant")) hud.surfaceVariant.setColor(colors.get("surfaceVariant").getAsInt());
            if (colors.has("outline")) hud.outline.setColor(colors.get("outline").getAsInt());
            if (colors.has("textPrimary")) hud.textPrimary.setColor(colors.get("textPrimary").getAsInt());
            if (colors.has("textMuted")) hud.textMuted.setColor(colors.get("textMuted").getAsInt());
        }
        Palette.refresh();
    }

    @Override
    public void reset() {
        Hud hud = Hud.getInstance();
        if (hud != null) {
            hud.preset.selected(ThemePresets.MICA);
            hud.panelBlur.setValue(true);
        }
        Palette.refresh();
        markDirty();
    }
}
