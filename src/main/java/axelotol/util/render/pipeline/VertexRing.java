package axelotol.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.MappableRingBuffer;
import net.vulkanmod.render.engine.FrameUploadDevice;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public final class VertexRing implements AutoCloseable {
    public record Slice(GpuBuffer buffer, int first, int count) {}

    private final String label;
    private final int stride, capacity;
    private final List<MappableRingBuffer> pages = new ArrayList<>();
    private long frame = -1;
    private int page, cursor;

    public VertexRing(String label, int stride, int capacity) {
        if (stride <= 0 || capacity <= 0) throw new IllegalArgumentException("Invalid vertex capacity");
        this.label = label;
        this.stride = stride;
        this.capacity = capacity;
    }

    public Slice write(ByteBuffer data) {
        int bytes = data.remaining(), count = bytes / stride;
        if (bytes == 0 || bytes % stride != 0 || count > capacity) throw new IllegalArgumentException("Invalid vertex data size");
        if (RenderSystem.getDevice() instanceof FrameUploadDevice device) {
            var slice = device.uploadVertices(data, stride);
            if (slice != null) return new Slice(slice.buffer(), Math.toIntExact(slice.offset() / stride), count);
        }
        if (frame != UboRing.frame()) {
            for (int i = 0; i <= page && i < pages.size(); i++) pages.get(i).rotate();
            frame = UboRing.frame();
            page = cursor = 0;
        }
        if (cursor + count > capacity) {
            page++;
            cursor = 0;
        }
        if (page == pages.size()) pages.add(new MappableRingBuffer(() -> label,
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, Math.multiplyExact(stride, capacity)));
        GpuBuffer buffer = pages.get(page).getBlocking();
        try (var mapped = RenderSystem.getDevice().createCommandEncoder().mapBuffer(buffer.slice((long) cursor * stride, bytes), false, true)) {
            mapped.data().put(0, data, data.position(), bytes);
        }
        Slice slice = new Slice(buffer, cursor, count);
        cursor += count;
        return slice;
    }

    @Override
    public void close() {
        for (MappableRingBuffer buffer : pages) buffer.close();
        pages.clear();
        page = cursor = 0;
        frame = -1;
    }
}
