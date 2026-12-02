package axelotol.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public class TexturePipeline {

    private static final Identifier PIPELINE_ID = Identifier.of("axelotol", "pipeline/texture");
    private static final Identifier VERTEX_SHADER = Identifier.of("axelotol", "core/texture");
    private static final Identifier FRAGMENT_SHADER = Identifier.of("axelotol", "core/texture");

    private static final float FIXED_GUI_SCALE = 2.0f;

    public static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(VERTEX_SHADER)
                    .withFragmentShader(FRAGMENT_SHADER)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("TextureData", UniformType.UNIFORM_BUFFER)
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());

    private static final int MAX_BATCH = 127;
    private static final int HEADER_BYTES = 16;
    private static final int INSTANCE_BYTES = 128;
    private static final int BUFFER_SIZE = HEADER_BYTES + MAX_BATCH * INSTANCE_BYTES;

    private final float[] pending = new float[MAX_BATCH * INSTANCE_BYTES / 4];
    private int batchCount = 0;
    private boolean flushing = false;
    private GpuTexture batchTexture;
    private net.minecraft.client.gl.GpuSampler batchSampler;
    private float batchSmoothness = 1f;

    private final UboRing ring = new UboRing("axelotol:texture_uniform", BUFFER_SIZE);
    private ByteBuffer dataBuffer;
    private java.nio.FloatBuffer floatView;
    private boolean initialized = false;

    private final java.util.Map<GpuTexture, com.mojang.blaze3d.textures.GpuTextureView> viewCache =
            new java.util.IdentityHashMap<>();

    public TexturePipeline() {
    }

    private com.mojang.blaze3d.textures.GpuTextureView viewFor(GpuTexture texture) {
        com.mojang.blaze3d.textures.GpuTextureView view = viewCache.get(texture);
        if (view != null && !texture.isClosed()) {
            return view;
        }
        if (view != null) {
            viewCache.remove(texture);
            try {
                view.close();
            } catch (Exception ignored) {
            }
        }
        if (texture.isClosed()) return null;

        view = RenderSystem.getDevice().createTextureView(texture);
        viewCache.put(texture, view);
        return view;
    }

    private void pruneViewCache() {
        if (viewCache.isEmpty()) return;
        var it = viewCache.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (entry.getKey().isClosed()) {
                try {
                    entry.getValue().close();
                } catch (Exception ignored) {
                }
                it.remove();
            }
        }
    }

    private void ensureInitialized() {
        if (initialized)
            return;

        this.dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        this.floatView = this.dataBuffer.asFloatBuffer();

        initialized = true;
    }

    public void drawGpuTexture(GpuTexture gpuTexture, float x, float y, float width, float height,
                               float u0, float v0, float u1, float v1,
                               int[] colors, float[] radii, float smoothness,
                               com.mojang.blaze3d.textures.FilterMode filter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() == null || gpuTexture == null) return;
        net.minecraft.client.gl.GpuSampler sampler = RenderSystem.getSamplerCache().get(
                filter != null ? filter : com.mojang.blaze3d.textures.FilterMode.LINEAR);
        ensureInitialized();
        if (batchCount > 0 && (gpuTexture != batchTexture || sampler != batchSampler || smoothness != batchSmoothness)) {
            flush();
        }
        if (batchCount >= MAX_BATCH) {
            flush();
        }
        if (batchCount == 0) {
            batchTexture = gpuTexture;
            batchSampler = sampler;
            batchSmoothness = smoothness;
        }
        if (!flushing) Overlap.claim(Overlap.TEXTURE, x, y, width, height);
        appendInstance(x, y, width, height, u0, v0, u1, v1, colors, radii, 0f);
    }

    public void drawTexture(Identifier textureId, float x, float y, float width, float height,
                            float u0, float v0, float u1, float v1,
                            int[] colors, float[] radii, float smoothness) {
        drawTexture(textureId, x, y, width, height, u0, v0, u1, v1, colors, radii, smoothness, 0f);
    }

    public void drawTexture(Identifier textureId, float x, float y, float width, float height,
                            float u0, float v0, float u1, float v1,
                            int[] colors, float[] radii, float smoothness, float rotation) {
        drawTexture(textureId, x, y, width, height, u0, v0, u1, v1, colors, radii, smoothness, rotation, null);
    }

    public void drawTexture(Identifier textureId, float x, float y, float width, float height,
                            float u0, float v0, float u1, float v1,
                            int[] colors, float[] radii, float smoothness, float rotation,
                            com.mojang.blaze3d.textures.FilterMode filter) {

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() == null) {
            return;
        }

        AbstractTexture texture = client.getTextureManager().getTexture(textureId);
        if (texture == null) {
            try {
                client.getTextureManager().registerTexture(textureId, new net.minecraft.client.texture.ResourceTexture(textureId));
                texture = client.getTextureManager().getTexture(textureId);
            } catch (Exception e) {
                return;
            }
        }
        if (texture == null) {
            return;
        }

        GpuTexture gpuTexture;
        net.minecraft.client.gl.GpuSampler sampler;
        try {
            gpuTexture = texture.getGlTexture();
            if (gpuTexture == null) {
                return;
            }
            if (filter != null) {
                sampler = RenderSystem.getSamplerCache().get(filter);
            } else {
                sampler = texture.getSampler() != null
                        ? texture.getSampler()
                        : RenderSystem.getSamplerCache().get(com.mojang.blaze3d.textures.FilterMode.NEAREST);
            }
        } catch (Exception e) {
            return;
        }

        ensureInitialized();

        if (batchCount > 0 && (gpuTexture != batchTexture
                || sampler != batchSampler
                || smoothness != batchSmoothness)) {
            flush();
        }
        if (batchCount >= MAX_BATCH) {
            flush();
        }

        if (batchCount == 0) {
            batchTexture = gpuTexture;
            batchSampler = sampler;
            batchSmoothness = smoothness;
        }
        if (!flushing) Overlap.claim(Overlap.TEXTURE, x, y, width, height);

        appendInstance(x, y, width, height, u0, v0, u1, v1, colors, radii, rotation);
    }

    private void appendInstance(float x, float y, float w, float h,
                                float u0, float v0, float u1, float v1,
                                int[] colors, float[] radii, float rotation) {
        if (batchCount >= MAX_BATCH) return;

        int base = batchCount * (INSTANCE_BYTES / 4);

        pending[base] = x;
        pending[base + 1] = y;
        pending[base + 2] = w;
        pending[base + 3] = h;

        pending[base + 4] = u0;
        pending[base + 5] = v0;
        pending[base + 6] = u1;
        pending[base + 7] = v1;

        pending[base + 8] = radii[0];
        pending[base + 9] = radii[1];
        pending[base + 10] = radii[2];
        pending[base + 11] = radii[3];

        pending[base + 12] = (float) Math.toRadians(rotation);
        pending[base + 13] = 0f;
        pending[base + 14] = 0f;
        pending[base + 15] = 0f;

        int cursor = base + 16;
        for (int i = 0; i < 4; i++) {
            int color = i < colors.length ? colors[i] : colors[colors.length - 1];
            pending[cursor] = ((color >> 16) & 0xFF) / 255.0f;
            pending[cursor + 1] = ((color >> 8) & 0xFF) / 255.0f;
            pending[cursor + 2] = (color & 0xFF) / 255.0f;
            pending[cursor + 3] = ((color >>> 24) & 0xFF) / 255.0f;
            cursor += 4;
        }

        batchCount++;
    }

    public void flush() {
        if (batchCount == 0 || !initialized || flushing) return;
        Overlap.reset(Overlap.TEXTURE);

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getFramebuffer() == null) {
            batchCount = 0;
            batchTexture = null;
            batchSampler = null;
            return;
        }

        int instances = batchCount;
        GpuTexture texture = batchTexture;
        net.minecraft.client.gl.GpuSampler sampler = batchSampler;
        float smoothness = batchSmoothness;

        batchCount = 0;
        batchTexture = null;
        batchSampler = null;
        flushing = true;

        try {
            float framebufferWidth = client.getWindow().getFramebufferWidth();
            float framebufferHeight = client.getWindow().getFramebufferHeight();

            floatView.clear();
            floatView.put(framebufferWidth / FIXED_GUI_SCALE);
            floatView.put(framebufferHeight / FIXED_GUI_SCALE);
            floatView.put(smoothness);
            floatView.put(FIXED_GUI_SCALE);
            floatView.put(pending, 0, instances * (INSTANCE_BYTES / 4));

            dataBuffer.clear();
            dataBuffer.limit(floatView.position() * 4);

            uploadAndDraw(client, texture, sampler, instances);
        } finally {
            flushing = false;
        }
    }

    private void uploadAndDraw(MinecraftClient client, GpuTexture gpuTexture,
                               net.minecraft.client.gl.GpuSampler sampler, int instances) {
        GpuBufferSlice uniformBuffer = ring.write(dataBuffer);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

        com.mojang.blaze3d.textures.GpuTextureView textureView = viewFor(gpuTexture);
        if (textureView == null) {
            pruneViewCache();
            return;
        }

        try (RenderPass renderPass = encoder.createRenderPass(
                () -> "minecraft:texture_pass",
                client.getFramebuffer().getColorAttachmentView(),
                OptionalInt.empty(),
                client.getFramebuffer().getDepthAttachmentView(),
                OptionalDouble.empty())) {

            renderPass.setPipeline(PIPELINE);

            axelotol.util.render.shader.Scissor.apply(renderPass);
            renderPass.bindTexture("Sampler0", textureView, sampler);

            renderPass.setUniform("TextureData", uniformBuffer);

            renderPass.draw(0, instances * 6);
        }
    }

    public void close() {
        batchCount = 0;
        batchTexture = null;
        batchSampler = null;
        for (var view : viewCache.values()) {
            try {
                view.close();
            } catch (Exception ignored) {
            }
        }
        viewCache.clear();
        ring.close();
        if (dataBuffer != null) {
            MemoryUtil.memFree(dataBuffer);
            dataBuffer = null;
            floatView = null;
        }
        initialized = false;
    }
}
