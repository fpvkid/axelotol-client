package axelotol.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.util.math.Direction;
import axelotol.modules.impl.render.opt.OptConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LeavesBlock.class)
public class LeavesBlockMixin {
    @Inject(method = "isSideInvisible", at = @At("HEAD"), cancellable = true)
    private void cullInnerLeafFace(BlockState state, BlockState stateFrom, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (OptConfig.smartLeaves && stateFrom.getBlock() instanceof LeavesBlock) {
            cir.setReturnValue(true);
        }
    }
}
