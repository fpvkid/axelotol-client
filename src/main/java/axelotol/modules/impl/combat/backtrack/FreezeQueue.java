package axelotol.modules.impl.combat.backtrack;

import java.util.ArrayDeque;
import java.util.List;

public final class FreezeQueue<T> {
    private final ArrayDeque<T> entries = new ArrayDeque<>();
    private final int limit;
    private long until;

    public FreezeQueue(int limit) {
        if (limit < 1) throw new IllegalArgumentException("limit");
        this.limit = limit;
    }

    public boolean offer(T value, long now, long delay) {
        if (entries.size() >= limit) return false;
        if (entries.isEmpty()) until = now + Math.max(0, delay);
        entries.addLast(value);
        return true;
    }

    public boolean ready(long now) {
        return !entries.isEmpty() && now >= until;
    }

    public int size() {
        return entries.size();
    }

    public long remaining(long now) {
        return entries.isEmpty() ? 0 : Math.max(0, until - now);
    }

    public List<T> drain() {
        List<T> result = List.copyOf(entries);
        entries.clear();
        until = 0;
        return result;
    }
}
