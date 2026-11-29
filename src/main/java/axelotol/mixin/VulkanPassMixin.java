package axelotol.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.vulkanmod.render.engine.VkRenderPass;
import axelotol.util.render.shader.VulkanShaders;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = VkRenderPass.class, remap = false)
public class VulkanPassMixin {
    @Inject(method = "setPipeline", at = @At("TAIL"))
    private void crystal(RenderPipeline pipeline, CallbackInfo callback) {
        if (pipeline.getLocation().getNamespace().equals("axelotol")
                && pipeline.getLocation().getPath().equals("pipeline/crystal_fx")) {
            ((VkRenderPass) (Object) this).setUniform("CrystalFx", axelotol.util.render.shader.CrystalFx.uniform());
        }
    }

    @Inject(method = "setPipeline", at = @At("TAIL"))
    private void armor(RenderPipeline pipeline, CallbackInfo callback) {
        if (!pipeline.getLocation().getNamespace().equals("axelotol")
                || !pipeline.getLocation().getPath().startsWith("pipeline/armor_")) return;
        var module = axelotol.modules.impl.render.ArmorShader.getInstance();
        if (module != null) ((VkRenderPass) (Object) this).setUniform("ArmorFx", module.uniform());
        if (pipeline.getLocation().getPath().endsWith("_preview")) {
            ((VkRenderPass) (Object) this).setUniform("ArmorPreview", axelotol.util.render.shader.ArmorFx.previewUniform());
        }
    }

    @Inject(method = "setPipeline", at = @At("HEAD"))
    private void compile(RenderPipeline pipeline, CallbackInfo callback) {
        if (VulkanShaders.owns(pipeline)) VulkanShaders.compile(pipeline, null);
    }
}
