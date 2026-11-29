package axelotol.screens.hud;

import axelotol.modules.impl.render.Hud;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class NetworkWatcher {

    private static final NetworkWatcher INSTANCE = new NetworkWatcher();
    public static NetworkWatcher get() { return INSTANCE; }

    private static final String[] HOSTS = {"1.1.1.1", "8.8.8.8"};
    private static final int PORT      = 53;
    private static final int TIMEOUT_MS = 1200;
    private static final long CHECK_INTERVAL_SEC = 4;

    private ScheduledExecutorService scheduler;
    private volatile boolean online = true;
    private volatile int consecutiveFails = 0;
    private volatile boolean firstCheckDone = false;

    private NetworkWatcher() {}

    public void start() {
        if (scheduler != null) return;
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "axelotol-net-watcher");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleWithFixedDelay(this::tick, 2, CHECK_INTERVAL_SEC, TimeUnit.SECONDS);
    }

    public void stop() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }

    public boolean isOnline() { return online; }

    private void tick() {
        boolean reachable = probe();
        Hud hud = Hud.getInstance();
        boolean statusOn = hud != null && hud.isState() && hud.interfaceSettings.isSelected("StatusBar");
        boolean alertsOn = statusOn && hud.netAlerts.isValue();

        if (reachable) {
            consecutiveFails = 0;
            if (!online && firstCheckDone && alertsOn) {
                online = true;
                StatusBarCenter.get().internetUp();
            } else if (!firstCheckDone) {
                online = true;
            }
        } else {
            consecutiveFails++;
            if (consecutiveFails >= 2 && online && alertsOn) {
                online = false;
                StatusBarCenter.get().internetDown();
            }
        }

        firstCheckDone = true;
    }

    private boolean probe() {
        for (String host : HOSTS) {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(host, PORT), TIMEOUT_MS);
                return true;
            } catch (IOException ignored) {
            }
        }
        return false;
    }
}
