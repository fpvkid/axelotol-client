package axelotol.screens.hud;

import java.util.Arrays;

final class SessionStats {
    final float[] history = new float[32];
    double distance;
    float speed;
    private Object connection, dimension;
    private double previousX, previousZ, sampleDistance;
    private long startedAt, previousAt, sampleAt;
    private int cursor;

    void update(Object connection, Object dimension, double posX, double posZ, long now) {
        if (!Double.isFinite(posX) || !Double.isFinite(posZ)) return;
        if (this.connection != connection) {
            clear();
            this.connection = connection;
            startedAt = now;
            previousAt = now;
            sampleAt = now;
        }
        long elapsed = now - previousAt;
        double step = Math.hypot(posX - previousX, posZ - previousZ);
        boolean continuous = this.dimension == dimension && elapsed > 0L && elapsed <= 1000L && step <= 16.0;
        if (continuous) {
            distance += step;
            sampleDistance += step;
        } else if (elapsed != 0L || this.dimension != dimension) {
            sampleDistance = 0.0;
            sampleAt = now;
            speed = 0f;
        }
        this.dimension = dimension;
        previousX = posX;
        previousZ = posZ;
        previousAt = now;
        if (now - sampleAt >= 200L) {
            speed = (float) (sampleDistance * 1000.0 / (now - sampleAt));
            history[cursor] = speed;
            cursor = (cursor + 1) % history.length;
            sampleDistance = 0.0;
            sampleAt = now;
        }
    }

    float sample(int index) {
        return history[(cursor + index) % history.length];
    }

    String time(long now) {
        long seconds = connection == null ? 0L : Math.max(0L, now - startedAt) / 1000L;
        return String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", seconds / 3600L, seconds / 60L % 60L, seconds % 60L);
    }

    void clear() {
        connection = null;
        dimension = null;
        distance = 0.0;
        sampleDistance = 0.0;
        speed = 0f;
        cursor = 0;
        Arrays.fill(history, 0f);
    }
}
