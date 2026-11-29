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
import java.util.OptionalInt;

public class RectPipeline {

    private static final Identifier PIPELINE_ID = Identifier.of("axelotol", "pipeline/rect");
    private static final Identifier VERTEX_SHADER = Identifier.of("axelotol", "core/rect");
    private static final Identifier FRAGMENT_SHADER = Identifier.of("axelotol", "core/rect");

    private static final float FIXED_GUI_SCALE = 2.0f;

    public static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(FRAGMENT_SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("RectData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final int MAX_BATCH = 84;
    private static final int HEADER_BYTES = 16;
    private static final int INSTANCE_BYTES = 192;
    private static final int BUFFER_SIZE = HEADER_BYTES + MAX_BATCH * INSTANCE_BYTES;

    private static final float[] LINEAR_LUT = new float[256];

    static {
        for (int i = 0; i < 256; i++) {
            LINEAR_LUT[i] = (float) Math.pow(i / 255.0, 2.2);
        }
    }

    private final UboRing ring = new UboRing("axelotol:rect_uniform", BUFFER_SIZE);
    private ByteBuffer dataBuffer;
    private java.nio.FloatBuffer floatView;
    private final int[] expandedColors = new int[9];
    private boolean initialized = false;

    private final float[] pending = new float[MAX_BATCH * INSTANCE_BYTES / 4];
    private int batchCount = 0;
    private boolean flushing = false;

    private void ensureInitialized() {
        if (initialized) return;

        this.dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        this.floatView = this.dataBuffer.asFloatBuffer();

        initialized = true;
    }

    public void drawRect(float x, float y, float width, float height,
                         int[] colors, float[] radii) {
        drawRect(x, y, width, height, colors, radii, 0f);
    }

    public void drawRect(float x, float y, float width, float height,
                         int[] colors, float[] radii, float innerBlur) {
        drawRect(x, y, width, height, colors, radii, innerBlur, 0f);
    }

    public void drawRect(float x, float y, float width, float height,
                         int[] colors, float[] radii, float innerBlur, float feather) {

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() == null) return;
        if (width <= 0f || height <= 0f) return;

        int[] colors9 = convertTo9Colors(colors);
        if (isInvisible(colors9)) return;

        ensureInitialized();

        if (batchCount >= MAX_BATCH) flush();
        if (batchCount >= MAX_BATCH) return;

        float pad = Math.max(feather, 1f / FIXED_GUI_SCALE);
        if (!flushing) Overlap.claim(Overlap.RECT, x - pad, y - pad, width + pad * 2f, height + pad * 2f);

        int base = batchCount * (INSTANCE_BYTES / 4);
        pending[base] = x;
        pending[base + 1] = y;
        pending[base + 2] = width;
        pending[base + 3] = height;

        float maxRadius = Math.min(width, height) * 0.5f;
        pending[base + 4] = Math.min(radii[0], maxRadius);
        pending[base + 5] = Math.min(radii[1], maxRadius);
        pending[base + 6] = Math.min(radii[2], maxRadius);
        pending[base + 7] = Math.min(radii[3], maxRadius);

        pending[base + 8] = innerBlur;
        pending[base + 9] = FIXED_GUI_SCALE;
        pending[base + 10] = Math.max(0f, feather);
        pending[base + 11] = 0f;

        int cursor = base + 12;
        for (int i = 0; i < 9; i++) {
            int color = colors9[i];
            pending[cursor] = LINEAR_LUT[(color >> 16) & 0xFF];
            pending[cursor + 1] = LINEAR_LUT[(color >> 8) & 0xFF];
            pending[cursor + 2] = LINEAR_LUT[color & 0xFF];
            pending[cursor + 3] = ((color >>> 24) & 0xFF) / 255.0f;
            cursor += 4;
        }

        batchCount++;
    }

    public void flush() {
        if (batchCount == 0 || !initialized || flushing) return;
        Overlap.reset(Overlap.RECT);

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
            floatView.put(FIXED_GUI_SCALE);
            floatView.put(0f);
            floatView.put(pending, 0, instances * (INSTANCE_BYTES / 4));

            dataBuffer.clear();
            dataBuffer.limit(floatView.position() * 4);

            uploadAndDraw(client, instances);
        } finally {
            flushing = false;
        }
    }

    private static boolean isInvisible(int[] colors9) {
        for (int i = 0; i < 9; i++) {
            if ((colors9[i] >>> 24) != 0) return false;
        }
        return true;
    }

    private int[] convertTo9Colors(int[] colors) {
        int[] result = expandedColors;

        if (colors.length == 1) {
            for (int i = 0; i < 9; i++) {
                result[i] = colors[0];
            }
        } else if (colors.length == 4) {
            result[0] = colors[0];
            result[1] = blendColors(colors[0], colors[1]);
            result[2] = colors[1];
            result[3] = blendColors(colors[0], colors[3]);
            result[4] = blendColors(colors[0], colors[1], colors[2], colors[3]);
            result[5] = blendColors(colors[1], colors[2]);
            result[6] = colors[3];
            result[7] = blendColors(colors[3], colors[2]);
            result[8] = colors[2];
        } else if (colors.length >= 9) {
            System.arraycopy(colors, 0, result, 0, 9);
        } else {
            for (int i = 0; i < 9; i++) {
                result[i] = colors[i % colors.length];
            }
        }

        return result;
    }

    private int blendColors(int c1, int c2) {
        return (((((c1 >>> 24) + (c2 >>> 24)) >> 1) & 0xFF) << 24)
                | (((((c1 >> 16) & 0xFF) + ((c2 >> 16) & 0xFF)) >> 1) << 16)
                | (((((c1 >> 8) & 0xFF) + ((c2 >> 8) & 0xFF)) >> 1) << 8)
                | (((c1 & 0xFF) + (c2 & 0xFF)) >> 1);
    }

    private int blendColors(int c1, int c2, int c3, int c4) {
        int a = (c1 >>> 24) + (c2 >>> 24) + (c3 >>> 24) + (c4 >>> 24);
        int r = ((c1 >> 16) & 0xFF) + ((c2 >> 16) & 0xFF) + ((c3 >> 16) & 0xFF) + ((c4 >> 16) & 0xFF);
        int g = ((c1 >> 8) & 0xFF) + ((c2 >> 8) & 0xFF) + ((c3 >> 8) & 0xFF) + ((c4 >> 8) & 0xFF);
        int b = (c1 & 0xFF) + (c2 & 0xFF) + (c3 & 0xFF) + (c4 & 0xFF);
        return ((a >> 2) << 24) | ((r >> 2) << 16) | ((g >> 2) << 8) | (b >> 2);
    }

    private void uploadAndDraw(MinecraftClient client, int instances) {
        GpuBufferSlice uniformBuffer = ring.write(dataBuffer);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "axelotol:rect_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty())) {

            renderPass.setPipeline(PIPELINE);

            axelotol.util.render.shader.Scissor.apply(renderPass);

            renderPass.setUniform("RectData", uniformBuffer);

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
