package axelotol.modules.module.script;

import axelotol.modules.module.ScriptModule;
import org.mozilla.javascript.Function;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;

public final class ScriptBus {
    private record Listener(ScriptModule owner, Function handler) {
    }

    private static final Map<String, List<Listener>> LISTENERS = new LinkedHashMap<>();
    private static final Map<String, Object> STATE = new LinkedHashMap<>();

    private ScriptBus() {
    }

    public static synchronized void on(ScriptModule owner, String topic, Function handler) {
        if (owner == null || topic == null || handler == null) return;
        String key = topic.trim().toLowerCase(Locale.ROOT);
        List<Listener> listeners = new ArrayList<>(LISTENERS.getOrDefault(key, List.of()));
        listeners.add(new Listener(owner, handler));
        LISTENERS.put(key, List.copyOf(listeners));
    }

    public static synchronized void off(ScriptModule owner) {
        var iterator = LISTENERS.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            List<Listener> listeners = entry.getValue().stream().filter(listener -> listener.owner() != owner).toList();
            if (listeners.isEmpty()) iterator.remove();
            else if (listeners.size() != entry.getValue().size()) entry.setValue(listeners);
        }
    }

    public static synchronized void off(ScriptModule owner, String topic) {
        if (topic == null) {
            off(owner);
            return;
        }
        String key = topic.trim().toLowerCase(Locale.ROOT);
        List<Listener> current = LISTENERS.get(key);
        if (current == null) return;
        List<Listener> listeners = current.stream().filter(listener -> listener.owner() != owner).toList();
        if (listeners.isEmpty()) LISTENERS.remove(key);
        else LISTENERS.put(key, listeners);
    }

    public static int emit(String topic, Object payload) {
        if (topic == null) return 0;
        String key = topic.trim().toLowerCase(Locale.ROOT);
        List<Listener> snapshot;
        synchronized (ScriptBus.class) {
            snapshot = LISTENERS.get(key);
        }
        if (snapshot == null) return 0;
        int delivered = 0;
        for (Listener listener : snapshot) {
            if (!listener.owner().isState()) continue;
            listener.owner().fire(listener.handler(), payload);
            delivered++;
        }
        return delivered;
    }

    public static synchronized List<String> topics() {
        List<String> names = new ArrayList<>(LISTENERS.keySet());
        Collections.sort(names);
        return names;
    }

    public static synchronized void set(String key, Object value) {
        if (key == null) return;
        if (value == null) STATE.remove(key);
        else STATE.put(key, value);
    }

    public static synchronized Object get(String key) {
        return key == null ? null : STATE.get(key);
    }

    public static synchronized boolean has(String key) {
        return key != null && STATE.containsKey(key);
    }

    public static synchronized List<String> keys() {
        return new ArrayList<>(STATE.keySet());
    }

    public static synchronized void clear() {
        STATE.clear();
    }
}
