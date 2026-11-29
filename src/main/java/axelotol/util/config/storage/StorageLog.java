package axelotol.util.config.storage;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public final class StorageLog {

    public enum Level {
        DEBUG,
        INFO,
        SUCCESS,
        WARN,
        ERROR
    }

    public record Entry(long time, Level level, String message) {
    }

    private static final int HISTORY_LIMIT = 256;
    private static final Deque<Entry> HISTORY = new ArrayDeque<>();
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("Axelotol/Storage");

    private static volatile boolean verbose = Boolean.getBoolean("axelotol.storage.verbose");

    private StorageLog() {
    }

    public static void setVerbose(boolean value) {
        verbose = value;
    }

    public static boolean isVerbose() {
        return verbose;
    }

    public static void debug(String message) {
        if (verbose) {
            log(Level.DEBUG, message);
        }
    }

    public static void info(String message) {
        log(Level.INFO, message);
    }

    public static void success(String message) {
        log(Level.SUCCESS, message);
    }

    public static void warn(String message) {
        log(Level.WARN, message);
    }

    public static void error(String message) {
        log(Level.ERROR, message);
    }

    public static void error(String message, Throwable throwable) {
        log(Level.ERROR, message + " (" + describe(throwable) + ")");
    }

    private static void log(Level level, String message) {
        if (message == null) {
            return;
        }
        Entry entry = new Entry(System.currentTimeMillis(), level, message);
        synchronized (HISTORY) {
            HISTORY.addLast(entry);
            while (HISTORY.size() > HISTORY_LIMIT) {
                HISTORY.removeFirst();
            }
        }
        switch (level) {
            case ERROR -> LOGGER.error(message);
            case WARN -> LOGGER.warn(message);
            case DEBUG -> LOGGER.debug(message);
            default -> LOGGER.info(message);
        }
    }

    public static List<Entry> history() {
        synchronized (HISTORY) {
            return new ArrayList<>(HISTORY);
        }
    }

    public static List<Entry> problems() {
        List<Entry> out = new ArrayList<>();
        synchronized (HISTORY) {
            for (Entry entry : HISTORY) {
                if (entry.level() == Level.ERROR || entry.level() == Level.WARN) {
                    out.add(entry);
                }
            }
        }
        return out;
    }

    public static void clear() {
        synchronized (HISTORY) {
            HISTORY.clear();
        }
    }

    public static String describe(Throwable throwable) {
        if (throwable == null) {
            return "unknown";
        }
        String message = throwable.getMessage();
        String type = throwable.getClass().getSimpleName();
        return message == null || message.isBlank() ? type : type + ": " + message;
    }
}
