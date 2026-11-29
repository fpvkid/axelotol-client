package axelotol.util.perf;

import com.google.gson.JsonObject;
import java.util.Arrays;

final class FrameSamples {
    private static final int CAP = 8192;
    private final long[] intervals = new long[CAP];
    private final long[] loops = new long[CAP];
    private final long[] renders = new long[CAP];
    private final long[] sorted = new long[65536];
    private volatile long written;
    private volatile long read;
    private volatile long dropped;
    private long lastDropped;
    private int count;
    private long sum;
    private long loopSum;
    private long renderSum;
    private long max;
    private long renderMax;
    private int over33;
    private int over50;
    private int over100;

    void add(long interval, long loop, long render) {
        long pos = written;
        if (pos - read >= CAP) {
            dropped++;
            return;
        }
        int idx = (int) (pos & (CAP - 1));
        intervals[idx] = interval;
        loops[idx] = loop;
        renders[idx] = render;
        written = pos + 1;
    }

    void drain() {
        long end = written;
        for (long pos = read; pos < end; pos++) {
            int idx = (int) (pos & (CAP - 1));
            long ns = intervals[idx];
            if (count < sorted.length) sorted[count] = ns;
            count++;
            sum += ns;
            loopSum += loops[idx];
            renderSum += renders[idx];
            max = Math.max(max, ns);
            renderMax = Math.max(renderMax, renders[idx]);
            if (ns > 33_333_333L) over33++;
            if (ns > 50_000_000L) over50++;
            if (ns > 100_000_000L) over100++;
        }
        read = end;
    }

    JsonObject report(long elapsed) {
        drain();
        JsonObject out = new JsonObject();
        out.addProperty("frames", count);
        out.addProperty("fps", elapsed > 0 ? count * 1_000_000_000.0 / elapsed : 0);
        out.addProperty("interval_avg_ms", count == 0 ? 0 : sum / 1_000_000.0 / count);
        out.addProperty("interval_max_ms", max / 1_000_000.0);
        out.addProperty("loop_avg_ms", count == 0 ? 0 : loopSum / 1_000_000.0 / count);
        out.addProperty("render_avg_ms", count == 0 ? 0 : renderSum / 1_000_000.0 / count);
        out.addProperty("render_max_ms", renderMax / 1_000_000.0);
        int n = Math.min(count, sorted.length);
        Arrays.sort(sorted, 0, n);
        out.addProperty("interval_p50_ms", percentile(n, .5));
        out.addProperty("interval_p95_ms", percentile(n, .95));
        out.addProperty("interval_p99_ms", percentile(n, .99));
        out.addProperty("percentile_samples", n);
        out.addProperty("percentile_omitted", count - n);
        out.addProperty("over_33ms", over33);
        out.addProperty("over_50ms", over50);
        out.addProperty("over_100ms", over100);
        long lost = dropped;
        out.addProperty("dropped", lost - lastDropped);
        lastDropped = lost;
        count = over33 = over50 = over100 = 0;
        sum = loopSum = renderSum = max = renderMax = 0;
        return out;
    }

    private double percentile(int n, double fraction) {
        return n == 0 ? 0 : sorted[(int) Math.ceil(n * fraction) - 1] / 1_000_000.0;
    }
}
