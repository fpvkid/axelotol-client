package axelotol.util.perf;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class SystemProbe {
    private final ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    private final com.sun.management.OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean bean ? bean : null;
    private final com.sun.management.ThreadMXBean alloc = threads instanceof com.sun.management.ThreadMXBean bean ? bean : null;
    private final List<java.lang.management.GarbageCollectorMXBean> collectors = ManagementFactory.getGarbageCollectorMXBeans();
    private final List<BufferPoolMXBean> buffers = ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class);
    private Map<Long, Long> times = new HashMap<>();
    private long processCpu;
    private long allocated;
    private long gcCount;
    private long gcTime;

    SystemProbe() {
        if (threads.isThreadCpuTimeSupported() && !threads.isThreadCpuTimeEnabled()) threads.setThreadCpuTimeEnabled(true);
        processCpu = os == null ? -1 : os.getProcessCpuTime();
        allocated = allocated();
        for (var gc : collectors) {
            gcCount += Math.max(0, gc.getCollectionCount());
            gcTime += Math.max(0, gc.getCollectionTime());
        }
        for (long id : threads.getAllThreadIds()) times.put(id, cpu(id));
    }

    JsonObject snapshot(long elapsed, long renderId) {
        JsonObject out = new JsonObject();
        long currentCpu = os == null ? -1 : os.getProcessCpuTime();
        value(out, "process_cpu_pct", rate(currentCpu, processCpu, elapsed) / Runtime.getRuntime().availableProcessors());
        processCpu = currentCpu;
        value(out, "system_cpu_pct", os == null ? -1 : os.getCpuLoad() * 100);
        value(out, "ram_total_mib", os == null ? -1 : os.getTotalMemorySize() / 1048576.0);
        value(out, "ram_free_mib", os == null ? -1 : os.getFreeMemorySize() / 1048576.0);
        value(out, "process_committed_virtual_mib", os == null ? -1 : os.getCommittedVirtualMemorySize() / 1048576.0);
        Runtime runtime = Runtime.getRuntime();
        out.addProperty("heap_used_mib", (runtime.totalMemory() - runtime.freeMemory()) / 1048576.0);
        out.addProperty("heap_committed_mib", runtime.totalMemory() / 1048576.0);
        out.addProperty("heap_max_mib", runtime.maxMemory() / 1048576.0);
        long bytes = allocated();
        value(out, "allocated_mib_per_s", allocated < 0 || bytes < allocated ? -1 : (bytes - allocated) / 1048576.0 * 1_000_000_000.0 / elapsed);
        allocated = bytes;
        long count = 0;
        long time = 0;
        for (var gc : collectors) {
            count += Math.max(0, gc.getCollectionCount());
            time += Math.max(0, gc.getCollectionTime());
        }
        out.addProperty("gc_count", Math.max(0, count - gcCount));
        out.addProperty("gc_time_ms", Math.max(0, time - gcTime));
        gcCount = count;
        gcTime = time;
        for (var buffer : buffers) {
            out.addProperty(buffer.getName().replace(' ', '_') + "_buffer_mib", buffer.getMemoryUsed() / 1048576.0);
        }
        Map<Long, Long> next = new HashMap<>();
        List<long[]> busy = new ArrayList<>();
        double renderCpu = -1;
        double monitorCpu = 0;
        for (long id : threads.getAllThreadIds()) {
            long ns = cpu(id);
            next.put(id, ns);
            long prev = times.getOrDefault(id, -1L);
            if (id == renderId) renderCpu = rate(ns, prev, elapsed);
            if (id == Thread.currentThread().threadId()) monitorCpu = rate(ns, prev, elapsed);
            if (prev >= 0 && ns > prev) busy.add(new long[]{id, ns - prev});
        }
        times = next;
        value(out, "render_thread_cpu_pct", renderCpu);
        value(out, "monitor_thread_cpu_pct", monitorCpu);
        out.addProperty("thread_count", threads.getThreadCount());
        busy.sort(Comparator.<long[]>comparingLong(pair -> pair[1]).reversed());
        JsonArray top = new JsonArray();
        for (int i = 0; i < Math.min(4, busy.size()); i++) {
            long[] pair = busy.get(i);
            ThreadInfo info = threads.getThreadInfo(pair[0], 16);
            if (info == null) continue;
            JsonObject row = trace(info, renderId);
            row.addProperty("cpu_pct", pair[1] * 100.0 / elapsed);
            top.add(row);
        }
        out.add("busy_threads", top);
        return out;
    }

    ThreadInfo render(long id) {
        return threads.getThreadInfo(id, 24);
    }

    static JsonObject trace(ThreadInfo info, long renderId) {
        JsonObject out = new JsonObject();
        out.addProperty("id", info.getThreadId());
        String name = info.getThreadName().toLowerCase(java.util.Locale.ROOT);
        String role = info.getThreadId() == renderId ? "render" : name.contains("axelotol-perf") ? "diagnostics"
                : name.contains("chunk") ? "chunks" : name.contains("server") ? "server" : name.contains("worker") ? "worker" : "other";
        out.addProperty("role", role);
        out.addProperty("state", info.getThreadState().name());
        JsonArray stack = new JsonArray();
        for (StackTraceElement frame : info.getStackTrace()) stack.add(frame.toString());
        out.add("stack", stack);
        return out;
    }

    private long cpu(long id) {
        return threads.isThreadCpuTimeSupported() && threads.isThreadCpuTimeEnabled() ? threads.getThreadCpuTime(id) : -1;
    }

    private long allocated() {
        return alloc != null && alloc.isThreadAllocatedMemorySupported() && alloc.isThreadAllocatedMemoryEnabled() ? alloc.getTotalThreadAllocatedBytes() : -1;
    }

    private static double rate(long now, long before, long elapsed) {
        return now < 0 || before < 0 || now < before || elapsed <= 0 ? -1 : (now - before) * 100.0 / elapsed;
    }

    private static void value(JsonObject row, String key, double number) {
        if (number < 0 || !Double.isFinite(number)) row.add(key, JsonNull.INSTANCE);
        else row.addProperty(key, number);
    }
}
