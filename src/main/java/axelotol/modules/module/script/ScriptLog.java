package axelotol.modules.module.script;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ScriptLog {

    public enum Level {
        INFO, WARN, ERROR
    }

    public record Entry(Level level, String message, long time) {
    }

    private static final int LIMIT = 128;
    private static final List<Entry> ENTRIES = new ArrayList<>();

    private ScriptLog() {
    }

    public static synchronized void info(String message) {
        push(Level.INFO, message);
    }

    public static synchronized void warn(String message) {
        push(Level.WARN, message);
    }

    public static synchronized void error(String message) {
        push(Level.ERROR, message);
    }

    public static synchronized void error(String message, Throwable throwable) {
        push(Level.ERROR, message + (throwable == null ? "" : " (" + describe(throwable) + ")"));
    }

    private static void push(Level level, String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        ENTRIES.add(new Entry(level, message, System.currentTimeMillis()));
        while (ENTRIES.size() > LIMIT) {
            ENTRIES.remove(0);
        }
        if (level != Level.INFO) {
            System.out.println("[Axelotol/Scripts] " + message);
        }
    }

    public static synchronized List<Entry> history() {
        return Collections.unmodifiableList(new ArrayList<>(ENTRIES));
    }

    public static synchronized List<Entry> problems() {
        List<Entry> out = new ArrayList<>();
        for (Entry entry : ENTRIES) {
            if (entry.level() != Level.INFO) {
                out.add(entry);
            }
        }
        return out;
    }

    public static synchronized void clear() {
        ENTRIES.clear();
    }

    public static String describe(Throwable throwable) {
        if (throwable == null) {
            return "?";
        }
        String message = throwable.getMessage();
        String type = throwable.getClass().getSimpleName();
        return message == null || message.isBlank() ? type : type + ": " + message;
    }
}
