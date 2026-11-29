package axelotol.util.network;

import java.util.ArrayDeque;
import java.util.function.Consumer;

public final class TickQueue<T> {
    private final ArrayDeque<T> queue = new ArrayDeque<>();
    private Object owner;
    private Consumer<T> sender;
    private long until;

    public synchronized void open(Object connection, long now, Consumer<T> send) {
        flush(connection);
        owner = connection;
        sender = send;
        until = now + 100_000_000L;
    }

    public synchronized boolean offer(Object connection, T packet, long now) {
        if (owner == null) return false;
        if (owner != connection || now >= until || queue.size() >= 32) {
            flush(connection);
            return false;
        }
        queue.addLast(packet);
        return true;
    }

    public synchronized void expire(Object connection, long now) {
        if (owner != connection || now >= until) flush(connection);
    }

    public synchronized void flush(Object connection) {
        Consumer<T> send = owner == connection ? sender : null;
        owner = null;
        sender = null;
        try {
            for (T packet = queue.pollFirst(); packet != null; packet = queue.pollFirst()) {
                if (send != null) send.accept(packet);
            }
        } finally {
            queue.clear();
        }
    }
}
