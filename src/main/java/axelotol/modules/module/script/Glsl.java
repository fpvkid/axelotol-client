package axelotol.modules.module.script;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import axelotol.util.render.pipeline.UboRing;
import axelotol.util.render.shader.Scissor;
import org.lwjgl.system.MemoryUtil;

public final class Glsl {
    private static final String VERTEX = """
            in vec2 aPos;
            out vec2 vUv;
            uniform vec2 uResolution;
            uniform vec4 uRect;
            void main() {
                vec2 px = uRect.xy + aPos * uRect.zw;
                gl_Position = vec4((px.x / uResolution.x) * 2.0 - 1.0, 1.0 - (px.y / uResolution.y) * 2.0, 0.0, 1.0);
                vUv = aPos;
            }
            """;
    private static final Pattern INPUT = Pattern.compile("(?:layout\\s*\\([^)]*\\)\\s*)?\\bin\\s+(vec[234])\\s+(\\w+)\\s*;");
    private static int sequence;
    private final Map<String, Object> uniforms = new HashMap<>();
    private RenderPipeline pipeline;
    private ShaderUniforms layout;
    private UboRing ring;
    private ByteBuffer data;
    private NativeImageBackedTexture noise;
    private String error;

    public static Glsl compile(String fragment, String vertex) {
        Glsl shader = new Glsl();
        try {
            shader.layout = new ShaderUniforms();
            String vertexBody = shader.layout.collect(vertex == null || vertex.isBlank() ? VERTEX : vertex);
            String fragmentBody = shader.layout.collect(fragment);
            String vertexSource = shader.layout.source(vertices(vertexBody));
            String fragmentSource = shader.layout.source(fragmentBody);
            Identifier id = Identifier.of("axelotol", "script/shader_" + sequence++);
            var builder = RenderPipeline.builder().withLocation(id).withVertexShader(id).withFragmentShader(id)
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("ScriptData", UniformType.UNIFORM_BUFFER).withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false);
            if (shader.layout.noise()) builder.withSampler("uNoise");
            RenderPipeline pipeline = builder.build();
            RenderSystem.getDevice().precompilePipeline(pipeline,
                    (location, type) -> type == ShaderType.VERTEX ? vertexSource : fragmentSource);
            shader.data = MemoryUtil.memCalloc(shader.layout.size());
            shader.ring = new UboRing(id.toString(), shader.layout.size());
            if (shader.layout.noise()) shader.noise = noise();
            shader.pipeline = pipeline;
        } catch (Exception failed) {
            shader.error = failed.getMessage();
            shader.delete();
        }
        return shader;
    }

    static String vertices(String source) {
        var input = INPUT.matcher(source);
        if (!input.find()) return source;
        String type = input.group(1);
        String name = input.group(2);
        String value = "axelotolCorners[gl_VertexID]";
        if (type.equals("vec3")) value = "vec3(" + value + ", 0.0)";
        if (type.equals("vec4")) value = "vec4(" + value + ", 0.0, 1.0)";
        String replacement = "const vec2 axelotolCorners[6] = vec2[](vec2(0,0), vec2(1,0), vec2(1,1), vec2(0,0), vec2(1,1), vec2(0,1));\n"
                + "#define " + name + " " + value + "\n";
        return source.substring(0, input.start()) + replacement + source.substring(input.end());
    }

    public String error() {
        return error;
    }

    public boolean ok() {
        return pipeline != null;
    }

    public void set(String name, Object value) {
        uniforms.put(name, value);
    }

    public void draw(float x, float y, float width, float height, float screenWidth, float screenHeight,
                     float time, float mouseX, float mouseY) {
        draw(x, y, width, height, screenWidth, screenHeight, time, mouseX, mouseY, 0f);
    }

    public void draw(float x, float y, float width, float height, float screenWidth, float screenHeight,
                     float time, float mouseX, float mouseY, float radius) {
        if (pipeline == null) return;
        layout.vector(data, "uResolution", screenWidth, screenHeight);
        layout.rect(data, x, y, width, height);
        layout.scalar(data, "uTime", time);
        layout.vector(data, "uMouse", mouseX, mouseY);
        layout.scalar(data, "uRadius", radius);
        uniforms.forEach((name, value) -> layout.write(data, name, value));
        var upload = ring.write(data);
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        try (RenderPass pass = encoder.createRenderPass(() -> "axelotol:script",
                MinecraftClient.getInstance().getFramebuffer().getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            Scissor.apply(pass);
            pass.setUniform("ScriptData", upload);
            if (noise != null) pass.bindTexture("uNoise", noise.getGlTextureView(), RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR));
            pass.draw(0, 6);
        }
    }

    public void delete() {
        if (pipeline != null) axelotol.util.render.shader.VulkanShaders.release(pipeline);
        pipeline = null;
        if (ring != null) ring.close();
        if (noise != null) noise.close();
        if (data != null) MemoryUtil.memFree(data);
        ring = null;
        noise = null;
        data = null;
        uniforms.clear();
    }

    private static NativeImageBackedTexture noise() {
        NativeImage image = new NativeImage(64, 64, false);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int row = 0; row < 64; row++) {
            for (int column = 0; column < 64; column++) image.setColorArgb(column, row, random.nextInt());
        }
        return new NativeImageBackedTexture(() -> "axelotol:script_noise", image);
    }
}
