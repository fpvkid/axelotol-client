package axelotol.mixin;

import net.vulkanmod.vulkan.VRenderSystem;
import net.vulkanmod.vulkan.shader.PipelineState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PipelineState.class, remap = false)
public class VulkanPipelineStateMixin {
    @Inject(method = "getDepthState", at = @At("HEAD"), cancellable = true)
    private static void depth(CallbackInfoReturnable<Integer> cir) {
        if (!VRenderSystem.depthTest) cir.setReturnValue(0);
    }

    @Inject(method = "getBlendState", at = @At("HEAD"), cancellable = true)
    private static void blend(CallbackInfoReturnable<Integer> cir) {
        if (!PipelineState.blendInfo.enabled) cir.setReturnValue(0);
    }

    @Inject(method = "getLogicOpState", at = @At("HEAD"), cancellable = true)
    private static void logic(CallbackInfoReturnable<Integer> cir) {
        if (!VRenderSystem.logicOp) cir.setReturnValue(0);
    }
}
