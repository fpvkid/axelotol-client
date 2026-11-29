package axelotol.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.OptionalInt;

public class EspBoxPipeline {

    public static final int CORNER = 0;
    public static final int FULL = 1;
    public static final int VOLUME = 2;

    private static final Identifier PIPELINE_ID = Identifier.of("axelotol", "pipeline/esp_box");
    private static final Identifier SHADER = Identifier.of("axelotol", "core/esp_box");

    private static final float FIXED_GUI_SCALE = 2.0f;

    public static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("EspBoxData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final int MAX_BATCH = 128;
    private static final int HEADER_FLOATS = 4;
    private static final int INSTANCE_FLOATS = 12;
    private static final int BUFFER_SIZE = (HEADER_FLOATS + MAX_BATCH * INSTANCE_FLOATS) * 4;

    private final UboRing ring = new UboRing("axelotol:esp_box_uniform", BUFFER_SIZE);
    private final float[] pending = new float[MAX_BATCH * INSTANCE_FLOATS];
    private ByteBuffer dataBuffer;
    private FloatBuffer floatView;
    private boolean initialized;
    private int batchCount;
    private boolean flushing;

    private void ensureInitialized() {
        if (initialized) return;

        this.dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        this.floatView = this.dataBuffer.asFloatBuffer();

        initialized = true;
    }

    public void draw(float x, float y, float width, float height, int color, int style,
                     float thickness) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() == null) return;
        if (width <= 0f || height <= 0f || (color >>> 24) == 0) return;
        float right = Math.round((x + width) * FIXED_GUI_SCALE) / FIXED_GUI_SCALE;
        float bottom = Math.round((y + height) * FIXED_GUI_SCALE) / FIXED_GUI_SCALE;
        x = Math.round(x * FIXED_GUI_SCALE) / FIXED_GUI_SCALE;
        y = Math.round(y * FIXED_GUI_SCALE) / FIXED_GUI_SCALE;
        width = right - x;
        height = bottom - y;
        if (width <= 0f || height <= 0f) return;
        thickness = Math.max(1f / FIXED_GUI_SCALE, thickness);

        ensureInitialized();
        if (batchCount >= MAX_BATCH) flush();
        if (batchCount >= MAX_BATCH) return;

        if (!flushing) {
            float pad = thickness + 1.5f;
            Overlap.claim(Overlap.ESP_BOX, x - pad, y - pad, width + pad * 2f, height + pad * 2f);
        }

        int base = batchCount * INSTANCE_FLOATS;
        pending[base] = x;
        pending[base + 1] = y;
        pending[base + 2] = width;
        pending[base + 3] = height;

        float halfMin = Math.min(width, height) * 0.5f;
        pending[base + 4] = Math.min(thickness, halfMin);
        pending[base + 5] = style;
        pending[base + 6] = Math.min(Math.min(Math.max(thickness * 3f, width * 0.22f), 14f), width * 0.5f);
        pending[base + 7] = Math.min(Math.min(Math.max(thickness * 3f, height * 0.12f), 18f), height * 0.5f);
        pending[base + 8] = ((color >> 16) & 0xFF) / 255f;
        pending[base + 9] = ((color >> 8) & 0xFF) / 255f;
        pending[base + 10] = (color & 0xFF) / 255f;
        pending[base + 11] = ((color >>> 24) & 0xFF) / 255f;

        batchCount++;
    }

    public void flush() {
        if (batchCount == 0 || !initialized || flushing) return;
        Overlap.reset(Overlap.ESP_BOX);

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() == null) {
            batchCount = 0;
            return;
        }

        int instances = batchCount;
        batchCount = 0;
        flushing = true;
        try {
            floatView.clear();
            floatView.put(client.getWindow().getFramebufferWidth() / FIXED_GUI_SCALE);
            floatView.put(client.getWindow().getFramebufferHeight() / FIXED_GUI_SCALE);
            floatView.put(FIXED_GUI_SCALE);
            floatView.put(0f);
            floatView.put(pending, 0, instances * INSTANCE_FLOATS);

            dataBuffer.clear();
            dataBuffer.limit(floatView.position() * 4);
            upload(client, instances);
        } finally {
            flushing = false;
        }
    }

    private void upload(MinecraftClient client, int instances) {
        GpuBufferSlice uniformBuffer = ring.write(dataBuffer);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

        try (RenderPass pass = encoder.createRenderPass(
                () -> "axelotol:esp_box_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty())) {

            pass.setPipeline(PIPELINE);

            axelotol.util.render.shader.Scissor.apply(pass);

            pass.setUniform("EspBoxData", uniformBuffer);

            pass.draw(0, instances * 6);
        }
    }

    public void close() {
        batchCount = 0;
        ring.close();
        if (dataBuffer != null) {
            MemoryUtil.memFree(dataBuffer);
            dataBuffer = null;
            floatView = null;
        }
        initialized = false;
    }
}
