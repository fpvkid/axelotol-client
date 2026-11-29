package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import axelotol.events.impl.KeyEvent;
import axelotol.modules.module.ScriptModule;
import org.lwjgl.glfw.GLFW;
import org.mozilla.javascript.Function;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScriptMacroApi {
    private record Binding(int code, Function onDown, Function onUp) {
    }

    private static final ScriptKeysApi KEYS = new ScriptKeysApi();
    private final ScriptModule owner;
    private final Map<Integer, Binding> bindings = new LinkedHashMap<>();

    public ScriptMacroApi(ScriptModule owner) {
        this.owner = owner;
    }

    public boolean bind(String keyName, Function fn) {
        int code = KEYS.code(keyName);
        if (code == GLFW.GLFW_KEY_UNKNOWN || fn == null) return false;
        synchronized (bindings) {
            bindings.put(code, new Binding(code, fn, null));
        }
        return true;
    }

    public boolean hold(String keyName, Function onDown, Function onUp) {
        int code = KEYS.code(keyName);
        if (code == GLFW.GLFW_KEY_UNKNOWN || (onDown == null && onUp == null)) return false;
        synchronized (bindings) {
            bindings.put(code, new Binding(code, onDown, onUp));
        }
        return true;
    }

    public boolean unbind(String keyName) {
        int code = KEYS.code(keyName);
        synchronized (bindings) {
            return bindings.remove(code) != null;
        }
    }

    public List<String> boundKeys() {
        List<String> out = new ArrayList<>();
        synchronized (bindings) {
            for (Integer code : bindings.keySet()) out.add(KEYS.name(code));
        }
        return out;
    }

    public void clear() {
        synchronized (bindings) {
            bindings.clear();
        }
    }

    public String clipboardGet() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) return "";
        String text = GLFW.glfwGetClipboardString(mc.getWindow().getHandle());
        return text == null ? "" : text;
    }

    public void clipboardSet(Object text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) return;
        GLFW.glfwSetClipboardString(mc.getWindow().getHandle(), text == null ? "" : text.toString());
    }

    public void onKey(KeyEvent event) {
        if (event == null || event.screen() != null) return;
        Binding binding;
        synchronized (bindings) {
            binding = bindings.get(event.key());
        }
        if (binding == null) return;
        if (event.action() == GLFW.GLFW_PRESS && binding.onDown() != null) {
            owner.fire(binding.onDown(), KEYS.name(event.key()));
        } else if (event.action() == GLFW.GLFW_RELEASE && binding.onUp() != null) {
            owner.fire(binding.onUp(), KEYS.name(event.key()));
        }
    }
}
