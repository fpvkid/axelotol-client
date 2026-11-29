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

public class AuraGlowPipeline {

    private static final Identifier PIPELINE_ID = Identifier.of("axelotol", "pipeline/aura_glow");
    private static final Identifier VERTEX_SHADER = Identifier.of("axelotol", "core/aura_glow");
    private static final Identifier FRAGMENT_SHADER = Identifier.of("axelotol", "core/aura_glow");

    private static final float FIXED_GUI_SCALE = 2.0f;
    private static final int BUFFER_SIZE = 128;

    public static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(FRAGMENT_SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("AuraGlowData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private UboRing uniformRing;
    private ByteBuffer dataBuffer;
    private boolean initialized = false;

    private void ensureInitialized() {
        if (initialized) return;

        this.dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);

        initialized = true;
    }

    public void drawAura(float x, float y, float width, float height, float[] radii,
                         int colorA, int colorB, float spread, float intensity,
                         float phase, float rim) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() == null || width <= 0f || height <= 0f) return;

        axelotol.util.render.Render2D.flushRects();
        axelotol.util.render.Render2D.flushOutlines();
        axelotol.util.render.Render2D.flushTextures();

        ensureInitialized();

        float screenWidth = client.getWindow().getFramebufferWidth() / FIXED_GUI_SCALE;
        float screenHeight = client.getWindow().getFramebufferHeight() / FIXED_GUI_SCALE;

        dataBuffer.clear();
        dataBuffer.putFloat(x).putFloat(y).putFloat(width).putFloat(height);
        dataBuffer.putFloat(screenWidth).putFloat(screenHeight)
                .putFloat(FIXED_GUI_SCALE).putFloat(Math.max(0.5f, spread));
        dataBuffer.putFloat(radii[0]).putFloat(radii[1]).putFloat(radii[2]).putFloat(radii[3]);
        dataBuffer.putFloat(intensity).putFloat(phase).putFloat(Math.max(0.4f, rim)).putFloat(0f);
        putColor(colorA);
        putColor(colorB);
        dataBuffer.flip();

        upload(client);
    }

    private void putColor(int color) {
        dataBuffer.putFloat(((color >> 16) & 0xFF) / 255.0f);
        dataBuffer.putFloat(((color >> 8) & 0xFF) / 255.0f);
        dataBuffer.putFloat((color & 0xFF) / 255.0f);
        dataBuffer.putFloat(((color >>> 24) & 0xFF) / 255.0f);
    }

    private void upload(MinecraftClient client) {
        int size = dataBuffer.remaining();
        if (uniformRing == null || uniformRing.size() < size) {
            if (uniformRing != null) uniformRing.close();
            uniformRing = new UboRing("axelotol:aura_glow_uniform", size);
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice uniformBuffer = uniformRing.write(dataBuffer);

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "axelotol:aura_glow_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(),
                OptionalDouble.empty())) {

            renderPass.setPipeline(PIPELINE);

            axelotol.util.render.shader.Scissor.apply(renderPass);

            renderPass.setUniform("AuraGlowData", uniformBuffer);

            renderPass.draw(0, 6);
        }
    }

    public void close() {
        if (uniformRing != null) {
            uniformRing.close();
            uniformRing = null;
        }
        if (dataBuffer != null) {
            MemoryUtil.memFree(dataBuffer);
            dataBuffer = null;
        }
        initialized = false;
    }
}
