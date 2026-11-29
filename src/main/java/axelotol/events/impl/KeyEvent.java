package axelotol.events.impl;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import axelotol.util.IMinecraft;
import axelotol.events.api.events.callables.EventCancellable;
import org.lwjgl.glfw.GLFW;

@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public final class KeyEvent extends EventCancellable implements IMinecraft {
    private final Screen screen;
    private final InputUtil.Type type;
    private final int key, action, modifiers;

    public KeyEvent(Screen screen, InputUtil.Type type, int key, int action) {
        this(screen, type, key, action, 0);
    }

    public boolean isKeyDown(int key) {
        return isKeyDown(key, mc.currentScreen == null);
    }

    public boolean isKeyDown(int key, boolean screen) {
        boolean match = this.key == key || (type == InputUtil.Type.MOUSE && this.key == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && key == 1002);
        return match && action == 1 && screen;
    }

    public boolean isKeyReleased(int key) {
        return isKeyReleased(key, mc.currentScreen == null);
    }

    public boolean isKeyReleased(int key, boolean screen) {
        boolean match = this.key == key || (type == InputUtil.Type.MOUSE && this.key == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && key == 1002);
        return match && action == 0 && screen;
    }
}
