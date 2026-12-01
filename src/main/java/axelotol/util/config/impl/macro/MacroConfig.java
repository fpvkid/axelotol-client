package axelotol.util.config.impl.macro;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import axelotol.util.config.storage.JsonStore;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.storage.StorageLog;
import axelotol.util.config.unit.JsonConfigUnit;
import axelotol.util.repository.macro.Macro;
import axelotol.util.repository.macro.MacroRepository;

import java.util.ArrayList;
import java.util.List;

public final class MacroConfig extends JsonConfigUnit {

    private static MacroConfig instance;

    private MacroConfig() {
        super("macros", "Макросы", AxelotolPaths.data("macros.json"));
    }

    public static synchronized MacroConfig getInstance() {
        if (instance == null) {
            instance = new MacroConfig();
        }
        return instance;
    }

    @Override
    public JsonElement export() {
        JsonArray array = new JsonArray();
        for (Macro macro : MacroRepository.getInstance().getMacroList()) {
            if (macro == null) {
                continue;
            }
            JsonObject object = new JsonObject();
            object.addProperty("name", macro.name());
            object.addProperty("message", macro.message());
            object.addProperty("key", macro.key());
            object.addProperty("letterByLetter", macro.letterByLetter());
            object.addProperty("speed", macro.speed());
            array.add(object);
        }
        return array;
    }

    @Override
    public void apply(JsonElement element) {
        if (element == null || !element.isJsonArray()) {
            return;
        }
        List<Macro> macros = new ArrayList<>();
        int skipped = 0;
        for (JsonElement entry : element.getAsJsonArray()) {
            if (!entry.isJsonObject()) {
                skipped++;
                continue;
            }
            JsonObject object = entry.getAsJsonObject();
            String name = JsonStore.optString(object, "name", null);
            String message = JsonStore.optString(object, "message", null);
            if (name == null || name.isBlank() || message == null) {
                skipped++;
                continue;
            }
            macros.add(new Macro(
                    name,
                    message,
                    JsonStore.optInt(object, "key", -1),
                    JsonStore.optBoolean(object, "letterByLetter", true),
                    JsonStore.optString(object, "speed", "Средне")
            ));
        }
        if (skipped > 0) {
            StorageLog.warn("macros: пропущено повреждённых записей: " + skipped);
        }
        MacroRepository.getInstance().setMacros(macros);
    }
}
