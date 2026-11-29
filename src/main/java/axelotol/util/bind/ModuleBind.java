package axelotol.util.bind;

import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import axelotol.cmd.Chat;
import axelotol.modules.module.ModuleStructure;
import axelotol.util.IMinecraft;
import axelotol.util.lang.Lang;
import axelotol.util.render.Render2D;
import axelotol.util.render.font.Font;
import axelotol.util.string.KeyHelper;
import org.lwjgl.glfw.GLFW;

import java.util.StringJoiner;

public final class ModuleBind implements IMinecraft {
    public static final int MOD_CTRL = 1;
    public static final int MOD_SHIFT = 2;
    public static final int MOD_ALT = 4;

    private ModuleBind() {}

    public static int fromGlfwModifiers(int glfwMods) {
        int mods = 0;
        if ((glfwMods & GLFW.GLFW_MOD_CONTROL) != 0) mods |= MOD_CTRL;
        if ((glfwMods & GLFW.GLFW_MOD_SHIFT) != 0) mods |= MOD_SHIFT;
        if ((glfwMods & GLFW.GLFW_MOD_ALT) != 0) mods |= MOD_ALT;
        return mods;
    }

    public static int mergeCapturedModifiers(int eventModifiers) {
        return captureModifiers() | fromGlfwModifiers(eventModifiers);
    }

    public static boolean isModifierKey(int key) {
        return key == GLFW.GLFW_KEY_LEFT_CONTROL || key == GLFW.GLFW_KEY_RIGHT_CONTROL
                || key == GLFW.GLFW_KEY_LEFT_SHIFT || key == GLFW.GLFW_KEY_RIGHT_SHIFT
                || key == GLFW.GLFW_KEY_LEFT_ALT || key == GLFW.GLFW_KEY_RIGHT_ALT;
    }

    public static int captureModifiers() {
        long handle = mc.getWindow().getHandle();
        int mods = 0;
        if (GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS) {
            mods |= MOD_CTRL;
        }
        if (GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS) {
            mods |= MOD_SHIFT;
        }
        if (GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_ALT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_ALT) == GLFW.GLFW_PRESS) {
            mods |= MOD_ALT;
        }
        return mods;
    }

    public static boolean matchesModifiers(int key, int required, int glfwMods) {
        int own = switch (key) {
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL -> MOD_CTRL;
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> MOD_SHIFT;
            case GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT -> MOD_ALT;
            default -> 0;
        };
        return (fromGlfwModifiers(glfwMods) & ~own) == (required & ~own);
    }

    public static String formatDisplay(int key, int modifiers) {
        if (key == GLFW.GLFW_KEY_UNKNOWN || key == -1) return "";
        StringBuilder sb = new StringBuilder();
        appendPart(sb, (modifiers & MOD_CTRL) != 0, "Ctrl");
        appendPart(sb, (modifiers & MOD_SHIFT) != 0, "Shift");
        appendPart(sb, (modifiers & MOD_ALT) != 0, "Alt");
        if (!sb.isEmpty()) sb.append('+');
        sb.append(KeyHelper.getKeyName(key));
        return sb.toString();
    }

    public static void warnConflict(ModuleStructure module) {
        if (module.getType() != 1 || module.getBindModifiers() == 0) return;
        KeyInput input = new KeyInput(module.getKey(), 0, 0);
        StringJoiner actions = new StringJoiner(", ");
        for (KeyBinding binding : mc.options.allKeys) {
            if (binding.getCategory() == KeyBinding.Category.DEBUG
                    && binding != mc.options.debugOverlayKey && binding != mc.options.debugModifierKey) continue;
            if (binding.matchesKey(input)) actions.add(Text.translatable(binding.getId()).getString());
        }
        if (actions.length() == 0) return;
        Chat.warn(Lang.t("bind.priority").formatted(formatDisplay(module.getKey(), module.getBindModifiers()),
                module.getName(), actions));
    }

    private static void appendPart(StringBuilder sb, boolean enabled, String label) {
        if (!enabled) return;
        if (!sb.isEmpty()) sb.append('+');
        sb.append(label);
    }

    public static float getDisplayWidth(Font font, int key, int modifiers, float size) {
        if (key == GLFW.GLFW_KEY_UNKNOWN || key == -1) return 0f;
        float width = 0f;
        boolean needSep = false;
        width += partWidth(font, (modifiers & MOD_CTRL) != 0, "Ctrl", size, needSep);
        needSep |= (modifiers & MOD_CTRL) != 0;
        width += partWidth(font, (modifiers & MOD_SHIFT) != 0, "Shift", size, needSep);
        needSep |= (modifiers & MOD_SHIFT) != 0;
        width += partWidth(font, (modifiers & MOD_ALT) != 0, "Alt", size, needSep);
        needSep |= (modifiers & MOD_ALT) != 0;
        width += keyPartWidth(font, key, size, needSep);
        return width;
    }

    public static float drawDisplay(Font font, float x, float y, int key, int modifiers, float size, int color) {
        if (key == GLFW.GLFW_KEY_UNKNOWN || key == -1) return x;
        float cx = x;
        boolean needSep = false;
        cx = drawPart(font, cx, y, (modifiers & MOD_CTRL) != 0, "Ctrl", size, color, needSep);
        needSep |= (modifiers & MOD_CTRL) != 0;
        cx = drawPart(font, cx, y, (modifiers & MOD_SHIFT) != 0, "Shift", size, color, needSep);
        needSep |= (modifiers & MOD_SHIFT) != 0;
        cx = drawPart(font, cx, y, (modifiers & MOD_ALT) != 0, "Alt", size, color, needSep);
        needSep |= (modifiers & MOD_ALT) != 0;
        if (needSep) cx = drawPlus(cx, y, size, color);
        String keyName = KeyHelper.getKeyName(key);
        font.draw(keyName, cx, y, size, color);
        return cx + font.getWidth(keyName, size);
    }

    private static float partWidth(Font font, boolean enabled, String label, float size, boolean withPlus) {
        if (!enabled) return 0f;
        float w = font.getWidth(label, size);
        return withPlus ? plusWidth(size) + w : w;
    }

    private static float keyPartWidth(Font font, int key, float size, boolean hasPrefix) {
        if (hasPrefix) return plusWidth(size) + font.getWidth(KeyHelper.getKeyName(key), size);
        return font.getWidth(KeyHelper.getKeyName(key), size);
    }

    private static float drawPart(Font font, float x, float y, boolean enabled, String label, float size, int color, boolean withPlus) {
        if (!enabled) return x;
        if (withPlus) x = drawPlus(x, y, size, color);
        font.draw(label, x, y, size, color);
        return x + font.getWidth(label, size);
    }

    private static float plusWidth(float size) {
        return size * 0.52f;
    }

    private static float drawPlus(float x, float y, float size, int color) {
        float w = plusWidth(size);
        float thick = Math.max(0.55f, size * 0.09f);
        float pad = size * 0.14f;
        float cy = y + size * 0.42f;
        float cx = x + pad;
        float arm = size * 0.22f;
        Render2D.rect(cx, cy - thick / 2f, arm, thick, color, 0f);
        Render2D.rect(cx + arm / 2f - thick / 2f, cy - arm / 2f, thick, arm, color, 0f);
        return x + w;
    }

    public static void clear(ModuleStructure module) {
        module.setKey(GLFW.GLFW_KEY_UNKNOWN);
        module.setBindModifiers(0);
        module.setType(1);
    }
}
