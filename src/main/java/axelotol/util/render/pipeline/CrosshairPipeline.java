package axelotol.util.render.pipeline;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import axelotol.util.render.Render2D;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class CrosshairPipeline {
    private static final Identifier SHADER = Identifier.of("axelotol", "core/crosshair");
    public static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("axelotol", "pipeline/crosshair"))
            .withVertexShader(SHADER).withFragmentShader(SHADER)
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("CrosshairData", UniformType.UNIFORM_BUFFER)
            .withBlend(BlendFunction.TRANSLUCENT).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).build());
    private static final int BYTES = 80;
    private final UboRing ring = new UboRing("axelotol:crosshair", BYTES);
    private ByteBuffer data;

    public void draw(float x, float y, float scale, int style, float length, float thickness, float gap,
                     float radius, float dot, float outline, int indicator, float charge, float hit, int color) {
        if ((color >>> 24) == 0) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (data == null) {
            data = MemoryUtil.memAlloc(BYTES);
        }
        Render2D.flushBatches();
        float extent = Math.max(Math.max((length + gap) * 1.42f, radius), dot) + 12f * scale + outline;
        float gui = Render2D.getFixedGuiScale();
        data.clear();
        data.putFloat(mc.getWindow().getFramebufferWidth() / gui).putFloat(mc.getWindow().getFramebufferHeight() / gui)
                .putFloat(extent).putFloat(scale);
        data.putFloat(x).putFloat(y).putFloat(style).putFloat(outline);
        data.putFloat(length).putFloat(thickness).putFloat(gap).putFloat(radius);
        data.putFloat(dot).putFloat(indicator).putFloat(charge).putFloat(hit);
        data.putFloat(((color >> 16) & 255) / 255f).putFloat(((color >> 8) & 255) / 255f)
                .putFloat((color & 255) / 255f).putFloat((color >>> 24) / 255f);
        data.flip();
        GpuBufferSlice uniform = ring.write(data);
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        try (var pass = encoder.createRenderPass(() -> "axelotol:crosshair", mc.getFramebuffer().getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            axelotol.util.render.shader.Scissor.apply(pass);
            pass.setUniform("CrosshairData", uniform);
            pass.draw(0, 6);
        }
    }

    public void close() {
        ring.close();
        if (data != null) {
            MemoryUtil.memFree(data);
            data = null;
        }
    }
}
