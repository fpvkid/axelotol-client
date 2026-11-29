package axelotol.util.media;

import java.util.HashSet;
import java.util.Set;

final class PrivateFrameQueue {
    record Ticket(long generation, long sequence) {}

    private final int capacity;
    private final Set<Long> pending = new HashSet<>();
    private long generation, sequence, published, nextFrame;

    PrivateFrameQueue(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("Invalid readback capacity");
        this.capacity = capacity;
    }

    Ticket begin(long now, int fps) {
        if (fps < 1) throw new IllegalArgumentException("Invalid private frame rate");
        long interval = 1_000_000_000L / fps;
        long jitter = Math.min(1_000_000L, interval / 8);
        if (pending.size() >= capacity || now + jitter < nextFrame) return null;
        Ticket ticket = new Ticket(generation, ++sequence);
        pending.add(ticket.sequence());

        if (nextFrame == 0 || now - nextFrame > interval) nextFrame = now;
        nextFrame += interval;
        return ticket;
    }

    boolean complete(Ticket ticket) {
        if (!discard(ticket) || ticket.sequence() <= published) return false;
        published = ticket.sequence();
        return true;
    }

    boolean discard(Ticket ticket) {
        return ticket.generation() == generation && pending.remove(ticket.sequence());
    }

    void reset() {
        generation++;
        pending.clear();
        sequence = published = nextFrame = 0;
    }
}
