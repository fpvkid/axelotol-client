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
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public class Arc2D {

    private static RenderPipeline pipeline;
    private static UboRing uniformRing;
    private static ByteBuffer dataBuffer;
    private static final int[] normalizedColors = new int[9];
    private static final int UNIFORM_SIZE = 272;
    private static final float FIXED_GUI_SCALE = 2.0f;

    public static RenderPipeline pipeline() {
        init();
        return pipeline;
    }

    public static void init() {
        if (pipeline != null)
            return;

        try {
            pipeline = RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "core/arc"))
                    .withVertexShader(Identifier.of("axelotol", "core/arc_vertex"))
                    .withFragmentShader(Identifier.of("axelotol", "core/arc_fragment"))
                    .withVertexFormat(VertexFormat.builder().build(), VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build();

            uniformRing = new UboRing("Arc2D Uniforms", UNIFORM_SIZE);
            dataBuffer = MemoryUtil.memAlloc(UNIFORM_SIZE);
        } catch (Exception ignored) {
        }
    }

    public static void draw(Matrix4f matrix, float x, float y, float size, float thickness, float degree,
                            float rotation, float z, int... colors) {
        draw(matrix, x, y, size, thickness, degree, rotation, z, true, colors);
    }

    public static void draw(Matrix4f matrix, float x, float y, float size, float thickness, float degree,
                            float rotation, float z, boolean rounded, int... colors) {
        if (pipeline == null)
            init();
        if (pipeline == null || uniformRing == null)
            return;

        MinecraftClient client = MinecraftClient.getInstance();
        int framebufferWidth = client.getWindow().getFramebufferWidth();
        int framebufferHeight = client.getWindow().getFramebufferHeight();

        int[] finalColors = normalizeColors(colors);

        ByteBuffer buffer = dataBuffer;
        buffer.clear();

        buffer.putFloat(matrix.m00()).putFloat(matrix.m01()).putFloat(matrix.m02()).putFloat(matrix.m03());
        buffer.putFloat(matrix.m10()).putFloat(matrix.m11()).putFloat(matrix.m12()).putFloat(matrix.m13());
        buffer.putFloat(matrix.m20()).putFloat(matrix.m21()).putFloat(matrix.m22()).putFloat(matrix.m23());
        buffer.putFloat(matrix.m30()).putFloat(matrix.m31()).putFloat(matrix.m32()).putFloat(matrix.m33());

        buffer.position(64);
        buffer.putFloat(x * FIXED_GUI_SCALE);
        buffer.putFloat(y * FIXED_GUI_SCALE);
        buffer.putFloat(size * FIXED_GUI_SCALE);
        buffer.putFloat(size * FIXED_GUI_SCALE);

        buffer.putFloat(size * FIXED_GUI_SCALE);
        buffer.putFloat(thickness * FIXED_GUI_SCALE);
        buffer.putFloat(degree);
        buffer.putFloat(rotation);

        buffer.putFloat(z);
        buffer.putFloat(FIXED_GUI_SCALE);
        buffer.putFloat((float) framebufferWidth);
        buffer.putFloat((float) framebufferHeight);

        buffer.position(112);
        for (int i = 0; i < 9; i++) {
            int color = finalColors[i];
            buffer.putFloat(((color >> 16) & 0xFF) / 255.0f);
            buffer.putFloat(((color >> 8) & 0xFF) / 255.0f);
            buffer.putFloat((color & 0xFF) / 255.0f);
            buffer.putFloat(((color >> 24) & 0xFF) / 255.0f);
        }
        buffer.putFloat(rounded ? 0f : 1f).putFloat(0f).putFloat(0f).putFloat(0f);
        buffer.flip();

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice uniformBuffer = uniformRing.write(buffer);

        Framebuffer framebuffer = client.getFramebuffer();

        try (RenderPass pass = encoder.createRenderPass(
                () -> "Arc2D",
                framebuffer.getColorAttachmentView(),
                OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            axelotol.util.render.shader.Scissor.apply(pass);
            pass.setUniform("Uniforms", uniformBuffer);
            pass.draw(0, 6);
        }
    }

    private static int[] normalizeColors(int[] colors) {
        if (colors.length == 1) {
            int c = colors[0];
            java.util.Arrays.fill(normalizedColors, c);
            return normalizedColors;
        }
        if (colors.length >= 9)
            return colors;
        int[] result = normalizedColors;
        for (int i = 0; i < 9; i++) {
            result[i] = i < colors.length ? colors[i] : colors[colors.length - 1];
        }
        return result;
    }

    public static void shutdown() {
        if (pipeline != null) axelotol.util.render.shader.VulkanShaders.release(pipeline);
        if (uniformRing != null) {
            uniformRing.close();
            uniformRing = null;
        }
        if (dataBuffer != null) {
            MemoryUtil.memFree(dataBuffer);
            dataBuffer = null;
        }
        pipeline = null;
    }
}
