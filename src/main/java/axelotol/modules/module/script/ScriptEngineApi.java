package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import axelotol.AxelotolClient;
import axelotol.modules.module.ModuleRepository;
import axelotol.modules.module.ScriptManager;
import axelotol.modules.module.ScriptModule;
import axelotol.util.timer.TimerManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScriptEngineApi {
    private static final long START_TIME = System.currentTimeMillis();

    public double timer() {
        return TimerManager.getTimer();
    }

    public void setTimer(double factor) {
        TimerManager.setTimer((float) Math.max(0.05, Math.min(20.0, factor)));
    }

    public void resetTimer() {
        TimerManager.reset();
    }

    public List<Map<String, Object>> scripts() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (ScriptModule mod : ScriptManager.getInstance().getScripts()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", mod.getName());
            m.put("file", mod.getFileName());
            m.put("category", mod.getCategory().name());
            m.put("enabled", mod.isScriptEnabled());
            m.put("active", mod.isState());
            m.put("cpuMs", mod.getCpuMs());
            m.put("handlers", mod.handlerCount());
            m.put("error", mod.getCompileError() == null ? "" : mod.getCompileError());
            out.add(m);
        }
        return out;
    }

    public boolean isLoaded(String name) {
        return find(name) != null;
    }

    public boolean enableScript(String name) {
        ScriptModule mod = find(name);
        if (mod == null || !mod.isScriptEnabled() || mod.getCompileError() != null) return false;
        mod.setState(true);
        return true;
    }

    public boolean disableScript(String name) {
        ScriptModule mod = find(name);
        if (mod == null) return false;
        mod.setState(false);
        return true;
    }

    public boolean toggleScript(String name) {
        ScriptModule mod = find(name);
        if (mod == null || !mod.isScriptEnabled() || mod.getCompileError() != null) return false;
        mod.switchState();
        return mod.isState();
    }

    public boolean reloadScript(String name) {
        ScriptModule mod = find(name);
        ModuleRepository repo = repo();
        if (mod == null || repo == null) return false;
        return ScriptManager.getInstance().reloadScript(repo, mod.getFileName());
    }

    public void reloadAll() {
        ModuleRepository repo = repo();
        if (repo != null) ScriptManager.getInstance().reloadScripts(repo);
    }

    public String eval(String code) {
        try {
            return ScriptEngine.evalStandalone(code);
        } catch (Exception e) {
            return "ERR: " + ScriptEngine.describe(e);
        }
    }

    public String evalIn(String scriptName, String code) {
        ScriptModule mod = find(scriptName);
        if (mod == null) return "ERR: script not found";
        try {
            return mod.evalInScope(code);
        } catch (Exception e) {
            return "ERR: " + ScriptEngine.describe(e);
        }
    }

    public long memoryUsedMb() {
        Runtime rt = Runtime.getRuntime();
        return (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
    }

    public long memoryMaxMb() {
        return Runtime.getRuntime().maxMemory() / (1024L * 1024L);
    }

    public int fps() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc == null ? 0 : mc.getCurrentFps();
    }

    public long uptimeMs() {
        return System.currentTimeMillis() - START_TIME;
    }

    public String platform() {
        return System.getProperty("os.name", "unknown");
    }

    public int threads() {
        return Thread.activeCount();
    }

    public Class<?> javaClass(String className) {
        if (className == null || className.isBlank()) return null;
        try {
            return Class.forName(className);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    private static ScriptModule find(String name) {
        return ScriptManager.getInstance().find(name);
    }

    private static ModuleRepository repo() {
        AxelotolClient client = AxelotolClient.getInstance();
        return client == null || client.getCore() == null ? null : client.getCore().getModuleRepository();
    }
}
