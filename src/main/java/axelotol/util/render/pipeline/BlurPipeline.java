package axelotol.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public class BlurPipeline {

    private static final Identifier PIPELINE_ID = Identifier.of("axelotol", "pipeline/blur");
    private static final Identifier VERTEX_SHADER = Identifier.of("axelotol", "core/blur");
    private static final Identifier FRAGMENT_SHADER = Identifier.of("axelotol", "core/blur");
    private static final Identifier HORIZONTAL_PIPELINE_ID = Identifier.of("axelotol", "pipeline/blur_horizontal");
    private static final Identifier HORIZONTAL_SHADER = Identifier.of("axelotol", "core/blur_horizontal");

    private static final float FIXED_GUI_SCALE = 2.0f;

    public static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(FRAGMENT_SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("BlurData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    public static final RenderPipeline HORIZONTAL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(HORIZONTAL_PIPELINE_ID)
                    .withVertexShader(HORIZONTAL_SHADER)
                    .withFragmentShader(HORIZONTAL_SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("BlurData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final int BUFFER_SIZE = 128;

    private UboRing uniformRing;
    private ByteBuffer dataBuffer;

    private GpuTexture workTexture;
    private GpuTextureView workTextureView;
    private GpuTexture blurTexture;
    private GpuTextureView blurTextureView;
    private int lastWidth = 0;
    private int lastHeight = 0;
    private GpuTexture lastSourceTexture;

    private static volatile long frameEpoch = 0L;
    private long bakedEpoch = Long.MIN_VALUE;
    private float bakedRadius = Float.NaN;
    private static final int SPAN = axelotol.util.perf.Lag.slot("Blur.plate");

    public static void nextFrame() {
        frameEpoch++;
    }

    private boolean initialized = false;

    private int getFixedScaledWidth() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return 960;
        return (int) Math.ceil((double) client.getWindow().getFramebufferWidth() / FIXED_GUI_SCALE);
    }

    private int getFixedScaledHeight() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return 540;
        return (int) Math.ceil((double) client.getWindow().getFramebufferHeight() / FIXED_GUI_SCALE);
    }

    private void ensureInitialized() {
        if (initialized) return;

        this.dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);

        initialized = true;
    }

    private void ensureTextures(int width, int height) {
        if (workTexture == null || lastWidth != width || lastHeight != height) {
            if (workTextureView != null) {
                workTextureView.close();
                workTextureView = null;
            }
            if (workTexture != null) {
                workTexture.close();
                workTexture = null;
            }
            if (blurTextureView != null) blurTextureView.close();
            if (blurTexture != null) blurTexture.close();

            workTexture = RenderSystem.getDevice().createTexture(
                    () -> "minecraft:blur_work",
                    GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                    TextureFormat.RGBA8,
                    Math.max(1, (width + 1) / 2), Math.max(1, (height + 1) / 2), 1, 1
            );
            workTextureView = RenderSystem.getDevice().createTextureView(workTexture);
            blurTexture = RenderSystem.getDevice().createTexture(
                    () -> "minecraft:blur_result",
                    GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                    TextureFormat.RGBA8,
                    Math.max(1, (width + 1) / 2), Math.max(1, (height + 1) / 2), 1, 1
            );
            blurTextureView = RenderSystem.getDevice().createTextureView(blurTexture);

            lastWidth = width;
            lastHeight = height;
            lastSourceTexture = null;
            bakedEpoch = Long.MIN_VALUE;
        }
    }

    public void drawBlur(float x, float y, float width, float height,
                         float radius, float[] radii, int color) {

        MinecraftClient client = MinecraftClient.getInstance();
        var framebuffer = client.getFramebuffer();
        if (framebuffer == null) return;
        GpuTexture sourceTexture = framebuffer.getColorAttachment();
        if (sourceTexture == null || sourceTexture.isClosed()) return;
        int fbWidth = framebuffer.textureWidth, fbHeight = framebuffer.textureHeight;
        if (fbWidth <= 0 || fbHeight <= 0 || sourceTexture.getWidth(0) != fbWidth || sourceTexture.getHeight(0) != fbHeight) return;

        long span = axelotol.util.perf.Lag.tick();
        try {
            axelotol.util.render.Render2D.flushRects();
            axelotol.util.render.Render2D.flushOutlines();
            axelotol.util.render.Render2D.flushTextures();
            ensureInitialized();
            ensureTextures(fbWidth, fbHeight);
            int fixedScreenWidth = getFixedScaledWidth();
            int fixedScreenHeight = getFixedScaledHeight();
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            if (bakedEpoch != frameEpoch || bakedRadius != radius || lastSourceTexture != sourceTexture) {
                prepareUniformData(0f, 0f, fixedScreenWidth, fixedScreenHeight,
                        fixedScreenWidth, fixedScreenHeight, fbWidth, fbHeight,
                        FIXED_GUI_SCALE, radius, radii, color, 1f, 0f);
                GpuBufferSlice uniformBuffer = uniformRing.write(dataBuffer);
                try (RenderPass renderPass = encoder.createRenderPass(
                        () -> "minecraft:blur_horizontal_pass",
                        workTextureView,
                        OptionalInt.empty())) {
                    renderPass.setPipeline(HORIZONTAL_PIPELINE);
                    renderPass.bindTexture("Sampler0", framebuffer.getColorAttachmentView(), sampler);
                    renderPass.setUniform("BlurData", uniformBuffer);
                    renderPass.draw(0, 6);
                }
                prepareUniformData(0f, 0f, fixedScreenWidth, fixedScreenHeight,
                        fixedScreenWidth, fixedScreenHeight, fbWidth, fbHeight,
                        FIXED_GUI_SCALE, radius, radii, color, 0f, 1f);
                GpuBufferSlice uniformBuffer2 = uniformRing.write(dataBuffer);
                try (RenderPass renderPass = encoder.createRenderPass(
                        () -> "minecraft:blur_vertical_pass", blurTextureView, OptionalInt.empty())) {
                    renderPass.setPipeline(HORIZONTAL_PIPELINE);
                    renderPass.bindTexture("Sampler0", workTextureView, sampler);
                    renderPass.setUniform("BlurData", uniformBuffer2);
                    renderPass.draw(0, 6);
                }
                bakedEpoch = frameEpoch;
                bakedRadius = radius;
                lastSourceTexture = sourceTexture;
            }
            prepareUniformData(x, y, width, height,
                    fixedScreenWidth, fixedScreenHeight, fbWidth, fbHeight,
                    FIXED_GUI_SCALE, radius, radii, color, 0f, 0f);
            GpuBufferSlice uniformBuffer3 = uniformRing.write(dataBuffer);
            try (RenderPass renderPass = encoder.createRenderPass(
                    () -> "minecraft:blur_pass",
                    client.getFramebuffer().getColorAttachmentView(),
                    OptionalInt.empty(),
                    client.getFramebuffer().getDepthAttachmentView(),
                    OptionalDouble.empty())) {
                renderPass.setPipeline(PIPELINE);
                axelotol.util.render.shader.Scissor.apply(renderPass);
                renderPass.bindTexture("Sampler0", blurTextureView, sampler);
                renderPass.setUniform("BlurData", uniformBuffer3);
                renderPass.draw(0, 6);
            }
        } finally {
            axelotol.util.perf.Lag.add(SPAN, span);
        }
    }

    private void prepareUniformData(float x, float y, float width, float height,
                                    float screenWidth, float screenHeight,
                                    int fbWidth, int fbHeight,
                                    float guiScale, float blurRadius,
                                    float[] radii, int color, float directionX, float directionY) {
        dataBuffer.clear();

        dataBuffer.putFloat(x);
        dataBuffer.putFloat(y);
        dataBuffer.putFloat(width);
        dataBuffer.putFloat(height);

        dataBuffer.putFloat(screenWidth);
        dataBuffer.putFloat(screenHeight);
        dataBuffer.putFloat(guiScale);
        dataBuffer.putFloat(blurRadius);

        dataBuffer.putFloat(fbWidth);
        dataBuffer.putFloat(fbHeight);
        dataBuffer.putFloat(directionX);
        dataBuffer.putFloat(directionY);

        dataBuffer.putFloat(radii[0]);
        dataBuffer.putFloat(radii[1]);
        dataBuffer.putFloat(radii[2]);
        dataBuffer.putFloat(radii[3]);

        float a = ((color >> 24) & 0xFF) / 255.0f;
        float r = ((color >> 16) & 0xFF) / 255.0f;
        float g = ((color >> 8) & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;
        dataBuffer.putFloat(r);
        dataBuffer.putFloat(g);
        dataBuffer.putFloat(b);
        dataBuffer.putFloat(a);

        dataBuffer.flip();

        int size = dataBuffer.remaining();
        if (uniformRing == null || uniformRing.size() < size) {
            if (uniformRing != null) {
                uniformRing.close();
            }
            uniformRing = new UboRing("minecraft:blur_uniform", size);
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
        if (workTextureView != null) {
            workTextureView.close();
            workTextureView = null;
        }
        if (workTexture != null) {
            workTexture.close();
            workTexture = null;
        }
        if (blurTextureView != null) {
            blurTextureView.close();
            blurTextureView = null;
        }
        if (blurTexture != null) {
            blurTexture.close();
            blurTexture = null;
        }
        lastWidth = 0;
        lastHeight = 0;
        lastSourceTexture = null;
        bakedEpoch = Long.MIN_VALUE;
        bakedRadius = Float.NaN;
        initialized = false;
    }
}
