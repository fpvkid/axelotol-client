package axelotol.util.config.impl.way;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.util.math.BlockPos;
import axelotol.util.config.storage.JsonStore;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.storage.StorageLog;
import axelotol.util.config.unit.JsonConfigUnit;
import axelotol.util.repository.way.Way;
import axelotol.util.repository.way.WayRepository;

import java.util.ArrayList;
import java.util.List;

public final class WayConfig extends JsonConfigUnit {

    private static WayConfig instance;

    private WayConfig() {
        super("waypoints", "Точки на карте", AxelotolPaths.data("waypoints.json"));
    }

    public static synchronized WayConfig getInstance() {
        if (instance == null) {
            instance = new WayConfig();
        }
        return instance;
    }

    @Override
    public JsonElement export() {
        JsonArray array = new JsonArray();
        for (Way way : WayRepository.getInstance().getWayList()) {
            if (way == null || way.pos() == null) {
                continue;
            }
            JsonObject object = new JsonObject();
            object.addProperty("name", way.name());
            object.addProperty("x", way.pos().getX());
            object.addProperty("y", way.pos().getY());
            object.addProperty("z", way.pos().getZ());
            object.addProperty("server", way.server() == null ? "" : way.server());
            array.add(object);
        }
        return array;
    }

    @Override
    public void apply(JsonElement element) {
        if (element == null || !element.isJsonArray()) {
            return;
        }
        List<Way> ways = new ArrayList<>();
        int skipped = 0;
        for (JsonElement entry : element.getAsJsonArray()) {
            if (!entry.isJsonObject()) {
                skipped++;
                continue;
            }
            JsonObject object = entry.getAsJsonObject();
            String name = JsonStore.optString(object, "name", null);
            if (name == null || name.isBlank()) {
                skipped++;
                continue;
            }
            int x = JsonStore.optInt(object, "x", 0);
            int y = JsonStore.optInt(object, "y", 0);
            int z = JsonStore.optInt(object, "z", 0);
            String server = WayRepository.normalizeServerAddress(JsonStore.optString(object, "server", ""));
            ways.add(new Way(name, new BlockPos(x, y, z), server));
        }
        if (skipped > 0) {
            StorageLog.warn("waypoints: пропущено повреждённых записей: " + skipped);
        }
        WayRepository.getInstance().setWays(ways);
    }

    @Override
    public boolean partOfProfile() {
        return false;
    }
}
