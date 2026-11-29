package axelotol.modules.module.script;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public final class ScriptConsole {
    public static final class Line {
        public final long time;
        public final String kind;
        public final String text;
        public Line(String kind, String text) {
            this.time = System.currentTimeMillis();
            this.kind = kind;
            this.text = text;
        }
    }

    private static final Deque<Line> LINES = new ArrayDeque<>();
    private static final List<ScriptProfiler.Sample> LAST = new ArrayList<>();

    private ScriptConsole() {}

    public static synchronized void info(String text) {
        push("info", text);
    }

    public static synchronized void warn(String text) {
        push("warn", text);
    }

    public static synchronized void error(String text) {
        push("error", text);
    }

    public static synchronized void clear() {
        LINES.clear();
    }

    public static synchronized List<Line> lines() {
        return new ArrayList<>(LINES);
    }

    public static synchronized void profiler(List<ScriptProfiler.Sample> samples) {
        LAST.clear();
        LAST.addAll(samples);
    }

    public static synchronized List<ScriptProfiler.Sample> profiler() {
        return new ArrayList<>(LAST);
    }

    private static void push(String kind, String text) {
        if (text == null) return;
        LINES.addLast(new Line(kind, text));
        while (LINES.size() > 400) LINES.removeFirst();
    }
}
