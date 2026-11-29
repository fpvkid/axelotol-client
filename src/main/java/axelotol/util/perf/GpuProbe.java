package axelotol.util.perf;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

final class GpuProbe implements AutoCloseable {
    private static final String QUERY = "name,driver_version,utilization.gpu,utilization.memory,memory.used,memory.total,temperature.gpu,power.draw,clocks.current.graphics,clocks.current.memory";
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "axelotol-perf-gpu");
        thread.setDaemon(true);
        return thread;
    });
    private volatile JsonObject latest = status("starting");
    private volatile Process process;

    void start() {
        worker.scheduleWithFixedDelay(this::poll, 0, 15, TimeUnit.SECONDS);
    }

    JsonObject snapshot() {
        return latest;
    }

    private void poll() {
        long start = System.nanoTime();
        Process child = null;
        try {
            String exe = "nvidia-smi";
            String root = System.getenv("SystemRoot");
            if (root != null) {
                Path path = Path.of(root, "System32", "nvidia-smi.exe");
                if (Files.isRegularFile(path)) exe = path.toString();
            }
            child = new ProcessBuilder(exe, "--query-gpu=" + QUERY, "--format=csv,noheader,nounits")
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            process = child;
            if (!child.waitFor(2, TimeUnit.SECONDS)) {
                latest = status("timeout");
                return;
            }
            latest = child.exitValue() == 0 ? parse(new String(child.getInputStream().readNBytes(16384), StandardCharsets.UTF_8)) : status("unavailable");
        } catch (java.io.IOException failure) {
            latest = status("unavailable");
            worker.shutdown();
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
        } finally {
            if (child != null) {
                child.destroyForcibly();
                try { child.getInputStream().close(); } catch (java.io.IOException ignored) {}
            }
            process = null;
            JsonObject result = latest.deepCopy();
            result.addProperty("poll_ms", (System.nanoTime() - start) / 1_000_000.0);
            latest = result;
        }
    }

    static JsonObject parse(String csv) {
        JsonObject out = status("ok");
        JsonArray devices = new JsonArray();
        String[] keys = {"gpu_pct", "memory_controller_pct", "vram_used_mib", "vram_total_mib", "temperature_c", "power_w", "graphics_mhz", "memory_mhz"};
        for (String line : csv.lines().limit(8).toList()) {
            String[] fields = line.split(",", -1);
            if (fields.length != 10) continue;
            JsonObject gpu = new JsonObject();
            gpu.addProperty("name", fields[0].trim());
            gpu.addProperty("driver", fields[1].trim());
            for (int i = 0; i < keys.length; i++) {
                try {
                    double val = Double.parseDouble(fields[i + 2].trim());
                    if (Double.isFinite(val) && val >= 0) gpu.addProperty(keys[i], val);
                    else gpu.add(keys[i], JsonNull.INSTANCE);
                } catch (NumberFormatException ignored) {
                    gpu.add(keys[i], JsonNull.INSTANCE);
                }
            }
            devices.add(gpu);
        }
        out.add("devices", devices);
        if (devices.isEmpty()) out.addProperty("status", "unavailable");
        return out;
    }

    private static JsonObject status(String value) {
        JsonObject out = new JsonObject();
        out.addProperty("status", value);
        out.addProperty("sample_time", Instant.now().toString());
        out.addProperty("scope", "whole GPU, all processes; sampled every 15s; not GPU frame time");
        return out;
    }

    @Override
    public void close() {
        worker.shutdownNow();
        Process child = process;
        if (child != null) child.destroyForcibly();
    }
}
