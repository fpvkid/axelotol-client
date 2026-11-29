package axelotol.modules.module.script;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

public final class ScriptTimers {

    public interface Callback {
        void run();
    }

    private static final class Task {
        final int id;
        final long interval;
        final boolean repeating;
        final Callback callback;
        long dueAt;
        boolean queued;

        Task(int id, long dueAt, long interval, boolean repeating, Callback callback) {
            this.id = id;
            this.dueAt = dueAt;
            this.interval = interval;
            this.repeating = repeating;
            this.callback = callback;
        }
    }

    private final AtomicInteger nextId = new AtomicInteger(1);
    private final LinkedHashMap<Integer, Task> tasks = new LinkedHashMap<>();
    private final LongSupplier clock;

    public ScriptTimers() {
        this(() -> System.nanoTime() / 1_000_000L);
    }

    ScriptTimers(LongSupplier clock) {
        this.clock = clock;
    }

    public int after(long delayMillis, Callback callback) {
        return schedule(delayMillis, 0L, false, callback);
    }

    public int every(long intervalMillis, Callback callback) {
        return schedule(intervalMillis, intervalMillis, true, callback);
    }

    private int schedule(long delayMillis, long interval, boolean repeating, Callback callback) {
        if (callback == null) {
            return -1;
        }
        long delay = Math.min(Math.max(0L, delayMillis), Long.MAX_VALUE / 2);
        long period = Math.min(Math.max(1L, interval), Long.MAX_VALUE / 2);
        int id = nextId.getAndIncrement();
        synchronized (tasks) {
            tasks.put(id, new Task(id, clock.getAsLong() + delay, period, repeating, callback));
        }
        return id;
    }

    public boolean clear(int id) {
        synchronized (tasks) {
            return tasks.remove(id) != null;
        }
    }

    public void clearAll() {
        synchronized (tasks) {
            tasks.clear();
        }
    }

    public int size() {
        synchronized (tasks) {
            return tasks.size();
        }
    }

    public void pump(ScriptErrorSink errorSink) {
        List<Task> due = null;
        long now = clock.getAsLong();
        synchronized (tasks) {
            if (tasks.isEmpty()) return;
            for (Task task : tasks.sequencedValues().reversed()) {
                if (task.queued || now - task.dueAt < 0) continue;
                if (due == null) due = new ArrayList<>();
                due.add(task);
                task.queued = true;
                if (task.repeating) task.dueAt = now + task.interval;
            }
        }
        if (due == null) return;
        try {
            for (Task task : due) {
                synchronized (tasks) {
                    if (tasks.get(task.id) != task) continue;
                    if (!task.repeating) tasks.remove(task.id);
                }
                try {
                    task.callback.run();
                } catch (Exception exception) {
                    if (errorSink != null) errorSink.onScriptError("timer#" + task.id, exception);
                }
            }
        } finally {
            synchronized (tasks) {
                for (Task task : due) task.queued = false;
            }
        }
    }

    public interface ScriptErrorSink {
        void onScriptError(String source, Throwable throwable);
    }
}
