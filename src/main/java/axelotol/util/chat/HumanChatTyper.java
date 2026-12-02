package axelotol.util.chat;

import axelotol.util.timer.TimerUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

public final class HumanChatTyper {
    private final MinecraftClient mc = MinecraftClient.getInstance();
    private final TimerUtil timer = new TimerUtil();
    private final Random random = new Random();

    private String pendingText;
    private int index;
    private long nextDelayMs;
    private String speedPreset = "Средне";
    private Runnable onComplete;
    private boolean waitingToOpen;

    public boolean isTyping() {
        return pendingText != null;
    }

    public void cancel() {
        pendingText = null;
        index = 0;
        onComplete = null;
        waitingToOpen = false;
    }

    public void start(String text, String speedPreset, Runnable onComplete) {
        if (text == null || text.isBlank()) return;
        String clean = text.length() > 256 ? text.substring(0, 256) : text;
        this.pendingText = clean;
        this.index = 0;
        this.speedPreset = speedPreset == null ? "Средне" : speedPreset;
        this.onComplete = onComplete;
        this.waitingToOpen = true;
        this.timer.reset();
        this.nextDelayMs = Math.max(55L, nextOpenChatDelayMs());
    }

    public boolean tick() {
        if (pendingText == null) return false;
        if (mc.player == null || mc.player.networkHandler == null) {
            cancel();
            return false;
        }
        if (waitingToOpen) {
            if (!timer.finished(nextDelayMs)) {
                return true;
            }
            waitingToOpen = false;
            mc.setScreen(new ChatScreen("", false));
            timer.reset();
            nextDelayMs = nextOpenChatDelayMs();
            return true;
        }
        if (mc.currentScreen == null) {
            mc.setScreen(new ChatScreen("", false));
            timer.reset();
            nextDelayMs = nextOpenChatDelayMs();
            return true;
        }
        if (!(mc.currentScreen instanceof ChatScreen)) {
            return true;
        }
        if (!timer.finished(nextDelayMs)) {
            return true;
        }
        if (index < pendingText.length()) {
            char ch = pendingText.charAt(index++);
            mc.currentScreen.charTyped(new CharInput(ch, 0));
            timer.reset();
            nextDelayMs = (index >= pendingText.length()) ? nextEnterDelayMs() : nextCharDelayMs(ch);
            return true;
        }

        Runnable callback = onComplete;
        cancel();
        mc.currentScreen.keyPressed(new KeyInput(GLFW.GLFW_KEY_ENTER, 0, 0));
        if (mc.currentScreen instanceof ChatScreen) {
            mc.setScreen(null);
        }
        if (callback != null) {
            callback.run();
        }
        return true;
    }

    private long nextOpenChatDelayMs() {
        return switch (speedPreset) {
            case "Медленно" -> 500L + random.nextInt(320);
            case "Быстро" -> 220L + random.nextInt(140);
            default -> 350L + random.nextInt(220);
        };
    }

    private long nextCharDelayMs(char ch) {
        long spaceExtra = ch == ' ' ? (180L + random.nextInt(220)) : (ch == '/' ? (140L + random.nextInt(150)) : 0L);
        return spaceExtra + switch (speedPreset) {
            case "Медленно" -> 450L + random.nextInt(330);
            case "Быстро" -> 180L + random.nextInt(130);
            default -> 300L + random.nextInt(220);
        };
    }

    private long nextEnterDelayMs() {
        return switch (speedPreset) {
            case "Медленно" -> 520L + random.nextInt(350);
            case "Быстро" -> 240L + random.nextInt(160);
            default -> 380L + random.nextInt(250);
        };
    }
}
