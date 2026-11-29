package axelotol.modules.impl.render.killeffect;

import java.util.Collection;
import java.util.LinkedHashMap;

public final class KillTracker<T> {
    private final LinkedHashMap<Integer, Hit<T>> hits = new LinkedHashMap<>();
    private final int limit;
    private final long ttl;

    public KillTracker(int limit, long ttl) {
        this.limit = limit;
        this.ttl = ttl;
    }

    public void track(int id, T entity, long now) {
        Hit<T> prev = hits.get(id);
        if (prev != null && prev.entity == entity && prev.confirmed) return;
        hits.remove(id);
        if (hits.size() >= limit) hits.pollFirstEntry();
        hits.put(id, new Hit<>(entity, now));
    }

    public boolean confirm(int id, T entity, long now) {
        Hit<T> hit = hits.get(id);
        if (hit == null || hit.entity != entity || hit.confirmed || now - hit.time >= ttl) return false;
        hit.confirmed = true;
        return true;
    }

    public Hit<T> get(int id) {
        return hits.get(id);
    }

    public Collection<Hit<T>> entries() {
        return hits.values();
    }

    public void expire(long now) {
        hits.values().removeIf(hit -> !hit.confirmed && now - hit.time >= ttl);
    }

    public void clear() {
        hits.clear();
    }

    public static final class Hit<T> {
        public final T entity;
        public final long time;
        public boolean confirmed;

        private Hit(T entity, long time) {
            this.entity = entity;
            this.time = time;
        }
    }
}
