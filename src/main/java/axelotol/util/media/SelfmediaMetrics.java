package axelotol.util.media;

import com.google.gson.JsonObject;

final class SelfmediaMetrics {
    private final long started = System.nanoTime();
    private volatile long privateFrames, privateNanos, cleanFrames, cleanNanos;
    private volatile long copies, copyNanos, windowFrames, windowNanos;

    void privateRender(long nanos) { privateNanos += nanos; privateFrames++; }
    void cleanRender(long nanos) { cleanNanos += nanos; cleanFrames++; }
    void copy(long nanos) { copyNanos += nanos; copies++; }
    void window(long nanos) { windowNanos += nanos; windowFrames++; }

    JsonObject snapshot() {
        JsonObject out = new JsonObject();
        double elapsed = Math.max(1e-9, (System.nanoTime() - started) * 1e-9);
        out.addProperty("private_frames", privateFrames);
        out.addProperty("clean_frames", cleanFrames);
        out.addProperty("readback_frames", copies);
        out.addProperty("window_updates", windowFrames);
        out.addProperty("window_update_fps", windowFrames / elapsed);
        out.addProperty("private_render_cpu_avg_ms", average(privateNanos, privateFrames));
        out.addProperty("clean_render_cpu_avg_ms", average(cleanNanos, cleanFrames));
        out.addProperty("readback_copy_cpu_avg_ms", average(copyNanos, copies));
        out.addProperty("window_update_cpu_avg_ms", average(windowNanos, windowFrames));
        return out;
    }

    private static double average(long nanos, long frames) {
        return frames == 0 ? 0.0 : nanos * 1e-6 / frames;
    }
}
