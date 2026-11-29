package axelotol.modules.module.script;

import axelotol.modules.module.ScriptModule;
import org.mozilla.javascript.Function;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class ScriptTaskApi {
    private static final class TickTask {
        final int id;
        final int interval;
        final boolean repeating;
        final Function action;
        final Function condition;
        int remaining;
        int timeout;

        TickTask(int id, int delay, boolean repeating, Function action, Function condition, int timeout) {
            this.id = id;
            this.interval = Math.max(1, delay);
            this.remaining = Math.max(1, delay);
            this.repeating = repeating;
            this.action = action;
            this.condition = condition;
            this.timeout = timeout;
        }
    }

    private final ScriptModule owner;
    private final List<TickTask> tasks = new ArrayList<>();
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Map<String, Integer> debounces = new HashMap<>();
    private int nextId = 1;

    public ScriptTaskApi(ScriptModule owner) {
        this.owner = owner;
    }

    public int inTicks(int ticks, Function fn) {
        if (fn == null) return -1;
        int id = nextId++;
        synchronized (tasks) {
            tasks.add(new TickTask(id, Math.max(1, ticks), false, fn, null, 0));
        }
        return id;
    }

    public int everyTicks(int ticks, Function fn) {
        if (fn == null) return -1;
        int id = nextId++;
        synchronized (tasks) {
            tasks.add(new TickTask(id, Math.max(1, ticks), true, fn, null, 0));
        }
        return id;
    }

    public int waitUntil(Function condition, Function thenFn) {
        return waitUntil(condition, thenFn, 200);
    }

    public int waitUntil(Function condition, Function thenFn, int timeoutTicks) {
        if (condition == null || thenFn == null) return -1;
        int id = nextId++;
        synchronized (tasks) {
            tasks.add(new TickTask(id, 1, false, thenFn, condition, Math.max(1, timeoutTicks)));
        }
        return id;
    }

    public boolean cooldown(String key, double millis) {
        if (key == null) return false;
        long now = System.currentTimeMillis();
        Long readyAt = cooldowns.get(key);
        if (readyAt != null && now < readyAt) return false;
        cooldowns.put(key, now + Math.max(0L, (long) millis));
        return true;
    }

    public long remaining(String key) {
        if (key == null) return 0L;
        Long readyAt = cooldowns.get(key);
        return readyAt == null ? 0L : Math.max(0L, readyAt - System.currentTimeMillis());
    }

    public boolean throttle(String key, double millis, Function fn) {
        if (fn == null || !cooldown(key, millis)) return false;
        owner.fire(fn);
        return true;
    }

    public void debounce(String key, double millis, Function fn) {
        if (key == null || fn == null) return;
        Integer prev = debounces.remove(key);
        if (prev != null) owner.clearTimer(prev);
        int id = owner.after(Math.max(1.0, millis), fn);
        debounces.put(key, id);
    }

    public boolean cancel(int id) {
        synchronized (tasks) {
            return tasks.removeIf(t -> t.id == id);
        }
    }

    public int activeCount() {
        synchronized (tasks) {
            return tasks.size();
        }
    }

    public void clear() {
        synchronized (tasks) {
            tasks.clear();
        }
        cooldowns.clear();
        debounces.clear();
    }

    public void tick() {
        List<TickTask> due = new ArrayList<>();
        synchronized (tasks) {
            if (tasks.isEmpty()) return;
            Iterator<TickTask> it = tasks.iterator();
            while (it.hasNext()) {
                TickTask task = it.next();
                if (task.condition != null) {
                    due.add(task);
                    continue;
                }
                task.remaining--;
                if (task.remaining <= 0) {
                    due.add(task);
                    if (task.repeating) task.remaining = task.interval;
                    else it.remove();
                }
            }
        }
        for (TickTask task : due) {
            if (task.condition != null) {
                boolean matched = owner.evalBool(task.condition);
                if (matched) {
                    cancel(task.id);
                    owner.fire(task.action);
                } else {
                    task.timeout--;
                    if (task.timeout <= 0) cancel(task.id);
                }
            } else {
                owner.fire(task.action);
            }
        }
    }
}
