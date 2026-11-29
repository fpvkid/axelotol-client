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
import java.util.OptionalDouble;
import java.util.OptionalInt;

public class OutlinePipeline {

    private static final Identifier PIPELINE_ID = Identifier.of("axelotol", "pipeline/outline");
    private static final Identifier VERTEX_SHADER = Identifier.of("axelotol", "core/outline");
    private static final Identifier FRAGMENT_SHADER = Identifier.of("axelotol", "core/outline");

    private static final float FIXED_GUI_SCALE = 2.0f;

    public static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(FRAGMENT_SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("OutlineData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final int MAX_BATCH = 78;
    private static final int HEADER_BYTES = 16;
    private static final int INSTANCE_BYTES = 208;
    private static final int BUFFER_SIZE = HEADER_BYTES + MAX_BATCH * INSTANCE_BYTES;

    private final UboRing ring = new UboRing("axelotol:outline_uniform", BUFFER_SIZE);
    private ByteBuffer dataBuffer;
    private java.nio.FloatBuffer floatView;
    private boolean initialized = false;

    private final float[] pending = new float[MAX_BATCH * INSTANCE_BYTES / 4];
    private int batchCount = 0;
    private boolean flushing = false;

    public OutlinePipeline() {
    }

    private void ensureInitialized() {
        if (initialized) return;

        this.dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        this.floatView = this.dataBuffer.asFloatBuffer();

        initialized = true;
    }

    public void drawOutline(float x, float y, float width, float height,
                            int[] colors, float[] thicknesses, float[] radii, float smoothness) {

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() == null) return;
        if (width <= 0f || height <= 0f) return;
        if (isInvisible(colors)) return;

        ensureInitialized();

        if (batchCount >= MAX_BATCH) flush();
        if (batchCount >= MAX_BATCH) return;

        if (!flushing) {
            float maxT = 0f;
            for (float t : thicknesses) if (t > maxT) maxT = t;
            float pad = maxT + 2f;
            Overlap.claim(Overlap.OUTLINE, x - pad, y - pad, width + pad * 2f, height + pad * 2f);
        }

        int base = batchCount * (INSTANCE_BYTES / 4);

        pending[base] = x;
        pending[base + 1] = y;
        pending[base + 2] = width;
        pending[base + 3] = height;

        pending[base + 4] = radii[0];
        pending[base + 5] = radii[1];
        pending[base + 6] = radii[2];
        pending[base + 7] = radii[3];

        pending[base + 8] = smoothness;
        pending[base + 9] = 0f;
        pending[base + 10] = 0f;
        pending[base + 11] = 0f;

        for (int i = 0; i < 8; i++) {
            pending[base + 12 + i] = i < thicknesses.length
                    ? thicknesses[i]
                    : thicknesses[thicknesses.length - 1];
        }

        int cursor = base + 20;
        for (int i = 0; i < 8; i++) {
            int color = i < colors.length ? colors[i] : colors[colors.length - 1];
            pending[cursor] = ((color >> 16) & 0xFF) / 255.0f;
            pending[cursor + 1] = ((color >> 8) & 0xFF) / 255.0f;
            pending[cursor + 2] = (color & 0xFF) / 255.0f;
            pending[cursor + 3] = ((color >>> 24) & 0xFF) / 255.0f;
            cursor += 4;
        }

        batchCount++;
    }

    private static boolean isInvisible(int[] colors) {
        for (int color : colors) {
            if ((color >>> 24) != 0) return false;
        }
        return true;
    }

    public void flush() {
        if (batchCount == 0 || !initialized || flushing) return;
        Overlap.reset(Overlap.OUTLINE);

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() == null) {
            batchCount = 0;
            return;
        }

        int instances = batchCount;
        batchCount = 0;
        flushing = true;

        try {
            float framebufferWidth = client.getWindow().getFramebufferWidth();
            float framebufferHeight = client.getWindow().getFramebufferHeight();

            floatView.clear();
            floatView.put(framebufferWidth / FIXED_GUI_SCALE);
            floatView.put(framebufferHeight / FIXED_GUI_SCALE);
            floatView.put(0f);
            floatView.put(FIXED_GUI_SCALE);
            floatView.put(pending, 0, instances * (INSTANCE_BYTES / 4));

            dataBuffer.clear();
            dataBuffer.limit(floatView.position() * 4);

            uploadAndDraw(client, instances);
        } finally {
            flushing = false;
        }
    }

    private void uploadAndDraw(MinecraftClient client, int instances) {
        GpuBufferSlice uniformBuffer = ring.write(dataBuffer);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "axelotol:outline_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(),
                OptionalDouble.empty())) {

            renderPass.setPipeline(PIPELINE);

            axelotol.util.render.shader.Scissor.apply(renderPass);

            renderPass.setUniform("OutlineData", uniformBuffer);

            renderPass.draw(0, instances * 6);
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
