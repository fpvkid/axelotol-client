package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ScriptKeysApi {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final Map<String, Integer> NAMED = new LinkedHashMap<>();

    static {
        for (char c = 'A'; c <= 'Z'; c++) NAMED.put(String.valueOf(c), GLFW.GLFW_KEY_A + (c - 'A'));
        for (char c = '0'; c <= '9'; c++) NAMED.put(String.valueOf(c), GLFW.GLFW_KEY_0 + (c - '0'));
        NAMED.put("SPACE", GLFW.GLFW_KEY_SPACE);
        NAMED.put("ENTER", GLFW.GLFW_KEY_ENTER);
        NAMED.put("TAB", GLFW.GLFW_KEY_TAB);
        NAMED.put("ESCAPE", GLFW.GLFW_KEY_ESCAPE);
        NAMED.put("SHIFT", GLFW.GLFW_KEY_LEFT_SHIFT);
        NAMED.put("RSHIFT", GLFW.GLFW_KEY_RIGHT_SHIFT);
        NAMED.put("CONTROL", GLFW.GLFW_KEY_LEFT_CONTROL);
        NAMED.put("RCONTROL", GLFW.GLFW_KEY_RIGHT_CONTROL);
        NAMED.put("ALT", GLFW.GLFW_KEY_LEFT_ALT);
        NAMED.put("RALT", GLFW.GLFW_KEY_RIGHT_ALT);
        NAMED.put("UP", GLFW.GLFW_KEY_UP);
        NAMED.put("DOWN", GLFW.GLFW_KEY_DOWN);
        NAMED.put("LEFT", GLFW.GLFW_KEY_LEFT);
        NAMED.put("RIGHT", GLFW.GLFW_KEY_RIGHT);
        NAMED.put("DELETE", GLFW.GLFW_KEY_DELETE);
        NAMED.put("BACKSPACE", GLFW.GLFW_KEY_BACKSPACE);
        NAMED.put("INSERT", GLFW.GLFW_KEY_INSERT);
        NAMED.put("HOME", GLFW.GLFW_KEY_HOME);
        NAMED.put("END", GLFW.GLFW_KEY_END);
        NAMED.put("PAGEUP", GLFW.GLFW_KEY_PAGE_UP);
        NAMED.put("PAGEDOWN", GLFW.GLFW_KEY_PAGE_DOWN);
        NAMED.put("CAPS", GLFW.GLFW_KEY_CAPS_LOCK);
        NAMED.put("GRAVE", GLFW.GLFW_KEY_GRAVE_ACCENT);
        NAMED.put("MINUS", GLFW.GLFW_KEY_MINUS);
        NAMED.put("EQUAL", GLFW.GLFW_KEY_EQUAL);
        NAMED.put("LBRACKET", GLFW.GLFW_KEY_LEFT_BRACKET);
        NAMED.put("RBRACKET", GLFW.GLFW_KEY_RIGHT_BRACKET);
        NAMED.put("SEMICOLON", GLFW.GLFW_KEY_SEMICOLON);
        NAMED.put("APOSTROPHE", GLFW.GLFW_KEY_APOSTROPHE);
        NAMED.put("COMMA", GLFW.GLFW_KEY_COMMA);
        NAMED.put("PERIOD", GLFW.GLFW_KEY_PERIOD);
        NAMED.put("SLASH", GLFW.GLFW_KEY_SLASH);
        NAMED.put("BACKSLASH", GLFW.GLFW_KEY_BACKSLASH);
        for (int i = 1; i <= 12; i++) NAMED.put("F" + i, GLFW.GLFW_KEY_F1 + (i - 1));
        for (int i = 0; i <= 9; i++) NAMED.put("NUM" + i, GLFW.GLFW_KEY_KP_0 + i);
        NAMED.put("NUMADD", GLFW.GLFW_KEY_KP_ADD);
        NAMED.put("NUMSUB", GLFW.GLFW_KEY_KP_SUBTRACT);
        NAMED.put("NUMENTER", GLFW.GLFW_KEY_KP_ENTER);
    }

    public int code(String name) {
        if (name == null || name.isBlank()) return GLFW.GLFW_KEY_UNKNOWN;
        Integer direct = NAMED.get(name.trim().toUpperCase(Locale.ROOT));
        return direct == null ? GLFW.GLFW_KEY_UNKNOWN : direct;
    }

    public String name(int code) {
        for (Map.Entry<String, Integer> entry : NAMED.entrySet()) {
            if (entry.getValue() == code) return entry.getKey();
        }
        return "UNKNOWN";
    }

    public boolean isPressed(int code) {
        try {
            return GLFW.glfwGetKey(MC.getWindow().getHandle(), code) == GLFW.GLFW_PRESS;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public boolean isPressed(String name) {
        return isPressed(code(name));
    }

    public boolean mouse(int button) {
        try {
            return GLFW.glfwGetMouseButton(MC.getWindow().getHandle(), button) == GLFW.GLFW_PRESS;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public boolean shift() {
        return isPressed(GLFW.GLFW_KEY_LEFT_SHIFT) || isPressed(GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    public boolean ctrl() {
        return isPressed(GLFW.GLFW_KEY_LEFT_CONTROL) || isPressed(GLFW.GLFW_KEY_RIGHT_CONTROL);
    }

    public boolean alt() {
        return isPressed(GLFW.GLFW_KEY_LEFT_ALT) || isPressed(GLFW.GLFW_KEY_RIGHT_ALT);
    }

    public boolean bound(String binding) {
        KeyBinding key = binding(binding);
        return key != null && key.isPressed();
    }

    public int bindCode(String binding) {
        KeyBinding key = binding(binding);
        return key == null ? GLFW.GLFW_KEY_UNKNOWN : key.getDefaultKey().getCode();
    }

    public boolean typing() {
        return MC.currentScreen != null;
    }

    public int event(Object keyEvent) {
        return keyEvent instanceof axelotol.events.impl.KeyEvent event ? event.key() : GLFW.GLFW_KEY_UNKNOWN;
    }

    public boolean down(Object keyEvent, String name) {
        return keyEvent instanceof axelotol.events.impl.KeyEvent event && event.isKeyDown(code(name));
    }

    public boolean released(Object keyEvent, String name) {
        return keyEvent instanceof axelotol.events.impl.KeyEvent event && event.isKeyReleased(code(name));
    }

    public List<String> names() {
        return new ArrayList<>(NAMED.keySet());
    }

    static KeyBinding binding(String name) {
        if (name == null || MC.options == null) return null;
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "forward", "w" -> MC.options.forwardKey;
            case "back", "s" -> MC.options.backKey;
            case "left", "a" -> MC.options.leftKey;
            case "right", "d" -> MC.options.rightKey;
            case "jump", "space" -> MC.options.jumpKey;
            case "sneak", "shift" -> MC.options.sneakKey;
            case "sprint", "ctrl" -> MC.options.sprintKey;
            case "use", "right_click" -> MC.options.useKey;
            case "attack", "left_click" -> MC.options.attackKey;
            case "drop" -> MC.options.dropKey;
            case "inventory" -> MC.options.inventoryKey;
            case "swap" -> MC.options.swapHandsKey;
            default -> null;
        };
    }
}
