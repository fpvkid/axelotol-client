package axelotol.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import net.minecraft.client.gl.DynamicUniformStorage;
import net.vulkanmod.render.engine.FrameUploadDevice;

public final class UboRing implements AutoCloseable {
    private static long frame;
    private final String label;
    private final int size;
    private final Upload[] uploads = {new Upload(), new Upload()};
    private DynamicUniformStorage<Upload> storage;
    private long epoch;
    private int cursor;

    public UboRing(String label, int size) {
        this.label = label;
        this.size = size;
    }

    public static void beginFrame() {
        frame++;
    }

    public static long frame() {
        return frame;
    }

    public int size() {
        return size;
    }

    public GpuBufferSlice write(ByteBuffer data) {
        if (data.remaining() > size) throw new IllegalArgumentException("Uniform data exceeds " + size + " bytes");
        if (RenderSystem.getDevice() instanceof FrameUploadDevice device) {
            GpuBufferSlice slice = device.uploadUniform(data, size);
            if (slice != null) return slice;
        }
        if (storage == null) {
            storage = new DynamicUniformStorage<>(label, size, 16);
            epoch = frame;
        } else if (epoch != frame) {
            storage.clear();
            epoch = frame;
        }
        Upload upload = uploads[cursor ^= 1];
        upload.data = data;
        GpuBufferSlice slice = storage.write(upload);
        upload.data = null;
        return slice;
    }

    @Override
    public void close() {
        if (storage != null) storage.close();
        storage = null;
        for (Upload upload : uploads) upload.data = null;
        cursor = 0;
    }

    private static final class Upload implements DynamicUniformStorage.Uploadable {
        ByteBuffer data;

        @Override
        public void write(ByteBuffer target) {
            target.put(0, data, data.position(), data.remaining());
        }
    }
}
