package axelotol.util.media;

import org.lwjgl.system.MemoryUtil;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

final class PrivateFrame implements AutoCloseable {
    private final ByteBuffer pixels;
    private final int width, height;
    private final AtomicBoolean closed = new AtomicBoolean();

    private PrivateFrame(ByteBuffer pixels, int width, int height) {
        this.pixels = pixels;
        this.width = width;
        this.height = height;
    }

    static PrivateFrame copy(ByteBuffer source, int width, int height, boolean bgra, boolean flipRows) {
        int bytes = Math.multiplyExact(Math.multiplyExact(width, height), 4);
        ByteBuffer pixels = MemoryUtil.memAlloc(bytes);
        try {
            FramePixels.toBgra(source, MemoryUtil.memAddress(pixels), width, height, bgra, flipRows);
            return new PrivateFrame(pixels, width, height);
        } catch (RuntimeException | Error error) {
            MemoryUtil.memFree(pixels);
            throw error;
        }
    }

    ByteBuffer pixels() {
        if (closed.get()) throw new IllegalStateException("Private frame is closed");
        return pixels;
    }
    int width() { return width; }
    int height() { return height; }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) MemoryUtil.memFree(pixels);
    }
}
