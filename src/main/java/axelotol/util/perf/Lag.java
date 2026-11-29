package axelotol.util.perf;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;

public final class Lag {
    public static final Logger LOG = LogManager.getLogger("axelotol");
    private static final int CAP = 512;
    private static final long WINDOW = 5_000_000_000L;

    private static final String[] NAMES = new String[CAP];
    private static final AtomicLongArray SUM = new AtomicLongArray(CAP);
    private static final AtomicLongArray MAX = new AtomicLongArray(CAP);
    private static final AtomicIntegerArray HITS = new AtomicIntegerArray(CAP);
    private static final Map<String, Integer> IDS = new HashMap<>();
    private static int used;

    private static final AtomicLong frameSum = new AtomicLong();
    private static final AtomicLong frameMax = new AtomicLong();
    private static final AtomicLong frames = new AtomicLong();
    private static long lastFrame;
    private static long lastReport;

    public static volatile boolean armed = "true".equalsIgnoreCase(System.getProperty("axelotol.lag", "false"));

    private Lag() {}

    public static int slot(String name) {
        synchronized (Lag.class) {
            Integer id = IDS.get(name);
            if (id != null) return id;
            if (used >= CAP) return CAP - 1;
            int next = used++;
            NAMES[next] = name;
            IDS.put(name, next);
            return next;
        }
    }

    public static long tick() {
        return armed ? System.nanoTime() : 0L;
    }

    public static void add(int slot, long start) {
        if (start == 0L || slot < 0) return;
        long dt = System.nanoTime() - start;
        SUM.addAndGet(slot, dt);
        HITS.incrementAndGet(slot);
        long prev;
        do {
            prev = MAX.get(slot);
            if (dt <= prev) return;
        } while (!MAX.compareAndSet(slot, prev, dt));
    }

    public static void frame() {
        if (!armed) return;
        long now = System.nanoTime();
        long prev = lastFrame;
        lastFrame = now;
        if (prev != 0L) {
            long dt = now - prev;
            frameSum.addAndGet(dt);
            frames.incrementAndGet();
            long max;
            do {
                max = frameMax.get();
                if (dt <= max) break;
            } while (!frameMax.compareAndSet(max, dt));
        }
        if (lastReport == 0L) lastReport = now;
        if (now - lastReport < WINDOW) return;
        lastReport = now;
        reset();
    }

    public static List<String> report() {
        int count = used;
        int[] order = new int[count];
        int n = 0;
        long hottest = 0L;
        for (int i = 0; i < count; i++) {
            long sum = SUM.get(i);
            if (sum <= 0L) continue;
            if (sum > hottest) hottest = sum;
            order[n++] = i;
        }
        for (int i = 1; i < n; i++) {
            int id = order[i];
            long sum = SUM.get(id);
            int j = i;
            while (j > 0 && SUM.get(order[j - 1]) < sum) {
                order[j] = order[j - 1];
                j--;
            }
            order[j] = id;
        }
        List<String> lines = new ArrayList<>(8);
        long frameNanos = frameSum.get();
        long frameCount = frames.get();
        long worst = frameMax.get();
        if (frameCount > 0L) {
            double avgMs = frameNanos / 1_000_000.0 / frameCount;
            int fps = avgMs <= 0.01 ? 0 : (int) Math.round(1000.0 / avgMs);
            lines.add("Кадр " + text(avgMs) + " мс, " + fps + " fps, худший " + text(worst / 1_000_000.0) + " мс");
        }
        int shown = Math.min(n, 8);
        for (int i = 0; i < shown; i++) {
            int id = order[i];
            long sum = SUM.get(id);
            int hits = HITS.get(id);
            long max = MAX.get(id);
            double avg = hits == 0 ? 0.0 : sum / 1_000_000.0 / hits;
            lines.add(NAMES[id] + "  " + text(sum / 1_000_000.0) + " мс, ср " + text(avg)
                    + ", макс " + text(max / 1_000_000.0) + ", " + hits + " раз");
        }
        if (lines.isEmpty()) lines.add("За окно ничего не копилось");
        return lines;
    }

    public static void reset() {
        int count = used;
        for (int i = 0; i < count; i++) {
            SUM.set(i, 0L);
            MAX.set(i, 0L);
            HITS.set(i, 0);
        }
        frameSum.set(0L);
        frameMax.set(0L);
        frames.set(0L);
    }

    private static String text(double ms) {
        return String.format(Locale.US, "%.2f", ms);
    }
}
