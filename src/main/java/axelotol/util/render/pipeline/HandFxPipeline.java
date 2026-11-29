package axelotol.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class HandFxPipeline implements AutoCloseable {
    private static final Identifier VSH = Identifier.of("axelotol", "core/hand_fx");
    private static final BlendFunction REPLACE = new BlendFunction(
            SourceFactor.ONE, DestFactor.ZERO,
            SourceFactor.ONE, DestFactor.ZERO
    );

    public static final RenderPipeline MASK_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "pipeline/hand_mask"))
                    .withVertexShader(VSH)
                    .withFragmentShader(Identifier.of("axelotol", "core/hand_mask"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withSampler("BeforeSampler")
                    .withSampler("AfterSampler")
                    .withSampler("DepthBeforeSampler")
                    .withSampler("DepthAfterSampler")
                    .withBlend(REPLACE)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    public static final RenderPipeline SEED_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "pipeline/hand_seed"))
                    .withVertexShader(VSH)
                    .withFragmentShader(Identifier.of("axelotol", "core/hand_seed"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("HandSeedData", UniformType.UNIFORM_BUFFER)
                    .withSampler("SceneSampler")
                    .withSampler("MaskSampler")
                    .withBlend(REPLACE)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    public static final RenderPipeline KAWASE_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "pipeline/hand_kawase"))
                    .withVertexShader(VSH)
                    .withFragmentShader(Identifier.of("axelotol", "core/hand_kawase"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("HandKawaseData", UniformType.UNIFORM_BUFFER)
                    .withSampler("SourceSampler")
                    .withBlend(REPLACE)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    public static final RenderPipeline TRAIL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "pipeline/hand_trail"))
                    .withVertexShader(VSH)
                    .withFragmentShader(Identifier.of("axelotol", "core/hand_trail"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("HandTrailData", UniformType.UNIFORM_BUFFER)
                    .withSampler("BlurSampler")
                    .withSampler("GlowSampler")
                    .withSampler("HistorySampler")
                    .withBlend(REPLACE)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    public static final RenderPipeline GLASS_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "pipeline/hand_glass"))
                    .withVertexShader(VSH)
                    .withFragmentShader(Identifier.of("axelotol", "core/hand_glass"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("HandGlassData", UniformType.UNIFORM_BUFFER)
                    .withSampler("SceneSampler")
                    .withSampler("HandSampler")
                    .withSampler("MaskSampler")
                    .withSampler("DepthSampler")
                    .withSampler("BlurSampler")
                    .withSampler("GlowSampler")
                    .withSampler("TrailSampler")
                    .withBlend(REPLACE)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private ByteBuffer vec4Buf;
    private ByteBuffer glassBuf;
    private UboRing seedRing;
    private UboRing kawaseRing;
    private UboRing glassRing;
    private UboRing trailRing;

    private void ensureBuffers() {
        if (vec4Buf == null) vec4Buf = MemoryUtil.memAlloc(16);
        if (glassBuf == null) glassBuf = MemoryUtil.memAlloc(64);
        if (seedRing == null) seedRing = new UboRing("minecraft:hand_seed_uniform", 16);
        if (kawaseRing == null) kawaseRing = new UboRing("minecraft:hand_kawase_uniform", 16);
        if (glassRing == null) glassRing = new UboRing("minecraft:hand_glass_uniform", 64);
    }

    public void extractMask(GpuTextureView target, GpuTextureView before, GpuTextureView after,
                            GpuTextureView depthBefore, GpuTextureView depthAfter) {
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        try (RenderPass pass = encoder.createRenderPass(() -> "minecraft:hand_mask_pass", target, OptionalInt.of(0))) {
            pass.setPipeline(MASK_PIPELINE);
            pass.bindTexture("BeforeSampler", before, linear);
            pass.bindTexture("AfterSampler", after, linear);
            pass.bindTexture("DepthBeforeSampler", depthBefore, nearest);
            pass.bindTexture("DepthAfterSampler", depthAfter, nearest);
            pass.draw(0, 6);
        }
    }

    public void seedPyramid(GpuTextureView target, GpuTextureView scene, GpuTextureView mask, int srcW, int srcH) {
        ensureBuffers();
        vec4Buf.clear();
        vec4Buf.putFloat(1.0f / srcW).putFloat(1.0f / srcH).putFloat(0.0f).putFloat(0.0f).flip();
        GpuBufferSlice ubo = seedRing.write(vec4Buf);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        try (RenderPass pass = encoder.createRenderPass(() -> "minecraft:hand_seed_pass", target, OptionalInt.empty())) {
            pass.setPipeline(SEED_PIPELINE);
            pass.bindTexture("SceneSampler", scene, linear);
            pass.bindTexture("MaskSampler", mask, linear);
            pass.setUniform("HandSeedData", ubo);
            pass.draw(0, 6);
        }
    }

    public void kawasePass(GpuTextureView target, GpuTextureView source, int srcW, int srcH, boolean up, float spread) {
        ensureBuffers();
        vec4Buf.clear();
        vec4Buf.putFloat(1.0f / srcW).putFloat(1.0f / srcH).putFloat(up ? 1.0f : 0.0f).putFloat(spread).flip();
        GpuBufferSlice ubo = kawaseRing.write(vec4Buf);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        try (RenderPass pass = encoder.createRenderPass(() -> "minecraft:hand_kawase_pass", target, OptionalInt.empty())) {
            pass.setPipeline(KAWASE_PIPELINE);
            pass.bindTexture("SourceSampler", source, linear);
            pass.setUniform("HandKawaseData", ubo);
            pass.draw(0, 6);
        }
    }

    public void accumulateTrail(GpuTextureView target, GpuTextureView blur, GpuTextureView glow,
                                GpuTextureView history, float decay, boolean hasHistory) {
        ensureBuffers();
        if (trailRing == null) trailRing = new UboRing("minecraft:hand_trail_uniform", 16);
        vec4Buf.clear();
        vec4Buf.putFloat(decay).putFloat(hasHistory ? 1.0f : 0.0f).putFloat(0.0f).putFloat(0.0f).flip();
        GpuBufferSlice ubo = trailRing.write(vec4Buf);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        try (RenderPass pass = encoder.createRenderPass(() -> "minecraft:hand_trail_pass", target, OptionalInt.empty())) {
            pass.setPipeline(TRAIL_PIPELINE);
            pass.bindTexture("BlurSampler", blur, linear);
            pass.bindTexture("GlowSampler", glow, linear);
            pass.bindTexture("HistorySampler", history, linear);
            pass.setUniform("HandTrailData", ubo);
            pass.draw(0, 6);
        }
    }

    public void composite(GpuTextureView target, GpuTextureView scene, GpuTextureView hand,
                          GpuTextureView mask, GpuTextureView depth, GpuTextureView blur, GpuTextureView glowTex,
                          GpuTextureView trail, int width, int height, float time, int style,
                          int color, float opacity, float glow, float camYaw, float camPitch, boolean trailEnabled) {
        ensureBuffers();
        float a = ((color >>> 24) & 0xFF) / 255.0f;
        float r = ((color >>> 16) & 0xFF) / 255.0f;
        float g = ((color >>> 8) & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;
        glassBuf.clear();
        glassBuf.putFloat(width).putFloat(height).putFloat(time).putFloat(style);
        glassBuf.putFloat(r).putFloat(g).putFloat(b).putFloat(a);
        glassBuf.putFloat(opacity).putFloat(glow).putFloat(camYaw).putFloat(camPitch);
        glassBuf.putFloat(trailEnabled ? 1.0f : 0.0f).putFloat(0.0f).putFloat(0.0f).putFloat(0.0f);
        glassBuf.flip();
        GpuBufferSlice ubo = glassRing.write(glassBuf);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        try (RenderPass pass = encoder.createRenderPass(() -> "minecraft:hand_glass_pass", target, OptionalInt.empty())) {
            pass.setPipeline(GLASS_PIPELINE);
            pass.bindTexture("SceneSampler", scene, linear);
            pass.bindTexture("HandSampler", hand, linear);
            pass.bindTexture("MaskSampler", mask, linear);
            pass.bindTexture("DepthSampler", depth, nearest);
            pass.bindTexture("BlurSampler", blur, linear);
            pass.bindTexture("GlowSampler", glowTex, linear);
            pass.bindTexture("TrailSampler", trail, linear);
            pass.setUniform("HandGlassData", ubo);
            pass.draw(0, 6);
        }
    }

    @Override
    public void close() {
        if (seedRing != null) { seedRing.close(); seedRing = null; }
        if (kawaseRing != null) { kawaseRing.close(); kawaseRing = null; }
        if (glassRing != null) { glassRing.close(); glassRing = null; }
        if (trailRing != null) { trailRing.close(); trailRing = null; }
        if (vec4Buf != null) { MemoryUtil.memFree(vec4Buf); vec4Buf = null; }
        if (glassBuf != null) { MemoryUtil.memFree(glassBuf); glassBuf = null; }
    }
}
