package axelotol.modules.module.script;

import axelotol.modules.module.ScriptModule;
import org.mozilla.javascript.Function;

import java.util.List;

public final class ScriptBusApi {
    private final ScriptModule owner;

    public ScriptBusApi(ScriptModule owner) {
        this.owner = owner;
    }

    public void on(String topic, Function handler) {
        ScriptBus.on(owner, topic, handler);
    }

    public void off(String topic) {
        ScriptBus.off(owner, topic);
    }

    public int emit(String topic, Object payload) {
        return ScriptBus.emit(topic, payload);
    }

    public List<String> topics() {
        return ScriptBus.topics();
    }

    public void set(String key, Object value) {
        ScriptBus.set(key, value);
    }

    public Object get(String key) {
        return ScriptBus.get(key);
    }

    public boolean has(String key) {
        return ScriptBus.has(key);
    }

    public List<String> keys() {
        return ScriptBus.keys();
    }

    public void clear() {
        ScriptBus.clear();
    }
}
