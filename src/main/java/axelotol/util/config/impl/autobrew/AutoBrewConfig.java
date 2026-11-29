package axelotol.util.config.impl.autobrew;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.util.math.BlockPos;
import axelotol.util.autobrew.AutoBrewRepository;
import axelotol.util.autobrew.AutoBrewRepository.LocationType;
import axelotol.util.config.storage.JsonStore;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.unit.JsonConfigUnit;

import java.util.List;

public final class AutoBrewConfig extends JsonConfigUnit {

    private static AutoBrewConfig instance;

    private AutoBrewConfig() {
        super("autobrew", "Точки автоварки", AxelotolPaths.data("autobrew.json"));
    }

    public static synchronized AutoBrewConfig getInstance() {
        if (instance == null) {
            instance = new AutoBrewConfig();
            instance.load();
        }
        return instance;
    }

    @Override
    public JsonElement export() {
        AutoBrewRepository repository = AutoBrewRepository.getInstance();
        JsonObject root = new JsonObject();
        for (LocationType type : LocationType.values()) {
            JsonArray array = new JsonArray();
            List<BlockPos> positions = repository.getList(type);
            if (positions != null) {
                for (BlockPos pos : positions) {
                    if (pos == null) {
                        continue;
                    }
                    JsonObject entry = new JsonObject();
                    entry.addProperty("x", pos.getX());
                    entry.addProperty("y", pos.getY());
                    entry.addProperty("z", pos.getZ());
                    array.add(entry);
                }
            }
            root.add(type.getKey(), array);
        }
        return root;
    }

    @Override
    public void apply(JsonElement element) {
        if (element == null || !element.isJsonObject()) {
            return;
        }
        JsonObject root = element.getAsJsonObject();
        AutoBrewRepository repository = AutoBrewRepository.getInstance();
        repository.clearAll();
        for (LocationType type : LocationType.values()) {
            JsonArray array = JsonStore.optArray(root, type.getKey());
            if (array == null) {
                continue;
            }
            for (JsonElement entry : array) {
                if (!entry.isJsonObject()) {
                    continue;
                }
                JsonObject object = entry.getAsJsonObject();
                repository.addLocation(type, new BlockPos(
                        JsonStore.optInt(object, "x", 0),
                        JsonStore.optInt(object, "y", 0),
                        JsonStore.optInt(object, "z", 0)), null);
            }
        }
    }

    @Override
    public void reset() {
        AutoBrewRepository.getInstance().clearAll();
        markDirty();
    }
}
