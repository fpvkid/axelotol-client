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

public class BeveledRectPipeline {

    private static final Identifier PIPELINE_ID = Identifier.of("axelotol", "pipeline/bevel");
    private static final Identifier VERTEX_SHADER = Identifier.of("axelotol", "core/bevel");
    private static final Identifier FRAGMENT_SHADER = Identifier.of("axelotol", "core/bevel");

    private static final float FIXED_GUI_SCALE = 2.0f;

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(FRAGMENT_SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("BevelData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final int BUFFER_SIZE = 256;

    private UboRing uniformRing;
    private ByteBuffer dataBuffer;
    private final int[] expandedColors = new int[9];
    private boolean initialized = false;

    private void ensureInitialized() {
        if (initialized) return;

        this.dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);

        initialized = true;
    }

    public void drawBevel(float x, float y, float width, float height,
                          int[] colors, float[] cuts) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() == null) return;

        axelotol.util.render.Render2D.flushRects();
        axelotol.util.render.Render2D.flushOutlines();
        axelotol.util.render.Render2D.flushTextures();

        ensureInitialized();

        int framebufferWidth = client.getWindow().getFramebufferWidth();
        int framebufferHeight = client.getWindow().getFramebufferHeight();
        float fixedScreenWidth = framebufferWidth / FIXED_GUI_SCALE;
        float fixedScreenHeight = framebufferHeight / FIXED_GUI_SCALE;

        int[] colors9 = expandColors(colors);

        prepareUniformData(x, y, width, height,
                fixedScreenWidth, fixedScreenHeight,
                FIXED_GUI_SCALE,
                colors9, cuts);

        uploadAndDraw(client);
    }

    private int[] expandColors(int[] colors) {
        int[] result = expandedColors;
        if (colors.length == 1) {
            for (int i = 0; i < 9; i++) result[i] = colors[0];
        } else if (colors.length == 4) {
            result[0] = colors[0];
            result[1] = blend(colors[0], colors[1]);
            result[2] = colors[1];
            result[3] = blend(colors[0], colors[3]);
            result[4] = blend(colors[0], colors[1], colors[2], colors[3]);
            result[5] = blend(colors[1], colors[2]);
            result[6] = colors[3];
            result[7] = blend(colors[3], colors[2]);
            result[8] = colors[2];
        } else if (colors.length >= 9) {
            System.arraycopy(colors, 0, result, 0, 9);
        } else {
            for (int i = 0; i < 9; i++) result[i] = colors[i % colors.length];
        }
        return result;
    }

    private int blend(int c1, int c2) {
        return (((((c1 >>> 24) + (c2 >>> 24)) >> 1) & 0xFF) << 24)
                | (((((c1 >> 16) & 0xFF) + ((c2 >> 16) & 0xFF)) >> 1) << 16)
                | (((((c1 >> 8) & 0xFF) + ((c2 >> 8) & 0xFF)) >> 1) << 8)
                | (((c1 & 0xFF) + (c2 & 0xFF)) >> 1);
    }

    private int blend(int c1, int c2, int c3, int c4) {
        int a = (c1 >>> 24) + (c2 >>> 24) + (c3 >>> 24) + (c4 >>> 24);
        int r = ((c1 >> 16) & 0xFF) + ((c2 >> 16) & 0xFF) + ((c3 >> 16) & 0xFF) + ((c4 >> 16) & 0xFF);
        int g = ((c1 >> 8) & 0xFF) + ((c2 >> 8) & 0xFF) + ((c3 >> 8) & 0xFF) + ((c4 >> 8) & 0xFF);
        int b = (c1 & 0xFF) + (c2 & 0xFF) + (c3 & 0xFF) + (c4 & 0xFF);
        return ((a >> 2) << 24) | ((r >> 2) << 16) | ((g >> 2) << 8) | (b >> 2);
    }

    private void prepareUniformData(float x, float y, float width, float height,
                                    float screenWidth, float screenHeight, float guiScale,
                                    int[] colors, float[] cuts) {
        dataBuffer.clear();

        dataBuffer.putFloat(x);
        dataBuffer.putFloat(y);
        dataBuffer.putFloat(width);
        dataBuffer.putFloat(height);

        dataBuffer.putFloat(screenWidth);
        dataBuffer.putFloat(screenHeight);
        dataBuffer.putFloat(guiScale);
        dataBuffer.putFloat(0f);

        dataBuffer.putFloat(cuts[0]);
        dataBuffer.putFloat(cuts[1]);
        dataBuffer.putFloat(cuts[2]);
        dataBuffer.putFloat(cuts[3]);

        for (int i = 0; i < 9; i++) {
            int color = colors[i];
            dataBuffer.putFloat(((color >> 16) & 0xFF) / 255f);
            dataBuffer.putFloat(((color >> 8) & 0xFF) / 255f);
            dataBuffer.putFloat((color & 0xFF) / 255f);
            dataBuffer.putFloat(((color >> 24) & 0xFF) / 255f);
        }

        dataBuffer.flip();
    }

    private void uploadAndDraw(MinecraftClient client) {
        int size = dataBuffer.remaining();
        if (uniformRing == null || uniformRing.size() < size) {
            if (uniformRing != null) uniformRing.close();
            uniformRing = new UboRing("minecraft:bevel_uniform", size);
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice uniformBuffer = uniformRing.write(dataBuffer);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "minecraft:bevel_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(),
                OptionalDouble.empty())) {

            renderPass.setPipeline(PIPELINE);

            axelotol.util.render.shader.Scissor.apply(renderPass);

            renderPass.setUniform("BevelData", uniformBuffer);

            renderPass.draw(0, 6);
        }
    }

    public void close() {
        if (uniformRing != null) { uniformRing.close(); uniformRing = null; }
        if (dataBuffer != null) { MemoryUtil.memFree(dataBuffer); dataBuffer = null; }
        initialized = false;
    }
}
