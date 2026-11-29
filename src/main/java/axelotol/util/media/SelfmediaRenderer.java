package axelotol.util.media;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.text.Text;
import axelotol.modules.impl.misc.Selfmedia;
import axelotol.util.panic.SelfDestructController;
import axelotol.util.panic.SelfDestructGuard;
import axelotol.mixin.ChatHudAccessor;
import axelotol.util.perf.Lag;
import org.lwjgl.glfw.GLFWNativeWin32;

import java.util.ArrayList;

public final class SelfmediaRenderer {
    private static OverlayPresenter overlay;
    private static PrivateFrameReadback readback;
    private static SelfmediaMetrics metrics = new SelfmediaMetrics();
    private static final PrivateFrameQueue READBACKS = new PrivateFrameQueue(3);
    private static Screen cleanScreen, sourceScreen;
    private static int cleanWidth, cleanHeight;
    private static boolean started;

    private SelfmediaRenderer() {}

    public static void render(Runnable draw) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!Selfmedia.enabled() || SelfDestructGuard.isActive()) {
            if (started) stop();
            draw.run();
            return;
        }
        if (!started && !start(client)) {
            draw.run();
            return;
        }
        if (overlay.failure() != null) {
            String reason = overlay.failure().getMessage();
            Selfmedia.getInstance().setStateSilent(false);
            stop();
            client.inGameHud.getChatHud().addMessage(Text.literal("Selfmedia отключена: " + reason));
            draw.run();
            return;
        }

        SelfmediaCursor.update(client);
        overlay.setCursor(SelfmediaCursor.isPrivateCursor());
        long now = System.nanoTime();
        var ticket = overlay.ownerVisible() ? READBACKS.begin(now, Selfmedia.getInstance().getFrameRate().getInt()) : null;
        if (ticket != null) {

            try {
                long renderStart = System.nanoTime();
                draw.run();
                metrics.privateRender(System.nanoTime() - renderStart);
                queuePrivateFrame(client, ticket);
            } catch (RuntimeException error) {
                READBACKS.discard(ticket);
                Lag.LOG.error("Selfmedia private rendering failed", error);
            }
        }

        long cleanStart = System.nanoTime();
        drawCleanFrame(client, draw);
        metrics.cleanRender(System.nanoTime() - cleanStart);
        SelfmediaCursor.update(client);
    }

    public static boolean isRunning() { return started && overlay != null; }

    public static boolean isActiveWindow() {
        return Selfmedia.enabled() && isRunning() && overlay.ownerVisible();
    }

    public static com.google.gson.JsonObject diagnostics() {
        var out = metrics.snapshot();
        out.addProperty("running", isRunning());
        out.addProperty("active_window", isActiveWindow());
        out.addProperty("desktop_thread", "axelotol-selfmedia-window");
        return out;
    }

    private static boolean start(MinecraftClient client) {
        try {
            if (!ExcludedOverlay.supported()) throw new IllegalStateException("нужна Windows 10 2004 или новее");
            if (client.getWindow().isFullscreen()) throw new IllegalStateException("сначала включи оконный режим игры (F11)");
            metrics = new SelfmediaMetrics();
            overlay = new OverlayPresenter(GLFWNativeWin32.glfwGetWin32Window(client.getWindow().getHandle()), metrics);
            readback = new PrivateFrameReadback(metrics);
            started = true;
            READBACKS.reset();
            client.getWindow().setTitle("Minecraft");
            client.getWindow().setIcon(client.getDefaultResourcePack(), SelfDestructGuard.originalIcons);
            if (Selfmedia.shouldMuteSounds()) {
                for (String name : new String[]{"kolokolnia_kill", "moan1", "moan2", "moan3", "moan4", "module_disable",
                        "module_enable", "off", "on", "notice", "crime", "metallic", "welcome", "a_way_out", "slider"}) {
                    client.getSoundManager().stopSounds(net.minecraft.util.Identifier.of("axelotol", name), null);
                }
            }
            return true;
        } catch (java.io.IOException | RuntimeException | LinkageError unavailable) {
            Selfmedia.getInstance().setStateSilent(false);
            stop();
            client.inGameHud.getChatHud().addMessage(Text.literal("Selfmedia не включена: " + unavailable.getMessage()));
            Lag.LOG.warn("Selfmedia unavailable", unavailable);
            return false;
        }
    }

    private static void queuePrivateFrame(MinecraftClient client, PrivateFrameQueue.Ticket ticket) {
        try {
            readback.capture(client.getFramebuffer(), frame -> {
                if (!READBACKS.complete(ticket) || !Selfmedia.enabled() || overlay == null) {
                    frame.close();
                    return;
                }
                overlay.offer(frame);
            });
        } catch (RuntimeException error) {
            READBACKS.discard(ticket);
            throw error;
        }
    }

    private static void drawCleanFrame(MinecraftClient client, Runnable draw) {
        Screen originalScreen = client.currentScreen;
        var originalCrosshair = client.crosshairTarget;
        var originalTarget = client.targetedEntity;
        ChatHudAccessor chat = (ChatHudAccessor) client.inGameHud.getChatHud();
        var originalMessages = new ArrayList<>(chat.getMessages());
        var originalLines = new ArrayList<>(chat.getVisibleMessages());
        int originalScroll = chat.getScrolledLines();
        boolean originalUnread = chat.getHasUnreadNewMessages();
        try (CaptureContext ignored = CaptureContext.cleanPass()) {
            client.currentScreen = recordingScreen(client, originalScreen);
            boolean filtered = chat.getMessages().removeIf(line -> PrivateChat.contains(line) || clientMessage(line.content().getString()));
            if (filtered) chat.invokeRefresh();
            var framebuffer = client.getFramebuffer();
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
                    framebuffer.getColorAttachment(), 0xFF000000, framebuffer.getDepthAttachment(), 1.0);
            try {
                draw.run();
            } catch (RuntimeException error) {

                RenderSystem.getDevice().createCommandEncoder().clearColorTexture(framebuffer.getColorAttachment(), 0xFF000000);
                throw error;
            }
        } finally {
            client.currentScreen = originalScreen;
            client.crosshairTarget = originalCrosshair;
            client.targetedEntity = originalTarget;
            chat.getMessages().clear();
            chat.getMessages().addAll(originalMessages);
            chat.getVisibleMessages().clear();
            chat.getVisibleMessages().addAll(originalLines);
            chat.setScrolledLines(originalScroll);
            chat.setHasUnreadNewMessages(originalUnread);
        }
    }

    private static boolean clientMessage(String message) {
        return message.startsWith("Selfmedia") || SelfDestructController.isClientChatMessage(message);
    }

    private static Screen recordingScreen(MinecraftClient client, Screen screen) {
        if (screen instanceof net.minecraft.client.gui.screen.ChatScreen) {
            var commands = axelotol.cmd.CommandManager.getInstance();
            String prefix = commands == null ? "." : commands.getPrefix();
            if (prefix != null && !prefix.isEmpty()) {
                for (var child : screen.children()) {
                    if (child instanceof net.minecraft.client.gui.widget.TextFieldWidget input
                            && input.getText().stripLeading().startsWith(prefix)) return null;
                }
            }
        }
        boolean custom = screen != null && screen.getClass().getName().startsWith("axelotol.screens.");
        boolean pauseMenu = screen instanceof GameMenuScreen;
        if (!custom && !pauseMenu) return screen;
        if (custom && client.world != null) return null;
        int w = client.getWindow().getScaledWidth(), h = client.getWindow().getScaledHeight();
        if (sourceScreen != screen || cleanScreen == null || cleanWidth != w || cleanHeight != h) {
            cleanScreen = pauseMenu ? new GameMenuScreen(true) : new TitleScreen();
            cleanScreen.init(w, h);
            sourceScreen = screen;
            cleanWidth = w;
            cleanHeight = h;
        }
        return cleanScreen;
    }

    public static void stop() {
        boolean wasStarted = started;
        READBACKS.reset();
        SelfmediaCursor.restore();
        if (overlay != null) overlay.close();
        overlay = null;
        if (readback != null) readback.close();
        readback = null;
        started = false;
        cleanScreen = sourceScreen = null;
        if (wasStarted) {
            MinecraftClient client = MinecraftClient.getInstance();
            client.updateWindowTitle();
            try {
                client.getWindow().setIcon(client.getDefaultResourcePack(), SelfDestructGuard.originalIcons);
            } catch (java.io.IOException error) {
                Lag.LOG.warn("Could not restore the window icon after Selfmedia", error);
            }
        }
    }
}
