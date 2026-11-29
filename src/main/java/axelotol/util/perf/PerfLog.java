package axelotol.util.perf;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.lang.management.ThreadInfo;
import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class PerfLog {
    private static final Logger LOG = LogManager.getLogger("axelotol-perf");
    private static volatile PerfLog instance;
    private final long started = System.nanoTime();
    private final Path dir;
    private final long renderId;
    private final FrameSamples frames = new FrameSamples();
    private final AtomicInteger reloads = new AtomicInteger();
    private final AtomicInteger reloadCount = new AtomicInteger();
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "axelotol-perf");
        thread.setDaemon(true);
        return thread;
    });
    private volatile boolean running = true;
    private volatile boolean contextWanted = true;
    private volatile JsonObject context = new JsonObject();
    private volatile long contextTime;
    private volatile long frameStart;
    private volatile long lastEnd;
    private long renderStart;
    private long renderTime;
    private long lastReport = started;
    private long lastStack;
    private long lastProbe;
    private long maxProbeGap;
    private int stackCount;
    private JsonArray stacks = new JsonArray();
    private SystemProbe system;
    private GpuProbe gpu;
    private PerfFile file;

    private PerfLog(Path dir) {
        this.dir = dir;
        renderId = Thread.currentThread().threadId();
    }

    public static synchronized void start() {
        if (instance != null || !Boolean.parseBoolean(System.getProperty("axelotol.perf", "true"))) return;
        PerfLog log = new PerfLog(FabricLoader.getInstance().getGameDir().resolve("logs/performance"));
        instance = log;
        Runtime.getRuntime().addShutdownHook(new Thread(PerfLog::stop, "axelotol-perf-stop"));
        log.worker.execute(log::open);
    }

    private void open() {
        try {
            JsonObject header = row("session");
            header.addProperty("schema", 1);
            header.addProperty("java", System.getProperty("java.version"));
            header.addProperty("os", System.getProperty("os.name"));
            header.addProperty("processors", Runtime.getRuntime().availableProcessors());
            header.addProperty("client", axelotol.AxelotolClient.VERSION);
            header.addProperty("vulkanmod", FabricLoader.getInstance().getModContainer("vulkanmod").map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("unavailable"));
            header.addProperty("summary_seconds", 5);
            header.addProperty("retention", "8 files, 8 MiB each");
            header.addProperty("timing", "FPS counts completed frames per window; intervals include pacing and waits; render_ms is CPU wall time in GameRenderer, not GPU time; percentiles cover completed frames");
            header.addProperty("cpu", "process/system normalized to all logical CPUs; thread percent uses one logical CPU; busy stacks are samples, not exact cost attribution");
            header.addProperty("gc", "GC time is collector MXBean elapsed time, not an exact stop-the-world pause measurement");
            file = new PerfFile(dir, 8 * 1024 * 1024, 8, header);
            LOG.info("Performance log: {}", file.path().toAbsolutePath());
            system = new SystemProbe();
            gpu = new GpuProbe();
            gpu.start();
            lastReport = System.nanoTime();
            worker.scheduleWithFixedDelay(this::poll, 100, 100, TimeUnit.MILLISECONDS);
        } catch (Exception failure) {
            fail(failure);
        }
    }

    public static void beginFrame() {
        PerfLog log = instance;
        if (log == null || !log.running) return;
        log.renderTime = 0;
        log.frameStart = System.nanoTime();
    }

    public static void beginRender() {
        PerfLog log = instance;
        if (log != null && log.running) log.renderStart = System.nanoTime();
    }

    public static void endRender() {
        PerfLog log = instance;
        if (log != null && log.running) log.renderTime += System.nanoTime() - log.renderStart;
    }

    public static void endFrame(MinecraftClient mc) {
        PerfLog log = instance;
        if (log == null || !log.running) return;
        if (log.contextWanted) {
            log.contextWanted = false;
            try {
                log.context = PerfContext.read(mc);
                log.contextTime = System.nanoTime();
            } catch (RuntimeException failure) {
                JsonObject out = new JsonObject();
                out.addProperty("unavailable", failure.getClass().getSimpleName());
                log.context = out;
            }
        }
        long now = System.nanoTime();
        long start = log.frameStart;
        if (start == 0) return;
        log.frames.add(log.lastEnd == 0 ? now - start : now - log.lastEnd, now - start, log.renderTime);
        log.lastEnd = now;
        log.frameStart = 0;
    }

    public static void reload(CompletableFuture<?> future) {
        PerfLog log = instance;
        if (log == null || !log.running || future == null) return;
        log.reloads.incrementAndGet();
        log.reloadCount.incrementAndGet();
        future.whenComplete((result, failure) -> log.reloads.decrementAndGet());
    }

    private void poll() {
        if (!running) return;
        try {
            long now = System.nanoTime();
            if (lastProbe != 0) maxProbeGap = Math.max(maxProbeGap, now - lastProbe);
            lastProbe = now;
            frames.drain();
            long frame = frameStart;
            long end = lastEnd;
            long progress = frame != 0 ? frame : end != 0 ? end : started;
            if (now - progress >= 50_000_000L && now - lastStack >= 250_000_000L) {
                lastStack = now;
                ThreadInfo info = system.render(renderId);
                if (info != null) {
                    stackCount++;
                    if (stacks.size() < 12) {
                        JsonObject trace = SystemProbe.trace(info, renderId);
                        trace.addProperty("elapsed_ms", (now - progress) / 1_000_000.0);
                        trace.addProperty("uptime_ms", (now - started) / 1_000_000.0);
                        trace.addProperty("in_frame", frame != 0);
                        stacks.add(trace);
                    }
                }
            }
            if (now - lastReport >= 5_000_000_000L) write(now, "sample");
        } catch (Exception failure) {
            fail(failure);
        }
    }

    private void write(long now, String type) throws java.io.IOException {
        long elapsed = Math.max(1, now - lastReport);
        JsonObject out = row(type);
        out.addProperty("window_ms", elapsed / 1_000_000.0);
        JsonObject frame = frames.report(elapsed);
        JsonObject load = system.snapshot(elapsed, renderId);
        out.add("frames", frame);
        out.add("system", load);
        out.add("gpu", gpu.snapshot());
        out.add("context", context);
        out.addProperty("context_age_ms", contextTime == 0 ? -1 : (now - contextTime) / 1_000_000.0);
        out.addProperty("resource_reloads_active", reloads.get());
        int reloaded = reloadCount.getAndSet(0);
        out.addProperty("resource_reloads_started", reloaded);
        long end = lastEnd;
        out.addProperty("no_frame_for_ms", Math.max(0, now - (end == 0 ? started : end)) / 1_000_000.0);
        out.addProperty("probe_gap_max_ms", maxProbeGap / 1_000_000.0);
        out.addProperty("slow_stack_samples", stackCount);
        out.add("slow_stacks", stacks);
        JsonArray hints = new JsonArray();
        if (load.get("gc_time_ms").getAsLong() > 0) hints.add("GC activity in this window; compare slow frames and allocation rate");
        if (above(load, "render_thread_cpu_pct", 85)) hints.add("Render thread near one CPU core capacity");
        if (above(load, "system_cpu_pct", 90)) hints.add("High total CPU use, including other applications");
        if (reloads.get() > 0 || reloaded > 0 || "loading".equals(context.has("phase") ? context.get("phase").getAsString() : "")) hints.add("Resource loading observed in this window");
        if (above(load, "ram_total_mib", 1) && !load.get("ram_free_mib").isJsonNull()
                && load.get("ram_free_mib").getAsDouble() < load.get("ram_total_mib").getAsDouble() * .05) hints.add("Less than 5 percent physical RAM available");
        JsonObject device = gpu.snapshot();
        if (device.has("devices")) {
            for (var entry : device.getAsJsonArray("devices")) {
                if (above(entry.getAsJsonObject(), "gpu_pct", 95)) {
                    hints.add("GPU busy at last device-wide sample; includes other applications and may be up to 15s old");
                    break;
                }
            }
        }
        if (context.has("focused") && !context.get("focused").getAsBoolean()) hints.add("Window unfocused; background FPS limiting may apply");
        if (frame.get("dropped").getAsLong() > 0) hints.add("Frame buffer overflow; summary is incomplete");
        out.add("hints", hints);
        file.write(out);
        lastReport = now;
        maxProbeGap = 0;
        stackCount = 0;
        stacks = new JsonArray();
        contextWanted = true;
    }

    private static boolean above(JsonObject row, String key, double threshold) {
        return row.has(key) && !row.get(key).isJsonNull() && row.get(key).getAsDouble() >= threshold;
    }

    private JsonObject row(String type) {
        JsonObject out = new JsonObject();
        out.addProperty("type", type);
        out.addProperty("time", Instant.now().toString());
        out.addProperty("uptime_ms", (System.nanoTime() - started) / 1_000_000.0);
        return out;
    }

    private void fail(Exception failure) {
        synchronized (this) {
            running = false;
            worker.shutdown();
        }
        LOG.warn("Performance logging stopped: {}", failure.getClass().getSimpleName());
        close();
    }

    private void close() {
        if (gpu != null) gpu.close();
        if (file != null) {
            try { file.close(); } catch (java.io.IOException ignored) {}
        }
    }

    public static void stop() {
        PerfLog log = instance;
        if (log == null) return;
        synchronized (log) {
            if (!log.running) return;
            log.running = false;
            log.worker.execute(() -> {
                try {
                    if (log.system != null && log.file != null && log.gpu != null) log.write(System.nanoTime(), "stop");
                } catch (Exception failure) {
                    LOG.warn("Performance log final write failed: {}", failure.getClass().getSimpleName());
                } finally {
                    log.close();
                }
            });
            log.worker.shutdown();
        }
        try {
            if (!log.worker.awaitTermination(2, TimeUnit.SECONDS) && log.gpu != null) log.gpu.close();
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
        }
    }
}
