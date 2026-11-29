package axelotol.util.render.shader;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.client.gl.ShaderSourceGetter;
import net.minecraft.util.Identifier;
import net.vulkanmod.interfaces.shader.ExtendedRenderPipeline;
import net.vulkanmod.render.engine.VkGpuDevice;

public final class VulkanShaders {
    private static final Pattern IMPORT = Pattern.compile("#(?:moj_import|include)\\s*[<\"]([^>\"]+)[>\"]");

    private VulkanShaders() {}

    public static boolean owns(RenderPipeline pipeline) {
        return pipeline.getLocation().getNamespace().equals("axelotol");
    }

    public static void compile(RenderPipeline pipeline, ShaderSourceGetter getter) {
        if (ExtendedRenderPipeline.of(pipeline).getPipeline() != null) return;
        ((VkGpuDevice) RenderSystem.getDevice()).precompilePipeline(pipeline, (id, type) -> source(id, type, getter));
    }

    static String source(Identifier id, ShaderType type, ShaderSourceGetter getter) {
        String text = expand(getter == null ? load(id, type) : getter.get(id, type), new HashSet<>());
        return "#version 450\n" + text.replaceAll("(?m)^\\s*#version[^\\r\\n]*", "");
    }

    public static void release(RenderPipeline pipeline) {
        var extended = ExtendedRenderPipeline.of(pipeline);
        if (extended.getPipeline() != null) extended.getPipeline().scheduleCleanUp();
        extended.setPipeline(null);
        extended.setProgram(null);
    }

    private static String load(Identifier id, ShaderType type) {
        Identifier path = type.idConverter().toResourcePath(id);
        return read("assets/" + path.getNamespace() + "/" + path.getPath());
    }

    private static String expand(String source, Set<String> included) {
        if (source == null) throw new IllegalArgumentException("Missing Vulkan shader source");
        return IMPORT.matcher(source).replaceAll(match -> {
            Identifier id = Identifier.of(match.group(1));
            String path = "assets/" + id.getNamespace() + "/shaders/include/" + id.getPath();
            return java.util.regex.Matcher.quoteReplacement(included.add(path) ? expand(read(path), included) : "");
        });
    }

    private static String read(String path) {
        try (InputStream input = VulkanShaders.class.getClassLoader().getResourceAsStream(path)) {
            if (input == null) throw new IllegalArgumentException("Missing Vulkan shader: " + path);
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read shader: " + path, failure);
        }
    }
}
