package axelotol.util.media;

public final class CaptureContext implements AutoCloseable {
    private static Thread owner;
    private static int depth;
    private boolean closed;

    private CaptureContext() {
        Thread current = Thread.currentThread();
        if (depth != 0 && owner != current) throw new IllegalStateException("Capture pass belongs to another thread");
        owner = current;
        depth++;
    }

    public static CaptureContext cleanPass() {
        return new CaptureContext();
    }

    public static boolean isCleanPass() {
        return depth != 0 && owner == Thread.currentThread();
    }

    @Override
    public void close() {
        if (closed) return;
        if (owner != Thread.currentThread()) throw new IllegalStateException("Capture pass closed on another thread");
        closed = true;
        if (--depth == 0) owner = null;
    }
}
