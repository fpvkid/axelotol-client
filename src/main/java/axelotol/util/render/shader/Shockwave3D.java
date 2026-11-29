package axelotol.util.render.shader;

import axelotol.util.render.pipeline.UboRing;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import axelotol.util.render.Render3D;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public final class Shockwave3D {

    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private static final int MAX_RINGS = 48;
    private static final int VERTEX_SIZE = 24;
    private static final int UNIFORM_SIZE = 128;
    private static final int DATA_SIZE = 16;

    private static RenderPipeline pipeline;
    private static UboRing uniformRing;
    private static UboRing dataRing;
    private static GpuBuffer vertexBuffer;
    private static ByteBuffer uniformScratch;
    private static ByteBuffer dataScratch;
    private static ByteBuffer vertexScratch;
    private static boolean failed;
    private static int rings;

    private Shockwave3D() {}

    public static boolean available() {
        init();
        return pipeline != null;
    }

    public static RenderPipeline pipeline() {
        init();
        return pipeline;
    }

    private static void init() {
        if (pipeline != null || failed) return;
        try {
            VertexFormat format = VertexFormat.builder()
                    .add("inPosition", VertexFormatElement.POSITION)
                    .add("inColor", VertexFormatElement.COLOR)
                    .add("inUV", VertexFormatElement.UV)
                    .build();

            pipeline = RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "3d/shockwave"))
                    .withVertexShader(Identifier.of("axelotol", "3d/shockwave_vertex"))
                    .withFragmentShader(Identifier.of("axelotol", "3d/shockwave_fragment"))
                    .withVertexFormat(format, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                    .withUniform("ShockData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withCull(false)
                    .withDepthWrite(false)
                    .build();

            uniformRing = new UboRing("Shockwave3D Uniforms", UNIFORM_SIZE);
            dataRing = new UboRing("Shockwave3D Data", DATA_SIZE);
            vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "Shockwave3D Vertices",
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, MAX_RINGS * 6 * VERTEX_SIZE);

            uniformScratch = MemoryUtil.memAlloc(UNIFORM_SIZE);
            dataScratch = MemoryUtil.memAlloc(DATA_SIZE);
            vertexScratch = MemoryUtil.memAlloc(MAX_RINGS * 6 * VERTEX_SIZE);
        } catch (Exception exception) {
            failed = true;
            pipeline = null;
        }
    }

    public static void ring(Vec3d center, float radius, float age, float seed) {
        ring(center, radius, age, seed, 0);
    }

    public static void ring(Vec3d center, float radius, float age, float seed, int mode) {
        if (rings >= MAX_RINGS) return;

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        float cx = (float) (center.x - cam.x);
        float cy = (float) (center.y - cam.y);
        float cz = (float) (center.z - cam.z);
        byte a = pack(age);
        byte s = pack(seed);
        byte m = (byte) (mode == 0 ? 0 : 255);

        float x0 = cx - radius, x1 = cx + radius;
        float z0 = cz - radius, z1 = cz + radius;
        vertex(x0, cy, z0, 0f, 0f, a, s, m);
        vertex(x1, cy, z0, 1f, 0f, a, s, m);
        vertex(x1, cy, z1, 1f, 1f, a, s, m);
        vertex(x0, cy, z0, 0f, 0f, a, s, m);
        vertex(x1, cy, z1, 1f, 1f, a, s, m);
        vertex(x0, cy, z1, 0f, 1f, a, s, m);
        rings++;
    }

    private static byte pack(float value) {
        return (byte) Math.round(Math.min(1f, Math.max(0f, value)) * 255f);
    }

    private static void vertex(float x, float y, float z, float u, float v, byte age, byte seed, byte mode) {
        vertexScratch.putFloat(x).putFloat(y).putFloat(z)
                .put(age).put(seed).put(mode).put((byte) 0xFF)
                .putFloat(u).putFloat(v);
    }

    public static void flush(int color, float alpha) {
        int count = rings;
        rings = 0;
        if (count == 0) return;

        try {
            vertexScratch.flip();
            uniformScratch.clear();
            putMatrix(uniformScratch, Render3D.lastProjMat);
            putMatrix(uniformScratch, Render3D.lastWorldSpaceMatrix);
            uniformScratch.flip();

            dataScratch.clear();
            dataScratch.putFloat(((color >> 16) & 0xFF) / 255f)
                    .putFloat(((color >> 8) & 0xFF) / 255f)
                    .putFloat((color & 0xFF) / 255f)
                    .putFloat(alpha);
            dataScratch.flip();

            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            GpuBufferSlice uniformBuffer = uniformRing.write(uniformScratch);
            GpuBufferSlice dataBuffer = dataRing.write(dataScratch);
            encoder.writeToBuffer(vertexBuffer.slice(0, count * 6 * VERTEX_SIZE), vertexScratch);

            Framebuffer framebuffer = mc.getFramebuffer();
            try (RenderPass pass = encoder.createRenderPass(
                    () -> "Shockwave3D",
                    framebuffer.getColorAttachmentView(),
                    OptionalInt.empty(),
                    framebuffer.getDepthAttachmentView(),
                    OptionalDouble.empty())) {
                pass.setPipeline(pipeline);
                pass.setUniform("Uniforms", uniformBuffer);
                pass.setUniform("ShockData", dataBuffer);
                pass.setVertexBuffer(0, vertexBuffer);
                pass.draw(0, count * 6);
            }
        } catch (Exception exception) {
            failed = true;
            pipeline = null;
            exception.printStackTrace();
        } finally {
            vertexScratch.clear();
        }
    }

    private static void putMatrix(ByteBuffer buffer, Matrix4f matrix) {
        buffer.putFloat(matrix.m00()).putFloat(matrix.m01()).putFloat(matrix.m02()).putFloat(matrix.m03());
        buffer.putFloat(matrix.m10()).putFloat(matrix.m11()).putFloat(matrix.m12()).putFloat(matrix.m13());
        buffer.putFloat(matrix.m20()).putFloat(matrix.m21()).putFloat(matrix.m22()).putFloat(matrix.m23());
        buffer.putFloat(matrix.m30()).putFloat(matrix.m31()).putFloat(matrix.m32()).putFloat(matrix.m33());
    }
}
