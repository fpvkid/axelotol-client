package axelotol.util.media;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.Framebuffer;
import net.vulkanmod.render.engine.VkGpuTexture;
import org.lwjgl.vulkan.VK10;

import java.nio.ByteOrder;
import java.util.function.Consumer;
import java.util.ArrayList;
import java.util.List;

public final class PrivateFrameReadback implements AutoCloseable {
    private final List<Slot> slots = new ArrayList<>();
    private final SelfmediaMetrics metrics;
    private boolean closed;

    PrivateFrameReadback(SelfmediaMetrics metrics) { this.metrics = metrics; }

    void capture(Framebuffer framebuffer, Consumer<PrivateFrame> consumer) {
        if (closed) throw new IllegalStateException("Private readback is closed");
        var texture = framebuffer.getColorAttachment();
        if (texture == null) throw new IllegalStateException("Private framebuffer is incomplete");
        int w = texture.getWidth(0), h = texture.getHeight(0);
        long bytes = Math.multiplyExact((long) Math.multiplyExact(w, 4), h);
        boolean vulkan = texture instanceof VkGpuTexture;
        boolean bgra = vulkan && ((VkGpuTexture) texture).getVulkanImage().format == VK10.VK_FORMAT_B8G8R8A8_UNORM;
        var device = RenderSystem.getDevice();
        Slot slot = acquire(bytes);
        var buffer = slot.buffer;
        var encoder = device.createCommandEncoder();
        try {
            encoder.copyTextureToBuffer(texture, buffer, 0, () -> {
                try (var mapped = encoder.mapBuffer(buffer, true, false)) {
                    var data = mapped.data().order(ByteOrder.nativeOrder());
                    long started = System.nanoTime();
                    PrivateFrame image = PrivateFrame.copy(data, w, h, bgra, !vulkan);
                    metrics.copy(System.nanoTime() - started);
                    try {
                        consumer.accept(image);
                    } catch (Throwable error) {
                        image.close();
                        throw error;
                    }
                } finally {
                    release(slot);
                }
            }, 0);
        } catch (RuntimeException | Error error) {
            release(slot);
            throw error;
        }
    }

    private Slot acquire(long bytes) {
        for (Slot slot : slots) {
            if (!slot.busy) {
                if (slot.buffer.size() != bytes) {
                    slot.buffer.close();
                    slot.buffer = allocate(bytes);
                }
                slot.busy = true;
                return slot;
            }
        }
        if (slots.size() == 3) throw new IllegalStateException("Too many private readbacks");
        Slot slot = new Slot(allocate(bytes));
        slot.busy = true;
        slots.add(slot);
        return slot;
    }

    private static GpuBuffer allocate(long bytes) {
        return RenderSystem.getDevice().createBuffer(() -> "axelotol:private_frame_readback",
                GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ, bytes);
    }

    private void release(Slot slot) {
        slot.busy = false;
        if (closed && !slot.buffer.isClosed()) slot.buffer.close();
    }

    @Override
    public void close() {
        closed = true;
        for (Slot slot : slots) if (!slot.busy && !slot.buffer.isClosed()) slot.buffer.close();
    }

    private static final class Slot {
        private GpuBuffer buffer;
        private boolean busy;
        private Slot(GpuBuffer buffer) { this.buffer = buffer; }
    }
}
