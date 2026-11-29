package axelotol.modules.impl.player.itemscroller;

import java.util.HashSet;
import java.util.Set;

public final class Sweep {
    private static final long HOLD = 150_000_000L;
    private final Set<Integer> visited = new HashSet<>();
    private int source = -1;
    private long startedAt;
    private boolean active;

    public void begin(int slot, long now, boolean immediate) {
        visited.clear();
        source = slot;
        startedAt = now;
        active = immediate;
    }

    public int source() {
        return source;
    }

    public boolean update(int slot, long now) {
        if (source < 0) return false;
        if (slot >= 0 && slot != source || now - startedAt >= HOLD) active = true;
        return active;
    }

    public boolean visit(int slot) {
        return active && slot >= 0 && visited.add(slot);
    }

    public void clear() {
        visited.clear();
        source = -1;
        active = false;
    }
}
