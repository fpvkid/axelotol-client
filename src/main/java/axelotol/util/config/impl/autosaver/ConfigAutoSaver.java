package axelotol.util.config.impl.autosaver;

import axelotol.util.config.impl.consolelogger.Logger;
import axelotol.util.config.unit.ConfigRegistry;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

public class ConfigAutoSaver {

    private static final long SAVE_INTERVAL_MS = 30_000;
    private static final long INITIAL_DELAY_MS = 15_000;
    private static final long SAVE_DELAY_MS = 1_200;

    private final ScheduledExecutorService executor;
    private final BooleanSupplier saveTask;
    private final AtomicBoolean running;
    private final AtomicBoolean saving;
    private final AtomicLong lastSaveTime;
    private final AtomicLong dirtyVersion;
    private final AtomicLong savedVersion;
    private final Object scheduleLock = new Object();
    private ScheduledFuture<?> periodicTask;
    private ScheduledFuture<?> delayedTask;

    public ConfigAutoSaver(BooleanSupplier saveTask) {
        this.saveTask = saveTask;
        this.running = new AtomicBoolean(false);
        this.saving = new AtomicBoolean(false);
        this.lastSaveTime = new AtomicLong(0);
        this.dirtyVersion = new AtomicLong(0);
        this.savedVersion = new AtomicLong(0);
        this.executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "Axelotol-ConfigAutoSaver");
            thread.setDaemon(true);
            thread.setPriority(Thread.MIN_PRIORITY);
            return thread;
        });
    }

    public void start() {
        if (axelotol.util.panic.SelfDestructGuard.isActive()) return;
        if (running.compareAndSet(false, true)) {
            periodicTask = executor.scheduleWithFixedDelay(
                    this::saveIfDirty,
                    INITIAL_DELAY_MS,
                    SAVE_INTERVAL_MS,
                    TimeUnit.MILLISECONDS
            );
        }
    }

    public void markDirty() {
        if (axelotol.util.panic.SelfDestructGuard.isActive() || !running.get()) return;
        dirtyVersion.incrementAndGet();
        synchronized (scheduleLock) {
            if (delayedTask != null) {
                delayedTask.cancel(false);
            }
            delayedTask = executor.schedule(this::saveIfDirty, SAVE_DELAY_MS, TimeUnit.MILLISECONDS);
        }
    }

    public void submit(Runnable task) {
        try {
            executor.execute(task);
        } catch (RejectedExecutionException rejected) {
            task.run();
        }
    }

    public void markSaved() {
        savedVersion.set(dirtyVersion.get());
        lastSaveTime.set(System.currentTimeMillis());
    }

    private void saveIfDirty() {
        if (axelotol.util.panic.SelfDestructGuard.isActive() || !running.get()) return;
        long version = dirtyVersion.get();
        if (version <= savedVersion.get() && !ConfigRegistry.hasDirty()) return;
        if (!saving.compareAndSet(false, true)) return;
        try {
            if (saveTask.getAsBoolean()) {
                savedVersion.updateAndGet(current -> Math.max(current, version));
                lastSaveTime.set(System.currentTimeMillis());
            }
        } catch (Exception e) {
            Logger.error("AutoConfiguration: AutoSave failed! " + e.getMessage());
        } finally {
            saving.set(false);
        }
    }

    public void stop() {
        running.set(false);
        if (periodicTask != null) {
            periodicTask.cancel(false);
        }
        synchronized (scheduleLock) {
            if (delayedTask != null) {
                delayedTask.cancel(false);
                delayedTask = null;
            }
        }
    }

    public void shutdown() {
        stop();
        executor.shutdown();
        try {
            if (!executor.awaitTermination(3, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public long getLastSaveTime() {
        return lastSaveTime.get();
    }

    public boolean isRunning() {
        return running.get();
    }

    public boolean isDirty() {
        return dirtyVersion.get() > savedVersion.get();
    }
}
