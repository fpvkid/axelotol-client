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

public class AtmospherePipeline {
    public static final RenderPipeline SKY_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "pipeline/atmosphere_sky"))
                    .withVertexShader(Identifier.of("axelotol", "core/atmosphere"))
                    .withFragmentShader(Identifier.of("axelotol", "core/atmosphere"))
                    .withShaderDefine("SKY_ONLY")
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("AtmosphereData", UniformType.UNIFORM_BUFFER)
                    .withSampler("DepthSampler")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );
    public static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "pipeline/atmosphere"))
                    .withVertexShader(Identifier.of("axelotol", "core/atmosphere"))
                    .withFragmentShader(Identifier.of("axelotol", "core/atmosphere"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("AtmosphereData", UniformType.UNIFORM_BUFFER)
                    .withSampler("SceneSampler")
                    .withSampler("DepthSampler")
                    .withBlend(new BlendFunction(SourceFactor.ONE, DestFactor.ZERO, SourceFactor.ONE, DestFactor.ZERO))
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private static final int BUFFER_SIZE = 144;

    UboRing uniformRing;
    ByteBuffer dataBuffer;

    public void render(GpuTextureView target, GpuTextureView scene, GpuTextureView depth,
                       int width, int height, float time, float blur, int tint, float strength,
                       float shaderStyle, float presetStyle, float speed,
                       org.joml.Vector3f forward, org.joml.Vector3f right, org.joml.Vector3f up, float fov,
                       float playerSpeed, float playerHealth, float effectsOn,
                       float wetIntensity, float wetPuddles, float wetRipples, float atmoGlow,
                       int wetTint, float saturation, float camX, float camY, float camZ, float bloomIntensity) {
        ensureInitialized();
        prepare(width, height, time, blur, tint, strength, shaderStyle, presetStyle, speed, forward, right, up, fov,
                playerSpeed, playerHealth, effectsOn, wetIntensity, wetPuddles, wetRipples, atmoGlow, wetTint, saturation,
                camX, camY, camZ, bloomIntensity);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice uniformBuffer = uniformRing.write(dataBuffer);
        GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);

        boolean needScene = effectsOn != 0f || atmoGlow > 0.01f || Math.abs(saturation - 1f) > 0.01f || bloomIntensity > 0.01f;
        try (RenderPass pass = encoder.createRenderPass(() -> "axelotol:atmosphere", target, OptionalInt.empty())) {
            pass.setPipeline(needScene ? PIPELINE : SKY_PIPELINE);
            if (needScene) pass.bindTexture("SceneSampler", scene, linear);
            pass.bindTexture("DepthSampler", depth, nearest);
            pass.setUniform("AtmosphereData", uniformBuffer);
            pass.draw(0, 6);
        }
    }

    private void ensureInitialized() {
        if (dataBuffer != null) return;
        dataBuffer = MemoryUtil.memAlloc(BUFFER_SIZE);
        uniformRing = new UboRing("axelotol:atmosphere_uniforms", BUFFER_SIZE);
    }

    private void prepare(int width, int height, float time, float blur, int tint, float strength,
                         float shaderStyle, float presetStyle, float speed,
                         org.joml.Vector3f forward, org.joml.Vector3f right, org.joml.Vector3f up, float fov,
                         float playerSpeed, float playerHealth, float effectsOn,
                         float wetIntensity, float wetPuddles, float wetRipples, float atmoGlow,
                         int wetTint, float saturation, float camX, float camY, float camZ, float bloomIntensity) {
        dataBuffer.clear();
        dataBuffer.putFloat(width).putFloat(height).putFloat(time).putFloat(blur);
        dataBuffer.putFloat((tint >> 16 & 255) / 255.0F);
        dataBuffer.putFloat((tint >> 8 & 255) / 255.0F);
        dataBuffer.putFloat((tint & 255) / 255.0F);
        dataBuffer.putFloat(strength);
        dataBuffer.putFloat(shaderStyle).putFloat(RenderSystem.getDevice() instanceof net.vulkanmod.render.engine.FrameUploadDevice ? 1f : 0f).putFloat(speed).putFloat(playerSpeed);
        dataBuffer.putFloat(forward.x).putFloat(forward.y).putFloat(forward.z).putFloat(fov);
        dataBuffer.putFloat(right.x).putFloat(right.y).putFloat(right.z).putFloat(playerHealth);
        dataBuffer.putFloat(up.x).putFloat(up.y).putFloat(up.z).putFloat(effectsOn);
        dataBuffer.putFloat(wetIntensity).putFloat(wetPuddles).putFloat(wetRipples).putFloat(atmoGlow);
        dataBuffer.putFloat((wetTint >> 16 & 255) / 255.0F);
        dataBuffer.putFloat((wetTint >> 8 & 255) / 255.0F);
        dataBuffer.putFloat((wetTint & 255) / 255.0F);
        dataBuffer.putFloat(saturation);
        dataBuffer.putFloat(camX).putFloat(camY).putFloat(camZ).putFloat(bloomIntensity);
        dataBuffer.flip();
    }

    public void close() {
        if (uniformRing != null) uniformRing.close();
        if (dataBuffer != null) MemoryUtil.memFree(dataBuffer);
        uniformRing = null;
        dataBuffer = null;
    }
}
