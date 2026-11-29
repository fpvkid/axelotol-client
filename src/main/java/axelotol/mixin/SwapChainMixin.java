package axelotol.mixin;

import java.util.List;
import net.vulkanmod.vulkan.framebuffer.SwapChain;
import net.vulkanmod.vulkan.texture.VulkanImage;
import org.lwjgl.vulkan.KHRSwapchain;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = SwapChain.class, remap = false)
public class SwapChainMixin {
    @Shadow private List<VulkanImage> swapChainImages;

    @Redirect(method = "cleanUp()V", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/KHRSwapchain;vkDestroySwapchainKHR(Lorg/lwjgl/vulkan/VkDevice;JLorg/lwjgl/vulkan/VkAllocationCallbacks;)V"))
    private void close(VkDevice device, long chain, VkAllocationCallbacks callbacks) {
        for (VulkanImage image : swapChainImages) VK10.vkDestroyImageView(device, image.getImageView(), null);
        swapChainImages.clear();
        KHRSwapchain.vkDestroySwapchainKHR(device, chain, callbacks);
    }
}
