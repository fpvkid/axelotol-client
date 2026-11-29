package axelotol.mixin;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.render.opt.CullEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityRenderManager.class)
public class BlockEntityRenderManagerMixin {
    @Shadow private Vec3d cameraPos;

    @Inject(method = "getRenderState", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity, S extends BlockEntityRenderState> void cullBlockEntity(
            E blockEntity, float tickProgress, ModelCommandRenderer.CrumblingOverlayCommand crumbling,
            CallbackInfoReturnable<S> cir) {
        if (cameraPos != null && CullEngine.shouldCullBlockEntity(blockEntity, cameraPos.x, cameraPos.y, cameraPos.z)) {
            cir.setReturnValue(null);
        }
    }
}
