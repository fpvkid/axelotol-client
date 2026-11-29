package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import axelotol.util.repository.way.Way;
import axelotol.util.repository.way.WayRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScriptWayApi {
    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    private static WayRepository repo() {
        return WayRepository.getInstance();
    }

    public List<Map<String, Object>> all() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Way w : repo().getWayList()) out.add(describe(w));
        return out;
    }

    public List<Map<String, Object>> forServer() {
        String srv = repo().getCurrentServer();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Way w : repo().getWayList()) {
            if (srv.isEmpty() || w.server().equalsIgnoreCase(srv)) out.add(describe(w));
        }
        return out;
    }

    public List<String> names() {
        return repo().getWayNames();
    }

    public boolean exists(String name) {
        return name != null && repo().hasWay(name);
    }

    public Map<String, Object> get(String name) {
        if (name == null) return null;
        return repo().getWay(name).map(ScriptWayApi::describe).orElse(null);
    }

    public boolean add(String name, double x, double y, double z) {
        if (name == null || name.isBlank()) return false;
        String clean = name.trim();
        if (repo().hasWay(clean)) repo().deleteWay(clean);
        repo().addWayAndSave(clean, BlockPos.ofFloored(x, y, z), repo().getCurrentServer());
        return true;
    }

    public boolean addHere(String name) {
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null) return false;
        return add(name, mc.player.getX(), mc.player.getY(), mc.player.getZ());
    }

    public boolean remove(String name) {
        if (name == null || !repo().hasWay(name)) return false;
        repo().deleteWayAndSave(name);
        return true;
    }

    public void clear() {
        repo().clearListAndSave();
    }

    public int count() {
        return repo().size();
    }

    public double distance(String name) {
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null || name == null) return -1;
        Way way = repo().getWay(name).orElse(null);
        if (way == null) return -1;
        BlockPos p = way.pos();
        return Math.sqrt(mc.player.squaredDistanceTo(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
    }

    public Map<String, Object> nearest() {
        MinecraftClient mc = mc();
        if (mc == null || mc.player == null) return null;
        String srv = repo().getCurrentServer();
        Way best = null;
        double bestDist = Double.MAX_VALUE;
        for (Way w : repo().getWayList()) {
            if (!srv.isEmpty() && !w.server().equalsIgnoreCase(srv)) continue;
            BlockPos p = w.pos();
            double d = mc.player.squaredDistanceTo(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
            if (d < bestDist) {
                bestDist = d;
                best = w;
            }
        }
        return best == null ? null : describe(best);
    }

    private static Map<String, Object> describe(Way w) {
        Map<String, Object> m = new LinkedHashMap<>();
        BlockPos p = w.pos();
        m.put("name", w.name());
        m.put("x", p.getX());
        m.put("y", p.getY());
        m.put("z", p.getZ());
        m.put("server", w.server());
        MinecraftClient mc = mc();
        double dist = mc != null && mc.player != null
                ? Math.sqrt(mc.player.squaredDistanceTo(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5))
                : -1;
        m.put("dist", dist);
        return m;
    }
}
