package axelotol.util.repository.waypoint;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class WaypointRepository {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type LIST_TYPE = new TypeToken<List<Waypoint>>() {}.getType();
    private static WaypointRepository instance;

    private final List<Waypoint> waypoints = new ArrayList<>();
    private boolean loaded;

    private WaypointRepository() {}

    public static WaypointRepository getInstance() {
        if (instance == null) {
            instance = new WaypointRepository();
            instance.load();
        }
        return instance;
    }

    public List<Waypoint> all() {
        if (!loaded) load();
        return waypoints;
    }

    public void addOrReplace(Waypoint wp) {
        if (!loaded) load();
        waypoints.removeIf(w -> w.name().equalsIgnoreCase(wp.name()));
        waypoints.add(wp);
        save();
    }

    public void remove(String name) {
        if (!loaded) load();
        if (waypoints.removeIf(w -> w.name().equalsIgnoreCase(name))) {
            save();
        }
    }

    public void toggle(String name) {
        if (!loaded) load();
        for (int i = 0; i < waypoints.size(); i++) {
            Waypoint w = waypoints.get(i);
            if (w.name().equalsIgnoreCase(name)) {
                waypoints.set(i, w.withEnabled(!w.enabled()));
                save();
                return;
            }
        }
    }

    public void clearTemporary() {
        if (!loaded) load();
        if (waypoints.removeIf(Waypoint::temporary)) {
            save();
        }
    }

    public static String currentDimension() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.world == null) return "overworld";
        return mc.world.getRegistryKey().getValue().getPath();
    }

    public static String formatDimension(String dim) {
        if (dim == null) return "Мир";
        return switch (dim) {
            case "the_nether" -> "Ад";
            case "the_end" -> "Энд";
            default -> "Мир";
        };
    }

    private File storageFile() {
        MinecraftClient mc = MinecraftClient.getInstance();
        File root = mc != null ? mc.runDirectory : new File(".");
        File dir = new File(root, "axelotol");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "waypoints.json");
    }

    public void load() {
        loaded = true;
        File file = storageFile();
        if (!file.exists()) return;
        try (FileReader reader = new FileReader(file, StandardCharsets.UTF_8)) {
            List<Waypoint> list = GSON.fromJson(reader, LIST_TYPE);
            waypoints.clear();
            if (list != null) {
                waypoints.addAll(list);
            }
        } catch (Exception ignored) {
        }
    }

    public void save() {
        File file = storageFile();
        try (FileWriter writer = new FileWriter(file, StandardCharsets.UTF_8)) {
            GSON.toJson(waypoints, LIST_TYPE, writer);
        } catch (Exception ignored) {
        }
    }
}
