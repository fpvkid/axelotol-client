package axelotol.util.render.shader;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import axelotol.util.render.pipeline.UboRing;
import net.minecraft.util.math.MathHelper;

public final class ArmorFx {
    private static final UboRing uniforms = new UboRing("axelotol:armor_fx", 48);
    private static final ByteBuffer data = ByteBuffer.allocateDirect(48).order(ByteOrder.nativeOrder());
    private static long stamp = System.nanoTime(), frame = -1;
    private static float phase, pulse;
    private static GpuBufferSlice slice;
    private static final UboRing previewUniforms = new UboRing("axelotol:armor_preview", 64);
    private static final ByteBuffer previewData = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder());
    private static final org.joml.Matrix4f previewMatrix = new org.joml.Matrix4f();
    private static GpuBufferSlice previewSlice;
    private static net.minecraft.client.render.entity.state.EntityRenderState previewState;

    private ArmorFx() {}

    public static GpuBufferSlice write(int rgb, float cover, float glow, float edge, float scale,
                                      float speed, float depth, float pulseSpeed) {
        if (frame == UboRing.frame() && slice != null) return slice;
        frame = UboRing.frame();
        long now = System.nanoTime();
        float dt = MathHelper.clamp((now - stamp) / 1.0e9f, 0f, 0.2f);
        stamp = now;
        phase = wrap(phase + dt * speed / 9f);
        pulse = wrap(pulse + dt * pulseSpeed / 2.8f);
        float breath = 1f - depth * (0.5f - 0.5f * MathHelper.cos(pulse * MathHelper.TAU));
        data.clear();
        data.putFloat((rgb >> 16 & 255) / 255f).putFloat((rgb >> 8 & 255) / 255f).putFloat((rgb & 255) / 255f).putFloat(cover);
        data.putFloat(glow).putFloat(edge).putFloat(breath).putFloat(scale);
        data.putFloat(phase).putFloat(0).putFloat(0).putFloat(0).flip();
        return slice = uniforms.write(data);
    }

    public static void close() {
        uniforms.close();
        previewUniforms.close();
        slice = null;
        previewSlice = null;
        previewState = null;
        frame = -1;
    }

    public static void preview(net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState state,
                               net.minecraft.client.util.math.MatrixStack matrices) {
        previewMatrix.set(matrices.peek().getPositionMatrix()).translate(state.translation()).rotate(state.rotation()).invert();
        previewData.clear();
        previewMatrix.get(0, previewData);
        previewSlice = previewUniforms.write(previewData);
        previewState = state.renderState();
    }

    public static boolean isPreview(Object state) {
        return state != null && state == previewState;
    }

    public static void endPreview() {
        previewState = null;
    }

    public static int packOriginY(double entityY, double cameraY) {
        return (int) Math.round((entityY - cameraY) * 4096.0);
    }

    public static GpuBufferSlice previewUniform() {
        return previewSlice;
    }

    public static GpuBufferSlice uniform() {
        return slice;
    }

    private static float wrap(float value) {
        return value - (float) Math.floor(value);
    }
}
