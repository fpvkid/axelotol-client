package axelotol.modules.impl.combat.web;

import net.minecraft.util.math.BlockPos;

public final class WebLavaTracker {
    public static final long DEFAULT_CONFIRM_TIMEOUT_MS = 500L;
    public static final long DEFAULT_DRAIN_RETRY_MS = 350L;
    public static final long MAX_CYCLE_DURATION_MS = 3200L;
    public static final long ABORT_RETRY_COOLDOWN_MS = 150L;
    public static final long HOLD_BEFORE_PICKUP_MS = 140L;
    public static final int MAX_DRAIN_ATTEMPTS = 6;

    public enum State {
        IDLE,
        WAITING_FOR_SOURCE,
        READY_TO_PICKUP,
        WAITING_FOR_DRAIN
    }

    private State state = State.IDLE;
    private BlockPos activePos;
    private long cycleStartMs = -1L;
    private long pouredAtMs = -1L;
    private long sourceSeenAtMs = -1L;
    private long drainSentAtMs = -1L;
    private long lastCompletedMs = -1L;
    private long lastAbortedMs = -1L;
    private int drainAttempts;

    public State state() {
        return state;
    }

    public BlockPos activePos() {
        return activePos;
    }

    public int drainAttempts() {
        return drainAttempts;
    }

    public boolean isActive() {
        return state != State.IDLE && activePos != null;
    }

    public void reset() {
        state = State.IDLE;
        activePos = null;
        cycleStartMs = -1L;
        pouredAtMs = -1L;
        sourceSeenAtMs = -1L;
        drainSentAtMs = -1L;
        drainAttempts = 0;
    }

    public void resetAll() {
        reset();
        lastCompletedMs = -1L;
        lastAbortedMs = -1L;
    }

    public void onPourSent(BlockPos pos, long nowMs) {
        if (pos == null) return;
        activePos = pos.toImmutable();
        state = State.WAITING_FOR_SOURCE;
        cycleStartMs = nowMs;
        pouredAtMs = nowMs;
        sourceSeenAtMs = -1L;
        drainSentAtMs = -1L;
        drainAttempts = 0;
    }

    public void onDrainSent(long nowMs) {
        if (activePos == null) return;
        state = State.WAITING_FOR_DRAIN;
        drainSentAtMs = nowMs;
        drainAttempts++;
    }

    public void syncWorld(long nowMs, boolean posHasLavaSource) {
        syncWorld(nowMs, posHasLavaSource, DEFAULT_CONFIRM_TIMEOUT_MS, DEFAULT_DRAIN_RETRY_MS);
    }

    public void syncWorld(long nowMs, boolean posHasLavaSource, long confirmTimeoutMs, long drainRetryMs) {
        if (state == State.IDLE || activePos == null) return;

        long safeConfirmTimeout = Math.max(200L, confirmTimeoutMs);
        long safeDrainRetry = Math.max(150L, drainRetryMs);

        switch (state) {
            case WAITING_FOR_SOURCE -> {
                if (posHasLavaSource) {
                    state = State.READY_TO_PICKUP;
                    sourceSeenAtMs = nowMs;
                } else if (nowMs - pouredAtMs >= safeConfirmTimeout) {
                    abortCycle(nowMs);
                }
            }
            case READY_TO_PICKUP -> {
                if (!posHasLavaSource) {
                    completeCycle(nowMs);
                } else if (nowMs - cycleStartMs >= MAX_CYCLE_DURATION_MS) {
                    abortCycle(nowMs);
                }
            }
            case WAITING_FOR_DRAIN -> {
                if (!posHasLavaSource) {
                    completeCycle(nowMs);
                } else if (nowMs - cycleStartMs >= MAX_CYCLE_DURATION_MS) {
                    abortCycle(nowMs);
                } else if (nowMs - drainSentAtMs >= safeDrainRetry) {
                    if (drainAttempts < MAX_DRAIN_ATTEMPTS) {
                        state = State.READY_TO_PICKUP;
                    } else {
                        abortCycle(nowMs);
                    }
                }
            }
            case IDLE -> {}
        }
    }

    public boolean canAttemptPickup(long nowMs, long pickupDelayMs) {
        if (state != State.READY_TO_PICKUP || activePos == null || sourceSeenAtMs < 0L) {
            return false;
        }
        return nowMs - sourceSeenAtMs >= Math.max(0L, pickupDelayMs);
    }

    public boolean shouldHoldAim(long nowMs, long pickupDelayMs) {
        if (!isActive()) return false;
        return switch (state) {
            case WAITING_FOR_SOURCE, WAITING_FOR_DRAIN -> true;
            case READY_TO_PICKUP -> {
                if (sourceSeenAtMs < 0L) yield true;
                long readyAt = sourceSeenAtMs + Math.max(0L, pickupDelayMs);
                yield readyAt - nowMs <= HOLD_BEFORE_PICKUP_MS;
            }
            case IDLE -> false;
        };
    }

    public boolean canStartNewPour(long nowMs, long cooldownMs) {
        if (state != State.IDLE) return false;
        if (lastCompletedMs >= 0L && nowMs - lastCompletedMs < Math.max(0L, cooldownMs)) {
            return false;
        }
        return lastAbortedMs < 0L || nowMs - lastAbortedMs >= ABORT_RETRY_COOLDOWN_MS;
    }

    private void completeCycle(long nowMs) {
        lastCompletedMs = nowMs;
        reset();
    }

    private void abortCycle(long nowMs) {
        lastAbortedMs = nowMs;
        reset();
    }
}
