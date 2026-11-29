package axelotol.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.vulkanmod.render.chunk.build.RenderRegion;
import axelotol.modules.impl.render.Optimizer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RenderRegion.class, remap = false)
public class VulkanRenderRegionMixin {
    @Inject(method = "defaultBlockState", at = @At("RETURN"), cancellable = true)
    private void stripVegetation(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        if (!Optimizer.removeVegetation) return;
        BlockState state = cir.getReturnValue();
        if (state != null && Optimizer.isVegetation(state)) {
            cir.setReturnValue(state.getFluidState().isEmpty() ? Blocks.AIR.getDefaultState() : state.getFluidState().getBlockState());
        }
    }
}
