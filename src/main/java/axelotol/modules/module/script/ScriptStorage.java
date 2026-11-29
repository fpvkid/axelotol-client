package axelotol.modules.module.script;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import axelotol.util.config.storage.JsonStore;
import axelotol.util.config.storage.AxelotolPaths;
import org.mozilla.javascript.NativeArray;

import java.util.ArrayList;
import java.util.List;

public final class ScriptStorage {

    private final JsonStore store;
    private JsonObject root;

    public ScriptStorage(String scriptName) {
        AxelotolPaths.ensureDirectory(AxelotolPaths.scriptStorage());
        this.store = new JsonStore(AxelotolPaths.scriptStorage()
                .resolve(AxelotolPaths.sanitizeFileName(scriptName) + ".json"));
        reload();
    }

    public void reload() {
        JsonObject loaded = store.readObject();
        root = loaded == null ? new JsonObject() : loaded;
    }

    public boolean save() {
        return store.write(root);
    }

    public boolean has(String key) {
        return key != null && root.has(key);
    }

    public String getString(String key, String fallback) {
        return JsonStore.optString(root, key, fallback);
    }

    public double getNumber(String key, double fallback) {
        try {
            if (root.has(key) && root.get(key).isJsonPrimitive()) {
                return root.get(key).getAsDouble();
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    public boolean getBoolean(String key, boolean fallback) {
        return JsonStore.optBoolean(root, key, fallback);
    }

    public void set(String key, Object value) {
        if (key == null) {
            return;
        }
        if (value == null) {
            root.remove(key);
            return;
        }
        if (value instanceof Boolean bool) {
            root.add(key, new JsonPrimitive(bool));
            return;
        }
        if (value instanceof Number number) {
            root.add(key, new JsonPrimitive(number));
            return;
        }
        root.add(key, new JsonPrimitive(String.valueOf(value)));
    }

    public int getInt(String key, int fallback) {
        return (int) Math.round(getNumber(key, fallback));
    }

    public double inc(String key, double delta) {
        double value = getNumber(key, 0) + delta;
        set(key, value);
        return value;
    }

    public boolean toggle(String key) {
        boolean value = !getBoolean(key, false);
        set(key, value);
        return value;
    }

    public List<String> getList(String key) {
        List<String> list = new ArrayList<>();
        if (key == null || !root.has(key) || !root.get(key).isJsonArray()) {
            return list;
        }
        for (JsonElement element : root.get(key).getAsJsonArray()) {
            list.add(element.isJsonPrimitive() ? element.getAsString() : element.toString());
        }
        return list;
    }

    public void setList(String key, Object values) {
        if (key == null) {
            return;
        }
        JsonArray array = new JsonArray();
        if (values instanceof NativeArray native_) {
            for (int i = 0; i < native_.getLength(); i++) {
                Object value = native_.get(i);
                array.add(value == null ? "" : String.valueOf(value));
            }
        } else if (values instanceof Iterable<?> iterable) {
            for (Object value : iterable) {
                array.add(value == null ? "" : String.valueOf(value));
            }
        }
        root.add(key, array);
    }

    public int push(String key, Object value) {
        if (key == null) {
            return 0;
        }
        JsonArray array = root.has(key) && root.get(key).isJsonArray() ? root.get(key).getAsJsonArray() : new JsonArray();
        array.add(value == null ? "" : String.valueOf(value));
        root.add(key, array);
        return array.size();
    }

    public int size() {
        return root.size();
    }

    public void remove(String key) {
        if (key != null) {
            root.remove(key);
        }
    }

    public void clear() {
        root = new JsonObject();
    }

    public List<String> keys() {
        return new ArrayList<>(root.keySet());
    }

    public String toJson() {
        return JsonStore.GSON.toJson(root);
    }

    public void fromJson(String json) {
        try {
            JsonElement parsed = com.google.gson.JsonParser.parseString(json);
            if (parsed.isJsonObject()) {
                root = parsed.getAsJsonObject();
            }
        } catch (Exception ignored) {
        }
    }

    public java.nio.file.Path file() {
        return store.file();
    }
}
