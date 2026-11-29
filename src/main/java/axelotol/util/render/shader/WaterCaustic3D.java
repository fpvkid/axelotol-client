package axelotol.util.render.shader;

import axelotol.util.render.pipeline.UboRing;
import axelotol.util.render.pipeline.VertexRing;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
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
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;

public class WaterCaustic3D {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static RenderPipeline hologramPipeline;
    private static RenderPipeline cyberPipeline;
    private static RenderPipeline auroraPipeline;
    private static UboRing uniformRing;
    private static UboRing waterDataRing;
    private static VertexRing vertices;
    private static Vec3d origin = Vec3d.ZERO;
    private static final int UNIFORM_SIZE = 128;
    private static final int WATER_DATA_SIZE = 80;
    private static final int MAX_VERTICES = 16384;
    private static final int VERTEX_SIZE = 24;
    private static final int FLOATS_PER_VERTEX = 7;
    private static final float[] VERTEX_SCRATCH = new float[MAX_VERTICES * FLOATS_PER_VERTEX];
    private static int vertexCount;
    private static ByteBuffer uniformScratch;
    private static ByteBuffer waterScratch;
    private static ByteBuffer vertexScratch;

    public static void init() {
        if (hologramPipeline != null) return;
        try {
            VertexFormat format = VertexFormat.builder()
                    .add("inPosition", VertexFormatElement.POSITION)
                    .add("inColor", VertexFormatElement.COLOR)
                    .add("inUV", VertexFormatElement.UV)
                    .build();

            hologramPipeline = RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "3d/watercaustic"))
                    .withVertexShader(Identifier.of("axelotol", "3d/watercaustic_vertex"))
                    .withFragmentShader(Identifier.of("axelotol", "3d/watercaustic_fragment"))
                    .withVertexFormat(format, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                    .withUniform("WaterData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withCull(false)
                    .withDepthWrite(false)
                    .build();

            cyberPipeline = RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "3d/cyber"))
                    .withVertexShader(Identifier.of("axelotol", "3d/watercaustic_vertex"))
                    .withFragmentShader(Identifier.of("axelotol", "3d/cyber_fragment"))
                    .withVertexFormat(format, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                    .withUniform("WaterData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withCull(false)
                    .withDepthWrite(false)
                    .build();

            auroraPipeline = RenderPipeline.builder()
                    .withLocation(Identifier.of("axelotol", "3d/aurora"))
                    .withVertexShader(Identifier.of("axelotol", "3d/watercaustic_vertex"))
                    .withFragmentShader(Identifier.of("axelotol", "3d/grid_fragment"))
                    .withVertexFormat(format, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("Uniforms", UniformType.UNIFORM_BUFFER)
                    .withUniform("WaterData", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withCull(false)
                    .withDepthWrite(false)
                    .build();

            uniformRing = new UboRing("WaterCaustic3D Uniforms", UNIFORM_SIZE);
            waterDataRing = new UboRing("WaterCaustic3D Data", WATER_DATA_SIZE);
            vertices = new VertexRing("WaterCaustic3D Vertices", VERTEX_SIZE, MAX_VERTICES);

            uniformScratch = MemoryUtil.memAlloc(UNIFORM_SIZE);
            waterScratch = MemoryUtil.memAlloc(WATER_DATA_SIZE);
            vertexScratch = MemoryUtil.memAlloc(MAX_VERTICES * VERTEX_SIZE);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void begin() {
        if (hologramPipeline == null) init();
        vertexCount = 0;
        origin = Vec3d.ZERO;
    }

    public static void box(Box box) {
        if (vertexCount == 0) origin = mc.gameRenderer.getCamera().getCameraPos();
        boxOffset(box, origin.x, origin.y, origin.z);
    }

    public static void boxLocal(Box box) {
        boxOffset(box, 0f, 0f, 0f);
    }

    private static void boxOffset(Box box, double offsetX, double offsetY, double offsetZ) {
        float rx1 = (float) (box.minX - offsetX);
        float ry1 = (float) (box.minY - offsetY);
        float rz1 = (float) (box.minZ - offsetZ);
        float rx2 = (float) (box.maxX - offsetX);
        float ry2 = (float) (box.maxY - offsetY);
        float rz2 = (float) (box.maxZ - offsetZ);
        float dx = (float) (box.maxX - box.minX);
        float dy = (float) (box.maxY - box.minY);
        float dz = (float) (box.maxZ - box.minZ);

        quad(dx, dz, rx1, ry1, rz1, rx2, ry1, rz1, rx2, ry1, rz2, rx1, ry1, rz2);
        quad(dx, dz, rx1, ry2, rz2, rx2, ry2, rz2, rx2, ry2, rz1, rx1, ry2, rz1);
        quad(dx, dy, rx2, ry1, rz1, rx1, ry1, rz1, rx1, ry2, rz1, rx2, ry2, rz1);
        quad(dx, dy, rx1, ry1, rz2, rx2, ry1, rz2, rx2, ry2, rz2, rx1, ry2, rz2);
        quad(dz, dy, rx1, ry1, rz1, rx1, ry1, rz2, rx1, ry2, rz2, rx1, ry2, rz1);
        quad(dz, dy, rx2, ry1, rz2, rx2, ry1, rz1, rx2, ry2, rz1, rx2, ry2, rz2);
    }

    private static void quad(float faceW, float faceH,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4) {
        addVertex(x1, y1, z1, 0, 0, faceW, faceH);
        addVertex(x2, y2, z2, 1, 0, faceW, faceH);
        addVertex(x3, y3, z3, 1, 1, faceW, faceH);
        addVertex(x1, y1, z1, 0, 0, faceW, faceH);
        addVertex(x3, y3, z3, 1, 1, faceW, faceH);
        addVertex(x4, y4, z4, 0, 1, faceW, faceH);
    }

    private static void addVertex(float x, float y, float z, float u, float v, float faceW, float faceH) {
        if (vertexCount >= MAX_VERTICES) return;
        int base = vertexCount * FLOATS_PER_VERTEX;
        VERTEX_SCRATCH[base] = x;
        VERTEX_SCRATCH[base + 1] = y;
        VERTEX_SCRATCH[base + 2] = z;
        VERTEX_SCRATCH[base + 3] = u;
        VERTEX_SCRATCH[base + 4] = v;
        VERTEX_SCRATCH[base + 5] = faceW;
        VERTEX_SCRATCH[base + 6] = faceH;
        vertexCount++;
    }

    public static boolean end(int color, float alpha, float time, float scale) {
        return end(color, 0xFFFFFF, alpha, time, scale, "Hologram");
    }

    public static boolean end(int color, int patternColor, float alpha, float time, float scale) {
        return end(color, patternColor, alpha, time, scale, "Hologram");
    }

    public static boolean end(int color, int patternColor, float alpha, float time, float scale, String mode) {
        return endCustom(axelotol.util.render.Render3D.lastProjMat,
                axelotol.util.render.Render3D.lastWorldSpaceMatrix,
                color, patternColor, alpha, time, scale, mode);
    }

    public static boolean endCustom(Matrix4f projection, Matrix4f modelView, int color, int patternColor,
                                    float alpha, float time, float scale, String mode) {
        if (hologramPipeline == null || vertexCount == 0 || uniformRing == null || vertices == null
                || uniformScratch == null || projection == null || modelView == null) {
            vertexCount = 0;
            return false;
        }
        int count = Math.min(vertexCount, MAX_VERTICES);
        RenderPipeline targetPipeline = switch (mode) {
            case "Cyber" -> cyberPipeline;
            case "Aurora", "Grid" -> auroraPipeline;
            default -> hologramPipeline;
        };
        if (targetPipeline == null) {
            vertexCount = 0;
            return false;
        }

        uniformScratch.clear();
        putMatrix(uniformScratch, projection);
        putMatrix(uniformScratch, modelView);
        uniformScratch.flip();

        waterScratch.clear();
        waterScratch.putFloat(((color >> 16) & 0xFF) / 255.0f)
                .putFloat(((color >> 8) & 0xFF) / 255.0f)
                .putFloat((color & 0xFF) / 255.0f)
                .putFloat(alpha);
        waterScratch.putFloat(((patternColor >> 16) & 0xFF) / 255.0f)
                .putFloat(((patternColor >> 8) & 0xFF) / 255.0f)
                .putFloat((patternColor & 0xFF) / 255.0f)
                .putFloat(scale);
        waterScratch.putFloat(time).putFloat(0f).putFloat(0f).putFloat(0f);

        waterScratch.putFloat((float) origin.x).putFloat((float) origin.y).putFloat((float) origin.z).putFloat(0f);
        waterScratch.flip();

        vertexScratch.clear();
        for (int i = 0; i < count; i++) {
            int base = i * FLOATS_PER_VERTEX;
            vertexScratch.putFloat(VERTEX_SCRATCH[base])
                    .putFloat(VERTEX_SCRATCH[base + 1])
                    .putFloat(VERTEX_SCRATCH[base + 2]);
            vertexScratch.put(encodeSize(VERTEX_SCRATCH[base + 5]))
                    .put(encodeSize(VERTEX_SCRATCH[base + 6]))
                    .put((byte) 0xFF)
                    .put((byte) 0xFF);
            vertexScratch.putFloat(VERTEX_SCRATCH[base + 3]).putFloat(VERTEX_SCRATCH[base + 4]);
        }
        vertexScratch.flip();

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice uniformBuffer = uniformRing.write(uniformScratch);
        GpuBufferSlice waterDataBuffer = waterDataRing.write(waterScratch);
        VertexRing.Slice batch = vertices.write(vertexScratch);

        Framebuffer framebuffer = mc.getFramebuffer();
        try (RenderPass pass = encoder.createRenderPass(
                () -> "WaterCaustic3D",
                framebuffer.getColorAttachmentView(),
                OptionalInt.empty(),
                framebuffer.getDepthAttachmentView(),
                OptionalDouble.empty())) {
            pass.setPipeline(targetPipeline);
            pass.setUniform("Uniforms", uniformBuffer);
            pass.setUniform("WaterData", waterDataBuffer);
            pass.setVertexBuffer(0, batch.buffer());
            pass.draw(batch.first(), batch.count());
        }
        vertexCount = 0;
        return true;
    }

    public static boolean end(MatrixStack matrices, int color, float alpha, float time, float scale) {
        return end(matrices, color, 0xFFFFFF, alpha, time, scale, "Hologram");
    }

    public static boolean end(MatrixStack matrices, int color, int patternColor, float alpha, float time, float scale) {
        return end(matrices, color, patternColor, alpha, time, scale, "Hologram");
    }

    public static boolean end(MatrixStack matrices, int color, int patternColor, float alpha, float time, float scale, String mode) {
        return end(color, patternColor, alpha, time, scale, mode);
    }

    private static byte encodeSize(float blocks) {
        int scaled = Math.round(Math.min(16f, Math.max(0.0625f, blocks)) * 255f / 16f);
        return (byte) Math.max(1, Math.min(255, scaled));
    }

    private static void putMatrix(ByteBuffer buffer, Matrix4f matrix) {
        buffer.putFloat(matrix.m00()).putFloat(matrix.m01()).putFloat(matrix.m02()).putFloat(matrix.m03());
        buffer.putFloat(matrix.m10()).putFloat(matrix.m11()).putFloat(matrix.m12()).putFloat(matrix.m13());
        buffer.putFloat(matrix.m20()).putFloat(matrix.m21()).putFloat(matrix.m22()).putFloat(matrix.m23());
        buffer.putFloat(matrix.m30()).putFloat(matrix.m31()).putFloat(matrix.m32()).putFloat(matrix.m33());
    }
}
