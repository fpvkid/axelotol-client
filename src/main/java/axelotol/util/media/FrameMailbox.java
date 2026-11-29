package axelotol.util.media;

final class FrameMailbox<T extends AutoCloseable> implements AutoCloseable {
    private T pending;
    private boolean closed;

    boolean offer(T value) {
        T discarded;
        boolean accepted;
        synchronized (this) {
            accepted = !closed;
            discarded = accepted ? pending : value;
            if (accepted) pending = value;
        }
        release(discarded);
        return accepted;
    }

    synchronized T take() {
        T value = pending;
        pending = null;
        return value;
    }

    @Override
    public void close() {
        T discarded;
        synchronized (this) {
            closed = true;
            discarded = pending;
            pending = null;
        }
        release(discarded);
    }

    private static void release(AutoCloseable value) {
        if (value == null) return;
        try { value.close(); }
        catch (RuntimeException error) { throw error; }
        catch (Exception error) { throw new IllegalStateException("Could not release a private frame", error); }
    }
}
