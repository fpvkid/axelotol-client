package axelotol.util.desktop;

import com.sun.jna.Platform;
import axelotol.modules.impl.render.Hud;
import axelotol.screens.hud.StatusBarCenter;
import axelotol.util.panic.SelfDestructGuard;

import java.io.IOException;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class DesktopMessages {
    interface Source {
        java.util.List<WindowsToasts.Toast> read(long since) throws IOException;
    }

    private static final DesktopMessages INSTANCE = new DesktopMessages();
    private final Source source;
    private final MessageFeed feed = new MessageFeed();
    private final ConcurrentLinkedQueue<MessageFeed.Notice> pending = new ConcurrentLinkedQueue<>();
    private volatile int mode;
    private volatile long revision;
    private volatile String status = "Ожидание уведомлений Windows";
    private boolean started;
    private int prior;
    private long lastRevision;
    private boolean preview = true;

    private DesktopMessages() {
        this(new WindowsToasts()::read);
    }

    DesktopMessages(Source source) {
        this.source = source;
    }

    public static DesktopMessages get() {
        return INSTANCE;
    }

    public String status() {
        return Platform.isWindows() ? status : "Сообщения приложений доступны в Windows";
    }

    public void tick(Hud hud) {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        boolean active = hud != null && hud.isState() && hud.interfaceSettings.isSelected("StatusBar")
                && client.player != null && client.world != null && !client.options.hudHidden
                && !SelfDestructGuard.shouldSuppressHud();
        int next = active ? (hud.statusDiscord.isValue() ? 1 : 0) | (hud.statusTelegram.isValue() ? 2 : 0) : 0;
        if (configure(next, active ? hud.statusMessageText.isValue() : preview)) {
            StatusBarCenter.get().clearMessages();
        }
        if (next == 0) return;
        if (!started && Platform.isWindows()) {
            started = true;
            var worker = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread thread = new Thread(r, "axelotol-notifications");
                thread.setDaemon(true);
                return thread;
            });
            worker.scheduleWithFixedDelay(() -> poll(System.currentTimeMillis()), 0L, 750L, TimeUnit.MILLISECONDS);
        }
        MessageFeed.Notice notice;
        while ((notice = next()) != null) {
            boolean allowed = notice.message().app() == AppMessage.App.DISCORD ? (next & 1) != 0 : (next & 2) != 0;
            if (allowed) StatusBarCenter.get().message(notice, hud.statusMessageText.isValue());
        }
    }

    boolean configure(int next, boolean text) {
        if (mode == next && preview == text) return false;
        pending.clear();
        preview = text;
        mode = next;
        revision++;
        return true;
    }

    MessageFeed.Notice next() {
        return pending.poll();
    }

    void poll(long now) {
        int current = mode;
        long version = revision;
        if (current != prior || version != lastRevision) {
            feed.reset();
            pending.clear();
            prior = current;
            lastRevision = version;
        }
        if (current == 0) return;
        try {
            var toasts = source.read(now - 120000L);
            var notices = feed.accept(toasts, now, (current & 1) != 0, (current & 2) != 0);
            status = "Уведомления Windows доступны";
            if (current != mode || version != revision) return;
            if (!notices.isEmpty()) {
                pending.addAll(notices);
                while (pending.size() > 3) pending.poll();
            }
        } catch (IOException | LinkageError | RuntimeException ignored) {
            status = "Нет доступа к уведомлениям Windows";
        }
    }
}
