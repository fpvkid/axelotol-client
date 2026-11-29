package axelotol.util.render;

import java.util.Locale;

public final class PreviewHook {

    private static final long WINDOW_MS = 260L;

    private static volatile long lastRequest;
    private static volatile String owner = "";
    private static volatile Object staged;

    private PreviewHook() {
    }

    public static void mark(String moduleName) {
        owner = moduleName == null ? "" : moduleName.toLowerCase(Locale.ROOT);
        lastRequest = System.currentTimeMillis();
    }

    public static void stage(Object state) {
        staged = state;
    }

    public static boolean staged(Object state) {
        return !axelotol.util.media.CaptureContext.isCleanPass() && state != null && state == staged;
    }

    public static void unstage(Object state) {
        if (state == staged) staged = null;
    }

    public static boolean active() {
        return !axelotol.util.media.CaptureContext.isCleanPass() && System.currentTimeMillis() - lastRequest < WINDOW_MS;
    }

    public static boolean active(String moduleName) {
        if (moduleName == null || !active()) return false;
        return moduleName.toLowerCase(Locale.ROOT).equals(owner);
    }
}
