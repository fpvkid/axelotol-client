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
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class FrameGenPipeline implements AutoCloseable {
    private static final Identifier VSH = Identifier.of("axelotol", "core/framegen");
    private static final BlendFunction REPLACE = new BlendFunction(
            SourceFactor.ONE, DestFactor.ZERO,
            SourceFactor.ONE, DestFactor.ZERO
    );

    public static final RenderPipeline FLOW_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "pipeline/framegen_flow"))
                    .withVertexShader(VSH)
                    .withFragmentShader(Identifier.of("axelotol", "core/framegen_flow"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("FrameGenFlowData", UniformType.UNIFORM_BUFFER)
                    .withSampler("PrevColor")
                    .withSampler("CurrColor")
                    .withSampler("CurrDepth")
                    .withBlend(REPLACE)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    public static final RenderPipeline INTERP_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "pipeline/framegen_interp"))
                    .withVertexShader(VSH)
                    .withFragmentShader(Identifier.of("axelotol", "core/framegen_interp"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("FrameGenInterpData", UniformType.UNIFORM_BUFFER)
                    .withSampler("PrevColor")
                    .withSampler("CurrColor")
                    .withSampler("PrevDepth")
                    .withSampler("CurrDepth")
                    .withSampler("FlowTex")
                    .withBlend(REPLACE)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    public static final RenderPipeline REPROJ_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "pipeline/framegen_reproj"))
                    .withVertexShader(VSH)
                    .withFragmentShader(Identifier.of("axelotol", "core/framegen_reproj"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("FrameGenReprojData", UniformType.UNIFORM_BUFFER)
                    .withSampler("CurrColor")
                    .withSampler("CurrDepth")
                    .withBlend(REPLACE)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final int FLOW_UBO_SIZE = 96;
    private static final int INTERP_UBO_SIZE = 160;
    private static final int REPROJ_UBO_SIZE = 80;

    private ByteBuffer flowBuf;
    private ByteBuffer interpBuf;
    private ByteBuffer reprojBuf;
    private UboRing flowRing;
    private UboRing interpRing;
    private UboRing reprojRing;

    private void ensureBuffers() {
        if (flowBuf == null) flowBuf = MemoryUtil.memAlloc(FLOW_UBO_SIZE);
        if (interpBuf == null) interpBuf = MemoryUtil.memAlloc(INTERP_UBO_SIZE);
        if (reprojBuf == null) reprojBuf = MemoryUtil.memAlloc(REPROJ_UBO_SIZE);
        if (flowRing == null) flowRing = new UboRing("minecraft:framegen_flow_ubo", FLOW_UBO_SIZE);
        if (interpRing == null) interpRing = new UboRing("minecraft:framegen_interp_ubo", INTERP_UBO_SIZE);
        if (reprojRing == null) reprojRing = new UboRing("minecraft:framegen_reproj_ubo", REPROJ_UBO_SIZE);
    }

    private static void putMat4(ByteBuffer buf, Matrix4f m) {
        buf.putFloat(m.m00()).putFloat(m.m01()).putFloat(m.m02()).putFloat(m.m03());
        buf.putFloat(m.m10()).putFloat(m.m11()).putFloat(m.m12()).putFloat(m.m13());
        buf.putFloat(m.m20()).putFloat(m.m21()).putFloat(m.m22()).putFloat(m.m23());
        buf.putFloat(m.m30()).putFloat(m.m31()).putFloat(m.m32()).putFloat(m.m33());
    }

    public void computeFlow(GpuTextureView target, GpuTextureView prevColor, GpuTextureView currColor,
                            GpuTextureView currDepth, Matrix4f currToPrev, int flowW, int flowH,
                            int fullW, int fullH, float maxFlowUv) {
        ensureBuffers();
        flowBuf.clear();
        putMat4(flowBuf, currToPrev);
        flowBuf.putFloat(1.0f / flowW).putFloat(1.0f / flowH).putFloat(1.0f / fullW).putFloat(1.0f / fullH);
        flowBuf.putFloat(maxFlowUv).putFloat(0.0f).putFloat(0.0f).putFloat(0.0f);
        flowBuf.flip();
        GpuBufferSlice ubo = flowRing.write(flowBuf);

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        try (RenderPass pass = encoder.createRenderPass(() -> "minecraft:framegen_flow_pass", target, OptionalInt.empty())) {
            pass.setPipeline(FLOW_PIPELINE);
            pass.bindTexture("PrevColor", prevColor, linear);
            pass.bindTexture("CurrColor", currColor, linear);
            pass.bindTexture("CurrDepth", currDepth, nearest);
            pass.setUniform("FrameGenFlowData", ubo);
            pass.draw(0, 6);
        }
    }

    public void interpolate(GpuTextureView target, GpuTextureView prevColor, GpuTextureView currColor,
                            GpuTextureView prevDepth, GpuTextureView currDepth, GpuTextureView flowTex,
                            Matrix4f currToPrev, Matrix4f prevToCurr, float alpha, boolean useFlow,
                            float sharpness, float maxFlowUv, int fullW, int fullH, int flowW, int flowH) {
        ensureBuffers();
        interpBuf.clear();
        putMat4(interpBuf, currToPrev);
        putMat4(interpBuf, prevToCurr);
        interpBuf.putFloat(alpha).putFloat(useFlow ? 1.0f : 0.0f).putFloat(sharpness).putFloat(maxFlowUv);
        interpBuf.putFloat(1.0f / fullW).putFloat(1.0f / fullH).putFloat(1.0f / flowW).putFloat(1.0f / flowH);
        interpBuf.flip();
        GpuBufferSlice ubo = interpRing.write(interpBuf);

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        try (RenderPass pass = encoder.createRenderPass(() -> "minecraft:framegen_interp_pass", target, OptionalInt.empty())) {
            pass.setPipeline(INTERP_PIPELINE);
            pass.bindTexture("PrevColor", prevColor, linear);
            pass.bindTexture("CurrColor", currColor, linear);
            pass.bindTexture("PrevDepth", prevDepth, nearest);
            pass.bindTexture("CurrDepth", currDepth, nearest);
            pass.bindTexture("FlowTex", flowTex, linear);
            pass.setUniform("FrameGenInterpData", ubo);
            pass.draw(0, 6);
        }
    }

    public void reproject(GpuTextureView target, GpuTextureView currColor, GpuTextureView currDepth,
                          Matrix4f liveToCurr, float sharpness, int fullW, int fullH) {
        ensureBuffers();
        reprojBuf.clear();
        putMat4(reprojBuf, liveToCurr);
        reprojBuf.putFloat(sharpness).putFloat(0.0f).putFloat(1.0f / fullW).putFloat(1.0f / fullH);
        reprojBuf.flip();
        GpuBufferSlice ubo = reprojRing.write(reprojBuf);

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
        try (RenderPass pass = encoder.createRenderPass(() -> "minecraft:framegen_reproj_pass", target, OptionalInt.empty())) {
            pass.setPipeline(REPROJ_PIPELINE);
            pass.bindTexture("CurrColor", currColor, linear);
            pass.bindTexture("CurrDepth", currDepth, nearest);
            pass.setUniform("FrameGenReprojData", ubo);
            pass.draw(0, 6);
        }
    }

    @Override
    public void close() {
        if (flowRing != null) { flowRing.close(); flowRing = null; }
        if (interpRing != null) { interpRing.close(); interpRing = null; }
        if (reprojRing != null) { reprojRing.close(); reprojRing = null; }
        if (flowBuf != null) { MemoryUtil.memFree(flowBuf); flowBuf = null; }
        if (interpBuf != null) { MemoryUtil.memFree(interpBuf); interpBuf = null; }
        if (reprojBuf != null) { MemoryUtil.memFree(reprojBuf); reprojBuf = null; }
    }
}
