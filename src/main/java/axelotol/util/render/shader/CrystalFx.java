package axelotol.util.render.shader;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.util.Identifier;
import axelotol.modules.impl.combat.AutoCrystal;
import axelotol.util.render.pipeline.UboRing;
import axelotol.util.ui.Ui;

public final class CrystalFx {
    static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(Identifier.of("axelotol", "pipeline/crystal_fx"))
                    .withVertexShader(Identifier.of("axelotol", "core/armor_fx"))
                    .withFragmentShader(Identifier.of("axelotol", "core/crystal_fx"))
                    .withUniform("CrystalFx", UniformType.UNIFORM_BUFFER)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());
    private static final RenderLayer LAYER = RenderLayer.of("axelotol_crystal", RenderSetup.builder(PIPELINE)
            .texture("Sampler0", Identifier.ofVanilla("textures/entity/end_crystal/end_crystal.png"))
            .useLightmap()
            .outlineMode(RenderSetup.OutlineMode.AFFECTS_OUTLINE)
            .translucent()
            .expectedBufferSize(4096)
            .build());
    private static final UboRing uniforms = new UboRing("axelotol:crystal_fx", 32);
    private static final ByteBuffer data = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder());
    private static long frame = -1, stamp = System.nanoTime();
    private static float phase;
    private static GpuBufferSlice slice;

    private CrystalFx() {}

    public static RenderLayer layer() { return LAYER; }

    public static GpuBufferSlice uniform() {
        if (frame == UboRing.frame() && slice != null) return slice;
        frame = UboRing.frame();
        AutoCrystal module = AutoCrystal.getInstance();
        int color = module.getRenderColor().getColor();
        long now = System.nanoTime();
        float dt = Math.min(0.2f, (now - stamp) / 1.0e9f);
        stamp = now;
        if (Ui.motion()) phase = (phase + dt * module.getMaterialSpeed().getValue() * 0.2f) % 6.2831853f;
        data.clear();
        data.putFloat((color >> 16 & 255) / 255f).putFloat((color >> 8 & 255) / 255f)
                .putFloat((color & 255) / 255f).putFloat(module.getMaterialStrength().getValue() / 100f);
        data.putFloat(phase).putFloat(module.getMaterial().isSelected("Аврора") ? 1 : 0)
                .putFloat(module.getMaterial().isSelected("Обычный") ? 1 : 0).putFloat(0).flip();
        return slice = uniforms.write(data);
    }

    public static void close() {
        uniforms.close();
        slice = null;
        frame = -1;
    }
}
