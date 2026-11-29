package axelotol.util.tps;

import lombok.Getter;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.util.math.MathHelper;
import axelotol.events.api.EventHandler;
import axelotol.events.api.EventManager;
import axelotol.events.impl.PacketEvent;
import axelotol.events.impl.WorldChangeEvent;

import java.util.Arrays;

@Getter
public class TPSCalculate {

    private static final float NOMINAL_TPS = 20f;
    private static final long TIME_UPDATE_TICKS = 20L;
    private static final long NOMINAL_INTERVAL_MS = 1000L;
    private static final long MIN_DELTA_MS = 320L;
    private static final long MAX_DELTA_MS = 7000L;
    private static final long SPIKE_HOLD_MS = 320L;
    private static final long FRESH_DATA_MS = 5000L;
    private static final float MAX_TICK_RATIO = 2.0f;
    private static final float SYNC_TPS_FLOOR = 19.4f;
    private static final int WINDOW = 8;

    private static TPSCalculate instance;

    private float TPS = NOMINAL_TPS;
    private float rawTPS = NOMINAL_TPS;
    private float adjustTicks = 0;
    private long timestamp;

    private final float[] samples = new float[WINDOW];
    private final float[] scratch = new float[WINDOW];
    private int sampleCount;
    private int sampleIndex;
    private long lastSampleTime;
    private long lastSpikeTime;

    public TPSCalculate() {
        instance = this;
        timestamp = System.nanoTime();
        EventManager.register(this);
    }

    public static TPSCalculate getInstance() {
        return instance;
    }

    @EventHandler
    private void onPacket(PacketEvent e) {
        if (e.isCancelled() || e.isSend()) {
            return;
        }
        if (e.getPacket() instanceof WorldTimeUpdateS2CPacket) {
            updateTPS();
        }
    }

    @EventHandler
    private void onWorldChange(WorldChangeEvent e) {
        reset();
    }

    public void reset() {
        TPS = NOMINAL_TPS;
        rawTPS = NOMINAL_TPS;
        adjustTicks = 0;
        sampleCount = 0;
        sampleIndex = 0;
        lastSampleTime = 0L;
        lastSpikeTime = 0L;
        timestamp = System.nanoTime();
        Arrays.fill(samples, 0f);
    }

    private void updateTPS() {
        long now = System.nanoTime();
        long deltaMs = (now - timestamp) / 1_000_000L;
        timestamp = now;

        if (deltaMs <= 0) {
            return;
        }
        if (deltaMs > MAX_DELTA_MS) {
            reset();
            return;
        }
        if (deltaMs < MIN_DELTA_MS) {
            return;
        }

        float sample = MathHelper.clamp(
                (float) (TIME_UPDATE_TICKS * NOMINAL_INTERVAL_MS) / deltaMs, 1f, NOMINAL_TPS);
        rawTPS = sample;

        float previous = sampleCount == 0 ? sample : median();
        push(sample);
        float smoothed = median();

        if (sampleCount >= 3 && sample < previous * 0.78f) {
            lastSpikeTime = System.currentTimeMillis();
        }

        TPS = smoothed;
        adjustTicks = smoothed - NOMINAL_TPS;
        lastSampleTime = System.currentTimeMillis();
    }

    private void push(float sample) {
        samples[sampleIndex] = sample;
        sampleIndex = (sampleIndex + 1) % WINDOW;
        if (sampleCount < WINDOW) {
            sampleCount++;
        }
    }

    private float median() {
        if (sampleCount == 0) {
            return NOMINAL_TPS;
        }
        System.arraycopy(samples, 0, scratch, 0, sampleCount);
        Arrays.sort(scratch, 0, sampleCount);
        int mid = sampleCount / 2;
        if ((sampleCount & 1) == 1) {
            return scratch[mid];
        }
        return (scratch[mid - 1] + scratch[mid]) * 0.5f;
    }

    public boolean isDataFresh() {
        return lastSampleTime != 0L && System.currentTimeMillis() - lastSampleTime <= FRESH_DATA_MS;
    }

    public boolean isLagSpike() {
        return lastSpikeTime != 0L && System.currentTimeMillis() - lastSpikeTime < SPIKE_HOLD_MS;
    }

    public float getTickRatio() {
        if (!isDataFresh()) {
            return 1.0f;
        }
        float tps = TPS;
        if (tps <= 0f || tps >= SYNC_TPS_FLOOR) {
            return 1.0f;
        }
        return MathHelper.clamp(NOMINAL_TPS / tps, 1.0f, MAX_TICK_RATIO);
    }

    public float getServerTickMs() {
        if (!isDataFresh() || TPS <= 0f) {
            return 50f;
        }
        return MathHelper.clamp(1000f / TPS, 50f, 50f * MAX_TICK_RATIO);
    }

    public double round(double input) {
        return Math.round(input * 100.0) / 100.0;
    }

    public float getTpsRounded() {
        return (float) (Math.round(round(TPS) * 2) / 2.0);
    }
}
