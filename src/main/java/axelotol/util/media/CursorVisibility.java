package axelotol.util.media;

import org.lwjgl.glfw.GLFW;

final class CursorVisibility {
    private long window;
    private int originalMode;
    private boolean hidden;

    boolean update(long handle, boolean requested) {
        if (window != 0 && window != handle) restore();
        int mode = GLFW.glfwGetInputMode(handle, GLFW.GLFW_CURSOR);
        if (!requested || mode == GLFW.GLFW_CURSOR_DISABLED) {
            restore();
            return false;
        }
        if (!hidden || mode != GLFW.GLFW_CURSOR_HIDDEN) {
            window = handle;
            originalMode = mode;
            hidden = true;
            GLFW.glfwSetInputMode(handle, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
        }
        return true;
    }

    void restore() {
        if (hidden && GLFW.glfwGetInputMode(window, GLFW.GLFW_CURSOR) == GLFW.GLFW_CURSOR_HIDDEN) {
            GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, originalMode);
        }
        window = 0;
        hidden = false;
    }
}
