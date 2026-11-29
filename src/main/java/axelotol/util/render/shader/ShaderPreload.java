package axelotol.util.render.shader;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.ShaderSourceGetter;
import net.minecraft.util.Identifier;
import axelotol.util.render.font.FontPipeline;
import axelotol.util.render.clientpipeline.ClientPipelines;
import axelotol.util.render.pipeline.*;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class ShaderPreload {

    private static boolean done;

    private ShaderPreload() {}

    public static void run() {
        if (done) return;
        done = true;

        GpuDevice device;
        try {
            device = RenderSystem.getDevice();
        } catch (Throwable ignored) {
            return;
        }
        if (device == null) return;

        ShaderSourceGetter getter = ShaderPreload::source;
        compile(device, getter, RectPipeline.PIPELINE);
        compile(device, getter, TexturePipeline.PIPELINE);
        compile(device, getter, FontPipeline.PIPELINE);
        compile(device, getter, BlurPipeline.PIPELINE);
        compile(device, getter, BlurPipeline.HORIZONTAL_PIPELINE);
        compile(device, getter, OutlinePipeline.PIPELINE);
        compile(device, getter, HandFxPipeline.MASK_PIPELINE);
        compile(device, getter, HandFxPipeline.SEED_PIPELINE);
        compile(device, getter, HandFxPipeline.KAWASE_PIPELINE);
        compile(device, getter, HandFxPipeline.TRAIL_PIPELINE);
        compile(device, getter, HandFxPipeline.GLASS_PIPELINE);
        compile(device, getter, FrameGenPipeline.FLOW_PIPELINE);
        compile(device, getter, FrameGenPipeline.INTERP_PIPELINE);
        compile(device, getter, FrameGenPipeline.REPROJ_PIPELINE);
        compile(device, getter, AtmospherePipeline.PIPELINE);
        compile(device, getter, AtmospherePipeline.SKY_PIPELINE);
        compile(device, getter, EspBoxPipeline.PIPELINE);
        compile(device, getter, CrosshairPipeline.PIPELINE);
        compile(device, getter, AuraGlowPipeline.PIPELINE);
        compile(device, getter, CrystalFx.PIPELINE);
        compile(device, getter, Shockwave3D.pipeline());
        compile(device, getter, Arc2D.pipeline());
        compile(device, getter, ArcOutline2D.pipeline());
        for (RenderPipeline pipeline : new RenderPipeline[]{
                ClientPipelines.ARMOR_GLOW_PIPELINE, ClientPipelines.ARMOR_PLASMA_PIPELINE,
                ClientPipelines.ARMOR_SHIELD_PIPELINE, ClientPipelines.ARMOR_HOLOGRAM_PIPELINE,
                ClientPipelines.ARMOR_CHROMA_PIPELINE, ClientPipelines.ARMOR_COSMOS_PIPELINE,
                ClientPipelines.ARMOR_GLOW_PREVIEW_PIPELINE, ClientPipelines.ARMOR_PLASMA_PREVIEW_PIPELINE,
                ClientPipelines.ARMOR_SHIELD_PREVIEW_PIPELINE, ClientPipelines.ARMOR_HOLOGRAM_PREVIEW_PIPELINE,
                ClientPipelines.ARMOR_CHROMA_PREVIEW_PIPELINE, ClientPipelines.ARMOR_COSMOS_PREVIEW_PIPELINE}) {
            compile(device, getter, pipeline);
        }
    }

    private static void compile(GpuDevice device, ShaderSourceGetter getter, RenderPipeline pipeline) {
        if (pipeline == null) return;
        try {
            if (VulkanShaders.owns(pipeline)) VulkanShaders.compile(pipeline, getter);
            else device.precompilePipeline(pipeline, getter);
        } catch (Throwable ignored) {}
    }

    private static String source(Identifier id, ShaderType type) {
        Identifier path = type.idConverter().toResourcePath(id);
        String entry = "assets/" + path.getNamespace() + "/" + path.getPath();
        try (InputStream stream = ShaderPreload.class.getClassLoader().getResourceAsStream(entry)) {
            return stream == null ? null : new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
