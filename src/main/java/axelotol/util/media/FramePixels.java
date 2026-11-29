package axelotol.util.media;

import org.lwjgl.system.MemoryUtil;
import java.nio.ByteBuffer;

final class FramePixels {
    private FramePixels() {}

    static void toBgra(ByteBuffer source, long destination, int width, int height, boolean bgra, boolean flipRows) {
        int rowBytes = Math.multiplyExact(width, 4);
        long bytes = Math.multiplyExact((long) rowBytes, height);
        if (source.remaining() < bytes) throw new IllegalArgumentException("Incomplete private frame");
        if (!flipRows) {
            MemoryUtil.memCopy(MemoryUtil.memAddress(source), destination, bytes);
        } else {
            for (int y = 0; y < height; y++) {
                MemoryUtil.memCopy(MemoryUtil.memAddress(source) + (long) (height - 1 - y) * rowBytes,
                        destination + (long) y * rowBytes, rowBytes);
            }
        }
        if (!bgra) swapChannels(destination, bytes, false);
    }

    static void toRgba(ByteBuffer source, long destination, int width, int height, boolean bgra, boolean flipRows) {
        int rowBytes = Math.multiplyExact(width, 4);
        long bytes = Math.multiplyExact((long) rowBytes, height);
        if (source.remaining() < bytes) throw new IllegalArgumentException("Incomplete private frame");
        for (int y = 0; y < height; y++) {
            int sourceY = flipRows ? height - 1 - y : y;
            MemoryUtil.memCopy(MemoryUtil.memAddress(source) + (long) sourceY * rowBytes,
                    destination + (long) y * rowBytes, rowBytes);
        }
        if (bgra) swapChannels(destination, bytes, false);
    }

    static void toOpaqueBgra(ByteBuffer source, long destination, int bytes) {
        if (source.remaining() != bytes) throw new IllegalArgumentException("Incomplete overlay frame");
        MemoryUtil.memCopy(MemoryUtil.memAddress(source), destination, bytes);
        swapChannels(destination, bytes, true);
    }

    private static void swapChannels(long data, long bytes, boolean opaque) {
        for (long offset = 0; offset < bytes; offset += 4) {
            int color = MemoryUtil.memGetInt(data + offset);
            int swapped = (color & 0xFF00FF00) | ((color & 0x00FF0000) >>> 16) | ((color & 0x000000FF) << 16);
            MemoryUtil.memPutInt(data + offset, opaque ? swapped | 0xFF000000 : swapped);
        }
    }
}
