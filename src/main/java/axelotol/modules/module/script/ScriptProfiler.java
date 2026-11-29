package axelotol.modules.module.script;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ScriptProfiler {
    public static final class Sample {
        public final String name;
        public final double ms;
        public final double avgMs;
        public final double peakMs;
        public final long calls;

        public Sample(String name, double ms, double avgMs, double peakMs, long calls) {
            this.name = name;
            this.ms = ms;
            this.avgMs = avgMs;
            this.peakMs = peakMs;
            this.calls = calls;
        }
    }

    private static final class Entry {
        volatile double lastMs;
        volatile double avgMs;
        volatile double peakMs;
        volatile long calls;
    }

    private static final Map<String, Entry> STATS = new ConcurrentHashMap<>();

    private ScriptProfiler() {}

    public static void record(String name, long nanos) {
        if (name == null) return;
        double ms = nanos / 1_000_000.0;
        Entry entry = STATS.computeIfAbsent(name, k -> new Entry());
        entry.lastMs = ms;
        entry.avgMs = entry.calls == 0 ? ms : entry.avgMs * 0.88 + ms * 0.12;
        if (ms > entry.peakMs) entry.peakMs = ms;
        entry.calls++;
    }

    public static double lastMs(String name) {
        if (name == null) return 0.0;
        Entry entry = STATS.get(name);
        return entry == null ? 0.0 : entry.avgMs;
    }

    public static void reset() {
        STATS.clear();
    }

    public static void remove(String name) {
        if (name != null) STATS.remove(name);
    }

    public static List<Sample> snapshot() {
        List<Sample> list = new ArrayList<>();
        STATS.forEach((name, e) -> list.add(new Sample(name, e.lastMs, e.avgMs, e.peakMs, e.calls)));
        list.sort((a, b) -> Double.compare(b.avgMs, a.avgMs));
        ScriptConsole.profiler(list);
        return list;
    }
}
