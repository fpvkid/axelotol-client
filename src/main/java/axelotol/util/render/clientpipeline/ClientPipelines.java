package axelotol.util.render.clientpipeline;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.LayeringTransform;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.util.function.Function;

import static net.minecraft.client.gl.RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET;

public class ClientPipelines {
    public static final RenderPipeline ROMB_ESP_PIPELINE = registerTexEsp("pipeline/romb_esp", false);
    public static final Function<Identifier, RenderLayer> ROMB_ESP = texLayer("romb_esp", ROMB_ESP_PIPELINE, 1536);

    public static final RenderPipeline GHOSTS_ESP_PIPELINE = registerTexEsp("pipeline/ghosts_esp", false);
    public static final Function<Identifier, RenderLayer> GHOSTS_ESP = texLayer("ghosts_esp", GHOSTS_ESP_PIPELINE, 2048);

    public static final RenderPipeline CHAIN_ESP_PIPELINE = registerTexEsp("pipeline/chain_esp", false);
    public static final Function<Identifier, RenderLayer> CHAIN_ESP = texLayer("chain_esp", CHAIN_ESP_PIPELINE, 1536);

    public static final RenderPipeline BLOOM_ESP_PIPELINE = registerTexEsp("pipeline/bloom_esp", false);
    public static final Function<Identifier, RenderLayer> BLOOM_ESP = texLayer("bloom_esp", BLOOM_ESP_PIPELINE, 2048);

    public static final RenderPipeline BLOOM_DEPTH_PIPELINE = registerTexEsp("pipeline/bloom_depth", true);
    public static final Function<Identifier, RenderLayer> BLOOM_DEPTH = texLayer("bloom_depth", BLOOM_DEPTH_PIPELINE, 2048);

    public static final RenderPipeline GUI_ARROW_BLEND_PIPELINE = registerTexEsp("pipeline/gui_arrow_blend", false);
    public static final Function<Identifier, RenderLayer> GUI_ARROW_BLEND = texLayer("gui_arrow_blend", GUI_ARROW_BLEND_PIPELINE, 256);

    public static final RenderPipeline CRYSTAL_FILLED_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation("pipeline/crystal_filled")
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .build()
    );

    public static final RenderLayer CRYSTAL_FILLED = RenderLayer.of(
            "crystal_filled",
            RenderSetup.builder(CRYSTAL_FILLED_PIPELINE)
                    .translucent()
                    .expectedBufferSize(8192)
                    .build()
    );

    public static final RenderPipeline CRYSTAL_GLOW_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation("pipeline/crystal_glow")
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .build()
    );

    public static final RenderLayer CRYSTAL_GLOW = RenderLayer.of(
            "crystal_glow",
            RenderSetup.builder(CRYSTAL_GLOW_PIPELINE)
                    .expectedBufferSize(4096)
                    .build()
    );

    public static final RenderPipeline CHINA_HAT_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation("pipeline/china_hat")
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(true)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .build()
    );

    public static final RenderLayer CHINA_HAT = RenderLayer.of(
            "china_hat",
            RenderSetup.builder(CHINA_HAT_PIPELINE)
                    .translucent()
                    .expectedBufferSize(32768)
                    .build()
    );

    public static final RenderPipeline WORLD_PARTICLES_COLOR_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("axelotol", "world_particles_color"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    public static final RenderLayer WORLD_PARTICLES_QUADS = RenderLayer.of(
            "world_particles_cube",
            RenderSetup.builder(WORLD_PARTICLES_COLOR_PIPELINE)
                    .expectedBufferSize(393216)
                    .build()
    );

    public static final RenderPipeline WORLD_PARTICLES_LINES_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("axelotol", "world_particles_lines"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.DEBUG_LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    public static final RenderLayer WORLD_PARTICLES_LINES = RenderLayer.of(
            "world_particles_lines",
            RenderSetup.builder(WORLD_PARTICLES_LINES_PIPELINE)
                    .expectedBufferSize(393216)
                    .build()
    );

    public static final RenderPipeline LINES_NO_DEPTH_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.RENDERTYPE_LINES_SNIPPET)
                    .withLocation(Identifier.of("axelotol", "lines_no_depth"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR_NORMAL_LINE_WIDTH, VertexFormat.DrawMode.LINES)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .build()
    );

    public static final RenderLayer LINES_NO_DEPTH = RenderLayer.of(
            "lines_no_depth",
            RenderSetup.builder(LINES_NO_DEPTH_PIPELINE)
                    .translucent()
                    .expectedBufferSize(2048)
                    .build()
    );

    public static final RenderPipeline WORLD_PARTICLES_GLOW_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("axelotol", "world_particles_glow"))
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.LIGHTNING)
                    .withSampler("Sampler0")
                    .build()
    );
    public static final Function<Identifier, RenderLayer> WORLD_PARTICLES_GLOW = texLayer("world_particles_glow", WORLD_PARTICLES_GLOW_PIPELINE, 131072);

    public static final RenderPipeline WORLD_PARTICLES_MODEL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("axelotol", "world_particles_model"))
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .withCull(false)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withSampler("Sampler0")
                    .build()
    );
    public static final Function<Identifier, RenderLayer> WORLD_PARTICLES_MODEL = texLayer("world_particles_model", WORLD_PARTICLES_MODEL_PIPELINE, 131072);

    public static final RenderPipeline ARMOR_GLOW_PIPELINE = registerArmorPipeline("pipeline/armor_glow", "core/armor_glow");
    public static final Function<Identifier, RenderLayer> ARMOR_GLOW = armorLayer("armor_glow", ARMOR_GLOW_PIPELINE);

    public static final RenderPipeline ARMOR_PLASMA_PIPELINE = registerArmorPipeline("pipeline/armor_plasma", "core/armor_plasma");
    public static final Function<Identifier, RenderLayer> ARMOR_PLASMA = armorLayer("armor_plasma", ARMOR_PLASMA_PIPELINE);

    public static final RenderPipeline ARMOR_SHIELD_PIPELINE = registerArmorPipeline("pipeline/armor_shield", "core/armor_shield");
    public static final Function<Identifier, RenderLayer> ARMOR_SHIELD = armorLayer("armor_shield", ARMOR_SHIELD_PIPELINE);

    public static final RenderPipeline ARMOR_HOLOGRAM_PIPELINE = registerArmorPipeline("pipeline/armor_hologram", "core/armor_hologram");
    public static final Function<Identifier, RenderLayer> ARMOR_HOLOGRAM = armorLayer("armor_hologram", ARMOR_HOLOGRAM_PIPELINE);

    public static final RenderPipeline ARMOR_CHROMA_PIPELINE = registerArmorPipeline("pipeline/armor_chroma", "core/armor_chroma");
    public static final Function<Identifier, RenderLayer> ARMOR_CHROMA = armorLayer("armor_chroma", ARMOR_CHROMA_PIPELINE);

    public static final RenderPipeline ARMOR_COSMOS_PIPELINE = registerArmorPipeline("pipeline/armor_cosmos", "core/armor_cosmos");
    public static final Function<Identifier, RenderLayer> ARMOR_COSMOS = armorLayer("armor_cosmos", ARMOR_COSMOS_PIPELINE);

    public static final RenderPipeline ARMOR_GLOW_PREVIEW_PIPELINE = registerArmorPipeline("pipeline/armor_glow_preview", "core/armor_glow", true);
    public static final Function<Identifier, RenderLayer> ARMOR_GLOW_PREVIEW = armorLayer("armor_glow_preview", ARMOR_GLOW_PREVIEW_PIPELINE);
    public static final RenderPipeline ARMOR_PLASMA_PREVIEW_PIPELINE = registerArmorPipeline("pipeline/armor_plasma_preview", "core/armor_plasma", true);
    public static final Function<Identifier, RenderLayer> ARMOR_PLASMA_PREVIEW = armorLayer("armor_plasma_preview", ARMOR_PLASMA_PREVIEW_PIPELINE);
    public static final RenderPipeline ARMOR_SHIELD_PREVIEW_PIPELINE = registerArmorPipeline("pipeline/armor_shield_preview", "core/armor_shield", true);
    public static final Function<Identifier, RenderLayer> ARMOR_SHIELD_PREVIEW = armorLayer("armor_shield_preview", ARMOR_SHIELD_PREVIEW_PIPELINE);
    public static final RenderPipeline ARMOR_HOLOGRAM_PREVIEW_PIPELINE = registerArmorPipeline("pipeline/armor_hologram_preview", "core/armor_hologram", true);
    public static final Function<Identifier, RenderLayer> ARMOR_HOLOGRAM_PREVIEW = armorLayer("armor_hologram_preview", ARMOR_HOLOGRAM_PREVIEW_PIPELINE);
    public static final RenderPipeline ARMOR_CHROMA_PREVIEW_PIPELINE = registerArmorPipeline("pipeline/armor_chroma_preview", "core/armor_chroma", true);
    public static final Function<Identifier, RenderLayer> ARMOR_CHROMA_PREVIEW = armorLayer("armor_chroma_preview", ARMOR_CHROMA_PREVIEW_PIPELINE);
    public static final RenderPipeline ARMOR_COSMOS_PREVIEW_PIPELINE = registerArmorPipeline("pipeline/armor_cosmos_preview", "core/armor_cosmos", true);
    public static final Function<Identifier, RenderLayer> ARMOR_COSMOS_PREVIEW = armorLayer("armor_cosmos_preview", ARMOR_COSMOS_PREVIEW_PIPELINE);

    private static RenderPipeline registerTexEsp(String location, boolean depthTest) {
        return RenderPipelines.register(
                RenderPipeline.builder(TRANSFORMS_AND_PROJECTION_SNIPPET)
                        .withLocation(location)
                        .withVertexShader("core/position_tex_color")
                        .withFragmentShader("core/position_tex_color")
                        .withSampler("Sampler0")
                        .withBlend(BlendFunction.LIGHTNING)
                        .withDepthTestFunction(depthTest ? DepthTestFunction.LEQUAL_DEPTH_TEST : DepthTestFunction.NO_DEPTH_TEST)
                        .withDepthWrite(false)
                        .withCull(false)
                        .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                        .build()
        );
    }

    private static Function<Identifier, RenderLayer> texLayer(String name, RenderPipeline pipeline, int bufferSize) {
        return Util.memoize(texture -> RenderLayer.of(name, RenderSetup.builder(pipeline)
                .texture("Sampler0", texture)
                .expectedBufferSize(bufferSize)
                .build()));
    }

    private static RenderPipeline registerArmorPipeline(String location, String fragmentShader) {
        return registerArmorPipeline(location, fragmentShader, false);
    }

    private static RenderPipeline registerArmorPipeline(String location, String fragmentShader, boolean preview) {
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                        .withLocation(Identifier.of("axelotol", location))
                        .withVertexShader(Identifier.of("axelotol", "core/armor_fx"))
                        .withFragmentShader(Identifier.of("axelotol", fragmentShader))
                        .withUniform("ArmorFx", UniformType.UNIFORM_BUFFER)
                        .withShaderDefine("ARMOR_MATERIAL")
                        .withShaderDefine("ALPHA_CUTOUT", 0.1f)
                        .withBlend(BlendFunction.TRANSLUCENT)
                        .withDepthWrite(true)
                        .withCull(false);
        if (preview) builder.withShaderDefine("ARMOR_PREVIEW").withUniform("ArmorPreview", UniformType.UNIFORM_BUFFER);
        return RenderPipelines.register(builder.build());
    }

    private static Function<Identifier, RenderLayer> armorLayer(String name, RenderPipeline pipeline) {
        return Util.memoize(texture -> RenderLayer.of(name, RenderSetup.builder(pipeline)
                .texture("Sampler0", texture)
                .useLightmap()
                .layeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                .outlineMode(RenderSetup.OutlineMode.AFFECTS_OUTLINE)
                .translucent()
                .expectedBufferSize(4096)
                .build()));
    }
}
