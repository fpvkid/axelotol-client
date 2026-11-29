package axelotol.util.config.impl.swap;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.unit.JsonConfigUnit;
import axelotol.util.repository.swap.SwapEntry;
import axelotol.util.repository.swap.SwapProfile;
import axelotol.util.repository.swap.SwapWheel;

import java.util.ArrayList;
import java.util.List;

public final class SwapWheelConfig extends JsonConfigUnit {

    private static SwapWheelConfig instance;

    private SwapWheelConfig() {
        super("swapwheel", "Колесо свапа", AxelotolPaths.data("swap_wheel.json"));
    }

    public static synchronized SwapWheelConfig getInstance() {
        if (instance == null) {
            instance = new SwapWheelConfig();
        }
        return instance;
    }

    @Override
    public JsonElement export() {
        JsonArray array = new JsonArray();
        for (SwapEntry entry : SwapWheel.get().entries()) {
            if (entry == null) {
                array.add(JsonNull.INSTANCE);
                continue;
            }
            JsonObject object = new JsonObject();
            object.addProperty("item", entry.id());
            SwapProfile profile = entry.profile();
            if (profile != null) {
                if (profile.name() != null) object.addProperty("name", profile.name());
                if (profile.id() != null) object.addProperty("uuid", profile.id().toString());
                if (profile.texture() != null) object.addProperty("texture", profile.texture());
            }
            array.add(object);
        }
        JsonObject root = new JsonObject();
        root.add("slots", array);
        root.addProperty("quick", SwapWheel.get().quickSlot());
        return root;
    }

    @Override
    public void apply(JsonElement element) {
        if (element == null) return;
        JsonArray array;
        int quick = 0;
        if (element.isJsonArray()) array = element.getAsJsonArray();
        else if (element.isJsonObject() && element.getAsJsonObject().get("slots") instanceof JsonArray slots) {
            array = slots;
            quick = axelotol.util.config.storage.JsonStore.optInt(element.getAsJsonObject(), "quick", 0);
        } else return;
        List<SwapEntry> entries = new ArrayList<>();
        for (JsonElement raw : array) {
            if (raw.isJsonPrimitive()) {
                entries.add(SwapEntry.parse(raw.getAsString(), null, null, null));
            } else if (raw.isJsonObject()) {
                JsonObject object = raw.getAsJsonObject();
                entries.add(SwapEntry.parse(str(object, "item"), str(object, "name"),
                        str(object, "uuid"), str(object, "texture")));
            } else entries.add(null);
        }
        SwapWheel.get().apply(entries, quick);
    }

    @Override
    public void reset() {
        SwapWheel.get().apply(new ArrayList<>(), 0);
        markDirty();
    }

    private static String str(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
    }
}
