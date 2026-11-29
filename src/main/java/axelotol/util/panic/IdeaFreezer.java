package axelotol.util.panic;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.win32.StdCallLibrary;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class IdeaFreezer {
    private static final int SW_HIDE = 0;
    private static final int SW_RESTORE = 9;

    private static final List<Pointer> hiddenWindows = Collections.synchronizedList(new ArrayList<>());
    private static volatile boolean frozen;
    private static Thread watchdog;

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(IdeaFreezer::restore));
    }

    private IdeaFreezer() {}

    public static boolean isFrozen() {
        return frozen;
    }

    public static synchronized void freeze() {
        if (frozen || !System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) return;
        frozen = true;
        startWatchdog();
    }

    public static synchronized void restore() {
        if (!frozen && hiddenWindows.isEmpty()) return;
        frozen = false;
        stopWatchdog();
        restoreAllIdeaWindows();
    }

    private static void startWatchdog() {
        stopWatchdog();
        watchdog = new Thread(() -> {
            while (frozen) {
                try {
                    hideAllIdeaWindows();
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    break;
                } catch (Throwable ignored) {}
            }
        }, "IdeaFreezer-Watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    private static void stopWatchdog() {
        if (watchdog != null && watchdog.isAlive()) {
            watchdog.interrupt();
            watchdog = null;
        }
    }

    private static synchronized void hideAllIdeaWindows() {
        if (!frozen) return;
        List<Long> pids = findIdeaPids();
        if (pids.isEmpty()) return;

        boolean win = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        if (!win) return;

        try {
            User32.INSTANCE.EnumWindows((hWnd, data) -> {
                int[] procId = new int[1];
                User32.INSTANCE.GetWindowThreadProcessId(hWnd, procId);
                if (pids.contains((long) procId[0])) {
                    if (User32.INSTANCE.IsWindowVisible(hWnd)) {
                        synchronized (hiddenWindows) {
                            if (!hiddenWindows.contains(hWnd)) {
                                hiddenWindows.add(hWnd);
                            }
                        }
                        User32.INSTANCE.ShowWindowAsync(hWnd, SW_HIDE);
                    }
                }
                return true;
            }, null);
        } catch (Throwable ignored) {}
    }

    private static void restoreAllIdeaWindows() {
        synchronized (hiddenWindows) {
            for (Pointer hWnd : hiddenWindows) {
                try {
                    User32.INSTANCE.ShowWindowAsync(hWnd, SW_RESTORE);
                } catch (Throwable ignored) {}
            }
            hiddenWindows.clear();
        }
    }

    private static List<Long> findIdeaPids() {
        List<Long> pids = new ArrayList<>();
        try (var processes = ProcessHandle.allProcesses()) {
            processes.forEach(p -> {
                String cmd = p.info().command().orElse("").toLowerCase(Locale.ROOT);
                if (cmd.endsWith("idea64.exe") || cmd.endsWith("idea.exe")) {
                    pids.add(p.pid());
                }
            });
        } catch (Throwable ignored) {}

        return pids;
    }

    public interface User32 extends StdCallLibrary {
        User32 INSTANCE = Native.load("user32", User32.class);
        boolean EnumWindows(WndEnumProc lpEnumFunc, Pointer data);
        int GetWindowThreadProcessId(Pointer hWnd, int[] lpdwProcessId);
        boolean ShowWindowAsync(Pointer hWnd, int nCmdShow);
        boolean IsWindowVisible(Pointer hWnd);

        interface WndEnumProc extends StdCallCallback {
            boolean callback(Pointer hWnd, Pointer data);
        }
    }
}
