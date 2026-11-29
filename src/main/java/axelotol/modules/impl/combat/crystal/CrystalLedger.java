package axelotol.modules.impl.combat.crystal;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class CrystalLedger {
    private final Map<Long, Entry> entries = new HashMap<>();
    private final boolean fastRetry;
    private double latency = 100;
    private int confirmed;
    private int expired;

    public CrystalLedger() {
        this(false);
    }

    public CrystalLedger(boolean fastRetry) {
        this.fastRetry = fastRetry;
    }

    public boolean hasSent(long key) {
        return entries.containsKey(key);
    }

    public boolean isInFlight(long key, long now) {
        Entry entry = entries.get(key);
        return entry != null && entry.waiting && entry.attempts == 1 && now < entry.until;
    }

    public int attempts(long key) {
        Entry entry = entries.get(key);
        return entry == null ? 0 : entry.attempts;
    }

    public double latency() {
        return latency;
    }

    public boolean blocked(long key, long now) {
        Entry entry = entries.get(key);
        if (entry == null) return false;
        if (entry.waiting && now >= entry.until) {
            entry.waiting = false;
            long backoff = fastRetry
                    ? Math.min(220L, 25L << Math.min(3, entry.attempts - 1))
                    : Math.min(800L, 50L << Math.min(4, entry.attempts - 1));
            entry.until = now + backoff;
            expired++;
        }
        return now < entry.until;
    }

    public void sent(long key, long now, int ping) {
        Entry entry = entries.computeIfAbsent(key, k -> new Entry());
        entry.attempts++;
        entry.sent = now;
        double rtt = ping > 0 ? Math.min(latency, ping * 1.5 + 40.0) : latency;
        long wait = fastRetry
                ? Math.clamp(Math.round(Math.max(rtt * 1.45, ping + 55.0)), 75L, 700L)
                : Math.clamp(Math.round(Math.max(rtt * 2.0, ping + 90.0)), 140L, 1200L);
        entry.until = now + wait;
        entry.waiting = true;
    }

    public void cancel(long key) {
        entries.remove(key);
    }

    public boolean confirm(long key, long now) {
        Entry entry = entries.remove(key);
        if (entry == null) return false;
        if (entry.waiting && now >= entry.sent) {
            long sample = Math.clamp(now - entry.sent, 10L, 1200L);
            latency = latency * 0.75 + sample * 0.25;
        }
        confirmed++;
        return true;
    }

    public Set<Long> keys() {
        return Set.copyOf(entries.keySet());
    }

    public void prune(long now) {
        entries.entrySet().removeIf(e -> now - e.getValue().sent > 5000);
    }

    public int confirmed() { return confirmed; }
    public int expired() { return expired; }

    public void clear() {
        entries.clear();
        latency = 100;
        confirmed = 0;
        expired = 0;
    }

    private static final class Entry {
        long sent;
        double until;
        int attempts;
        boolean waiting;
    }
}
