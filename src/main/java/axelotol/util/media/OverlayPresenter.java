package axelotol.util.media;

import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinUser;
import axelotol.util.perf.Lag;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

final class OverlayPresenter implements AutoCloseable {
    interface Surface extends AutoCloseable {
        boolean ownerVisible();
        void present(PrivateFrame frame, boolean cursor);
        void hide();
        void pump();
        @Override void close();
    }

    interface Factory { Surface open(); }

    private final FrameMailbox<PrivateFrame> frames = new FrameMailbox<>();
    private final CountDownLatch ready = new CountDownLatch(1);
    private final CountDownLatch finished = new CountDownLatch(1);
    private final Thread thread;
    private final SelfmediaMetrics metrics;
    private volatile boolean running = true, ownerVisible, cursor;
    private volatile Throwable failure;

    OverlayPresenter(long owner, SelfmediaMetrics metrics) { this(() -> new WindowsSurface(owner), metrics); }

    OverlayPresenter(Factory factory) { this(factory, new SelfmediaMetrics()); }

    private OverlayPresenter(Factory factory, SelfmediaMetrics metrics) {
        this.metrics = metrics;
        thread = new Thread(() -> run(factory), "axelotol-selfmedia-window");
        thread.setDaemon(true);
        thread.start();
        try {
            if (!ready.await(3, TimeUnit.SECONDS)) {
                close();
                throw new IllegalStateException("Private window creation timed out");
            }
        } catch (InterruptedException interrupted) {
            close();
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Private window creation interrupted", interrupted);
        }
        if (failure != null) {
            close();
            throw new IllegalStateException("Private window creation failed", failure);
        }
    }

    boolean ownerVisible() { return running && ownerVisible; }

    Throwable failure() { return failure; }

    void setCursor(boolean value) { cursor = value; }

    void offer(PrivateFrame frame) {
        frames.offer(frame);
        LockSupport.unpark(thread);
    }

    private void run(Factory factory) {
        Surface surface = null;
        try {
            surface = factory.open();
            ownerVisible = surface.ownerVisible();
            ready.countDown();
            while (running) {
                surface.pump();
                ownerVisible = surface.ownerVisible();
                PrivateFrame frame = frames.take();
                if (frame != null) {
                    try (frame) {
                        if (ownerVisible) {
                            long start = System.nanoTime();
                            surface.present(frame, cursor);
                            metrics.window(System.nanoTime() - start);
                        }
                        else surface.hide();
                    }
                } else if (!ownerVisible) {
                    surface.hide();
                }
                LockSupport.parkNanos(2_000_000L);
            }
        } catch (RuntimeException | LinkageError error) {
            failure = error;
            if (ready.getCount() == 0) Lag.LOG.error("Selfmedia desktop presentation failed", error);
        } finally {
            running = false;
            ownerVisible = false;
            ready.countDown();
            frames.close();
            try { if (surface != null) surface.close(); }
            finally { finished.countDown(); }
        }
    }

    @Override
    public void close() {
        running = false;
        ownerVisible = false;
        frames.close();
        LockSupport.unpark(thread);

    }

    boolean awaitClosed(long timeout, TimeUnit unit) throws InterruptedException {
        return finished.await(timeout, unit);
    }

    private static final class WindowsSurface implements Surface {
        private final ExcludedOverlay overlay;
        private final WinUser.MSG message = new WinUser.MSG();

        WindowsSurface(long owner) { overlay = new ExcludedOverlay(owner); }
        @Override public boolean ownerVisible() { return overlay.ownerVisible(); }
        @Override public void present(PrivateFrame frame, boolean cursor) {
            overlay.presentBgra(frame.pixels(), frame.width(), frame.height(), cursor);
        }
        @Override public void hide() { overlay.hide(); }
        @Override public void pump() {
            while (User32.INSTANCE.PeekMessage(message, null, 0, 0, 1)) {
                User32.INSTANCE.TranslateMessage(message);
                User32.INSTANCE.DispatchMessage(message);
            }
        }
        @Override public void close() { overlay.close(); }
    }
}
