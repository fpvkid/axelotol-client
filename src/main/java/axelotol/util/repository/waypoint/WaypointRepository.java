package axelotol.util.repository.waypoint;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.WorldSavePath;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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

    public List<Waypoint> forCurrentWorld() {
        if (!loaded) load();
        String key = currentWorldKey();
        List<Waypoint> result = new ArrayList<>();
        for (int i = 0; i < waypoints.size(); i++) {
            Waypoint w = waypoints.get(i);
            if (w.matchesWorld(key)) {
                result.add(w);
            }
        }
        return result;
    }

    public void addOrReplace(Waypoint wp) {
        if (!loaded) load();
        waypoints.removeIf(w -> w.name().equalsIgnoreCase(wp.name()) && sameWorld(w.worldKey(), wp.worldKey()));
        waypoints.add(wp);
        save();
    }

    public void remove(String name) {
        remove(name, currentWorldKey());
    }

    public void remove(String name, String worldKey) {
        if (!loaded) load();
        if (waypoints.removeIf(w -> w.name().equalsIgnoreCase(name) && sameWorld(w.worldKey(), worldKey))) {
            save();
        }
    }

    public void toggle(String name) {
        toggle(name, currentWorldKey());
    }

    public void toggle(String name, String worldKey) {
        if (!loaded) load();
        for (int i = 0; i < waypoints.size(); i++) {
            Waypoint w = waypoints.get(i);
            if (w.name().equalsIgnoreCase(name) && sameWorld(w.worldKey(), worldKey)) {
                waypoints.set(i, w.withEnabled(!w.enabled()));
                save();
                return;
            }
        }
    }

    public void clearTemporary() {
        if (!loaded) load();
        String key = currentWorldKey();
        if (waypoints.removeIf(w -> w.temporary() && w.matchesWorld(key))) {
            save();
        }
    }

    public static boolean sameWorld(String a, String b) {
        if (a == null || a.isBlank() || b == null || b.isBlank()) return true;
        return a.equalsIgnoreCase(b);
    }

    public static String currentWorldKey() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.world == null) return "global";
        try {
            if (mc.isInSingleplayer() && mc.getServer() != null) {
                Path root = mc.getServer().getSavePath(WorldSavePath.ROOT);
                if (root != null && root.normalize().getFileName() != null) {
                    return "sp:" + root.normalize().getFileName().toString().toLowerCase(Locale.ROOT);
                }
                return "sp:" + mc.getServer().getSaveProperties().getLevelName().toLowerCase(Locale.ROOT);
            }
            if (mc.getCurrentServerEntry() != null && mc.getCurrentServerEntry().address != null) {
                return "mp:" + normalizeAddress(mc.getCurrentServerEntry().address);
            }
            if (mc.getNetworkHandler() != null && mc.getNetworkHandler().getServerInfo() != null
                    && mc.getNetworkHandler().getServerInfo().address != null) {
                return "mp:" + normalizeAddress(mc.getNetworkHandler().getServerInfo().address);
            }
        } catch (Throwable ignored) {
        }
        return "global";
    }

    private static String normalizeAddress(String addr) {
        String s = addr.trim().toLowerCase(Locale.ROOT);
        if (s.endsWith(":25565")) {
            s = s.substring(0, s.length() - 6);
        }
        return s;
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
