package axelotol.modules.module.script;

import axelotol.modules.module.ScriptModule;
import org.mozilla.javascript.NativeJavaObject;
import org.mozilla.javascript.Scriptable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ScriptDebugApi {
    private final ScriptModule owner;
    private final Map<String, String> watches = new LinkedHashMap<>();
    private final Map<String, Long> timers = new LinkedHashMap<>();

    public ScriptDebugApi(ScriptModule owner) {
        this.owner = owner;
    }

    public void watch(String name, Object value) {
        if (name != null) watches.put(name, text(value));
    }

    public List<String> watches() {
        List<String> rows = new ArrayList<>();
        watches.forEach((name, value) -> rows.add(name + ": " + value));
        return rows;
    }

    public void unwatch(String name) {
        watches.remove(name);
    }

    public void clear() {
        watches.clear();
        timers.clear();
    }

    public void time(String label) {
        timers.put(label == null ? "" : label, System.nanoTime());
    }

    public double timeEnd(String label) {
        Long start = timers.remove(label == null ? "" : label);
        if (start == null) return -1;
        double ms = (System.nanoTime() - start) / 1.0E6;
        ScriptConsole.info(owner.getName() + " " + label + " = " + String.format(Locale.ROOT, "%.3f ms", ms));
        return ms;
    }

    public double measure(org.mozilla.javascript.Function body, int repeats) {
        if (body == null) return -1;
        int count = Math.max(1, Math.min(10000, repeats));
        long start = System.nanoTime();
        for (int i = 0; i < count; i++) owner.fire(body, i);
        return (System.nanoTime() - start) / 1.0E6 / count;
    }

    public String type(Object value) {
        if (value == null) return "null";
        Object unwrapped = unwrap(value);
        if (unwrapped == null) return "null";
        if (unwrapped instanceof Scriptable scriptable) return scriptable.getClassName();
        return unwrapped.getClass().getSimpleName();
    }

    public List<String> keys(Object value) {
        List<String> names = new ArrayList<>();
        if (value instanceof Scriptable scriptable) {
            for (Object id : scriptable.getIds()) names.add(String.valueOf(id));
        } else if (value != null) {
            for (var method : unwrap(value).getClass().getMethods()) {
                if (method.getDeclaringClass() == Object.class || names.contains(method.getName())) continue;
                names.add(method.getName());
            }
        }
        return names;
    }

    public String dump(Object value) {
        return owner.stringifyJson(value);
    }

    public void log(Object value) {
        ScriptConsole.info(owner.getName() + " " + text(value));
    }

    public void error(Object value) {
        ScriptConsole.error(owner.getName() + " " + text(value));
    }

    public boolean check(boolean condition, String message) {
        if (!condition) ScriptConsole.error(owner.getName() + " check failed: " + message);
        return condition;
    }

    public List<String> console(int limit) {
        List<ScriptConsole.Line> lines = ScriptConsole.lines();
        List<String> rows = new ArrayList<>();
        int from = limit <= 0 ? 0 : Math.max(0, lines.size() - limit);
        for (int i = from; i < lines.size(); i++) rows.add(lines.get(i).kind + " " + lines.get(i).text);
        return rows;
    }

    public List<String> timings() {
        List<String> rows = new ArrayList<>();
        for (ScriptProfiler.Sample sample : ScriptProfiler.snapshot()) {
            rows.add(sample.name + " " + String.format(Locale.ROOT, "%.3f ms", sample.ms));
        }
        return rows;
    }

    public double memory() {
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / 1048576.0;
    }

    public int errors() {
        return owner.getRuntimeErrors();
    }

    private String text(Object value) {
        Object unwrapped = unwrap(value);
        if (unwrapped == null) return "null";
        if (unwrapped instanceof Double number && number == Math.floor(number) && !number.isInfinite()) {
            return String.valueOf(number.longValue());
        }
        return String.valueOf(unwrapped);
    }

    private static Object unwrap(Object value) {
        return value instanceof NativeJavaObject java ? java.unwrap() : value;
    }
}
