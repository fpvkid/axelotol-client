package axelotol.modules.module.script;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import axelotol.cmd.Chat;
import org.lwjgl.glfw.GLFW;

public final class ScriptChatApi {
    private static final ScriptClientApi CLIENT = new ScriptClientApi();

    public void info(Object msg) {
        if (msg != null) Chat.info(msg.toString());
    }

    public void ok(Object msg) {
        if (msg != null) Chat.ok(msg.toString());
    }

    public void warn(Object msg) {
        if (msg != null) Chat.warn(msg.toString());
    }

    public void error(Object msg) {
        if (msg != null) Chat.err(msg.toString());
    }

    public void hint(Object msg) {
        if (msg != null) Chat.hint(msg.toString());
    }

    public void raw(Object msg) {
        if (msg != null) Chat.sendRaw(Text.literal(colorize(msg.toString())));
    }

    public void header(String title) {
        if (title != null) Chat.header(title);
    }

    public void row(String key, Object value) {
        Chat.row(key == null ? "" : key, value == null ? "null" : value.toString());
    }

    public void say(String msg) {
        if (msg != null) CLIENT.say(msg);
    }

    public void command(String cmd) {
        if (cmd != null) CLIENT.command(cmd);
    }

    public void clear() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.inGameHud != null) {
            mc.inGameHud.getChatHud().clear(false);
        }
    }

    public String strip(String text) {
        if (text == null) return "";
        return text.replaceAll("[§&][0-9a-fk-orA-FK-OR]", "");
    }

    public String colorize(String text) {
        if (text == null) return "";
        return text.replaceAll("&([0-9a-fk-orA-FK-OR])", "§$1");
    }

    public void copy(Object text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) return;
        GLFW.glfwSetClipboardString(mc.getWindow().getHandle(), text == null ? "" : text.toString());
    }

    public String clipboard() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null) return "";
        String value = GLFW.glfwGetClipboardString(mc.getWindow().getHandle());
        return value == null ? "" : value;
    }
}
