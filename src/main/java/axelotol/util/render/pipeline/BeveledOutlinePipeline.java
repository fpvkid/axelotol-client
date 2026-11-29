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

public class BeveledOutlinePipeline {

    private static final Identifier PIPELINE_ID = Identifier.of("axelotol", "pipeline/bevel_outline");
    private static final Identifier VERTEX_SHADER = Identifier.of("axelotol", "core/bevel_outline");
    private static final Identifier FRAGMENT_SHADER = Identifier.of("axelotol", "core/bevel_outline");

    private static final float FIXED_GUI_SCALE = 2.0f;

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(FRAGMENT_SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("BevelOutlineData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final int BUFFER_SIZE = 512;

    private UboRing uniformRing;
    private ByteBuffer dataBuffer;
    private boolean initialized = false;

    private void ensureInitialized() {
        if (initialized) return;

        this.dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);

        initialized = true;
    }

    public void drawBevelOutline(float x, float y, float width, float height,
                                 int[] colors, float[] thicknesses, float[] cuts, float smoothness) {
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

        prepareUniformData(x, y, width, height,
                fixedScreenWidth, fixedScreenHeight,
                FIXED_GUI_SCALE,
                colors, thicknesses, cuts, smoothness);

        uploadAndDraw(client);
    }

    private void prepareUniformData(float x, float y, float width, float height,
                                    float screenWidth, float screenHeight, float guiScale,
                                    int[] colors, float[] thicknesses, float[] cuts, float smoothness) {
        dataBuffer.clear();

        dataBuffer.putFloat(x);
        dataBuffer.putFloat(y);
        dataBuffer.putFloat(width);
        dataBuffer.putFloat(height);

        dataBuffer.putFloat(screenWidth);
        dataBuffer.putFloat(screenHeight);
        dataBuffer.putFloat(smoothness);
        dataBuffer.putFloat(guiScale);

        dataBuffer.putFloat(cuts[0]);
        dataBuffer.putFloat(cuts[1]);
        dataBuffer.putFloat(cuts[2]);
        dataBuffer.putFloat(cuts[3]);

        for (int i = 0; i < 8; i++) {
            int color = colors[i];
            dataBuffer.putFloat(((color >> 16) & 0xFF) / 255f);
            dataBuffer.putFloat(((color >> 8) & 0xFF) / 255f);
            dataBuffer.putFloat((color & 0xFF) / 255f);
            dataBuffer.putFloat(((color >> 24) & 0xFF) / 255f);
        }

        dataBuffer.putFloat(thicknesses[0]);
        dataBuffer.putFloat(thicknesses[1]);
        dataBuffer.putFloat(thicknesses[2]);
        dataBuffer.putFloat(thicknesses[3]);
        dataBuffer.putFloat(thicknesses[4]);
        dataBuffer.putFloat(thicknesses[5]);
        dataBuffer.putFloat(thicknesses[6]);
        dataBuffer.putFloat(thicknesses[7]);

        dataBuffer.flip();
    }

    private void uploadAndDraw(MinecraftClient client) {
        int size = dataBuffer.remaining();
        if (uniformRing == null || uniformRing.size() < size) {
            if (uniformRing != null) uniformRing.close();
            uniformRing = new UboRing("minecraft:bevel_outline_uniform", size);
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice uniformBuffer = uniformRing.write(dataBuffer);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "minecraft:bevel_outline_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(),
                OptionalDouble.empty())) {

            renderPass.setPipeline(PIPELINE);

            axelotol.util.render.shader.Scissor.apply(renderPass);

            renderPass.setUniform("BevelOutlineData", uniformBuffer);

            renderPass.draw(0, 6);
        }
    }

    public void close() {
        if (uniformRing != null) { uniformRing.close(); uniformRing = null; }
        if (dataBuffer != null) { MemoryUtil.memFree(dataBuffer); dataBuffer = null; }
        initialized = false;
    }
}
