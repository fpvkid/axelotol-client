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

public final class MotionBlurPipeline {
    public static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "pipeline/motion_blur"))
                    .withVertexShader(Identifier.of("axelotol", "core/motion_blur"))
                    .withFragmentShader(Identifier.of("axelotol", "core/motion_blur"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("MotionBlurData", UniformType.UNIFORM_BUFFER)
                    .withSampler("SceneSampler")
                    .withSampler("DepthSampler")
                    .withBlend(new BlendFunction(SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO))
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final int BUFFER_SIZE = 96; // 2 * vec4 (32) + mat4 (64)

    private UboRing uniformRing;
    private ByteBuffer dataBuffer;

    public void render(GpuTextureView target, GpuTextureView scene, GpuTextureView depth,
                       float strength, float maxRadius, int samples, int flags,
                       float handCutoff, float aspect, Matrix4f currToPrev) {
        ensureInitialized();
        dataBuffer.clear();
        dataBuffer.putFloat(strength);
        dataBuffer.putFloat(maxRadius);
        dataBuffer.putFloat((float) samples);
        dataBuffer.putFloat((float) flags);

        dataBuffer.putFloat(handCutoff);
        dataBuffer.putFloat(aspect);
        dataBuffer.putFloat(RenderSystem.getDevice() instanceof net.vulkanmod.render.engine.FrameUploadDevice ? 1f : 0f);
        dataBuffer.putFloat(0f);

        currToPrev.get(32, dataBuffer);
        dataBuffer.position(BUFFER_SIZE);
        dataBuffer.flip();

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice uniformBuffer = uniformRing.write(dataBuffer);
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

        try (RenderPass pass = encoder.createRenderPass(() -> "axelotol:motion_blur", target, OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.bindTexture("SceneSampler", scene, linear);
            pass.bindTexture("DepthSampler", depth, nearest);
            pass.setUniform("MotionBlurData", uniformBuffer);
            pass.draw(0, 6);
        }
    }

    private void ensureInitialized() {
        if (dataBuffer != null) return;
        dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        uniformRing = new UboRing("axelotol:motion_blur_uniforms", BUFFER_SIZE);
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
    }
}
