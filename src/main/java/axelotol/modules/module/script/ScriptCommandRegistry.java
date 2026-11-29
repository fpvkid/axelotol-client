package axelotol.modules.module.script;

import axelotol.modules.module.ScriptModule;
import org.mozilla.javascript.Function;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ScriptCommandRegistry {
    public record Entry(String name, String description, ScriptModule owner, Function handler) {
    }

    private static final Map<String, Entry> COMMANDS = new LinkedHashMap<>();

    private ScriptCommandRegistry() {
    }

    public static synchronized boolean register(ScriptModule owner, String name, String description, Function handler) {
        if (owner == null || name == null || handler == null) return false;
        String key = normalize(name);
        if (key.isEmpty()) return false;
        COMMANDS.put(key, new Entry(key, description == null ? "" : description.trim(), owner, handler));
        return true;
    }

    public static synchronized boolean unregister(ScriptModule owner, String name) {
        if (name == null) return false;
        String key = normalize(name);
        Entry existing = COMMANDS.get(key);
        if (existing == null || (owner != null && existing.owner() != owner)) return false;
        COMMANDS.remove(key);
        return true;
    }

    public static synchronized int unregisterOwner(ScriptModule owner) {
        if (owner == null) return 0;
        int removed = 0;
        var iterator = COMMANDS.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue().owner() == owner) {
                iterator.remove();
                removed++;
            }
        }
        return removed;
    }

    public static boolean dispatch(String token, String rawInput) {
        if (token == null || token.isBlank()) return false;
        Entry entry;
        synchronized (ScriptCommandRegistry.class) {
            entry = COMMANDS.get(normalize(token));
        }
        if (entry == null || !entry.owner().isState() || !entry.owner().isHealthy()) return false;
        String trimmed = rawInput == null ? "" : rawInput.trim();
        int space = trimmed.indexOf(' ');
        String tail = space < 0 ? "" : trimmed.substring(space + 1).trim();
        String[] args = tail.isEmpty() ? new String[0] : tail.split("\\s+");
        entry.owner().fire(entry.handler(), args, tail);
        return true;
    }

    public static synchronized List<Entry> all() {
        return new ArrayList<>(COMMANDS.values());
    }

    public static synchronized List<String> names() {
        return new ArrayList<>(COMMANDS.keySet());
    }

    public static synchronized boolean has(String name) {
        return name != null && COMMANDS.containsKey(normalize(name));
    }

    private static String normalize(String name) {
        String s = name.trim().toLowerCase(Locale.ROOT);
        while (s.startsWith(".") || s.startsWith("/")) s = s.substring(1);
        return s.trim();
    }
}
