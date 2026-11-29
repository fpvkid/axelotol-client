package axelotol.modules.module.script;

import axelotol.modules.module.ScriptModule;
import org.mozilla.javascript.Function;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScriptCommandsApi {
    private final ScriptModule owner;

    public ScriptCommandsApi(ScriptModule owner) {
        this.owner = owner;
    }

    public boolean register(String name, Function handler) {
        return ScriptCommandRegistry.register(owner, name, "", handler);
    }

    public boolean register(String name, String description, Function handler) {
        return ScriptCommandRegistry.register(owner, name, description, handler);
    }

    public boolean unregister(String name) {
        return ScriptCommandRegistry.unregister(owner, name);
    }

    public int unregisterAll() {
        return ScriptCommandRegistry.unregisterOwner(owner);
    }

    public boolean exists(String name) {
        return ScriptCommandRegistry.has(name);
    }

    public List<Map<String, String>> list() {
        List<Map<String, String>> out = new ArrayList<>();
        for (ScriptCommandRegistry.Entry entry : ScriptCommandRegistry.all()) {
            Map<String, String> row = new LinkedHashMap<>();
            row.put("name", entry.name());
            row.put("description", entry.description());
            row.put("owner", entry.owner().getName());
            out.add(row);
        }
        return out;
    }
}
