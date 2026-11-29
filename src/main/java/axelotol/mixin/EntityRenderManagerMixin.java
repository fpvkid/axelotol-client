package axelotol.mixin;

import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import axelotol.modules.impl.cosmetics.CosmeticBounds;
import axelotol.modules.impl.render.opt.CullEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderManager.class)
public class EntityRenderManagerMixin {
    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private <E extends Entity> void renderCosmetics(E entity, Frustum frustum, double cameraX, double cameraY, double cameraZ,
                                                   CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() || !(entity instanceof PlayerEntity player) || !entity.shouldRender(cameraX, cameraY, cameraZ)) return;
        Box bounds = CosmeticBounds.of(player);
        if (bounds != null && frustum.isVisible(bounds)) result.setReturnValue(true);
    }

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void onShouldRender(E entity, Frustum frustum, double x, double y, double z,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (CullEngine.shouldCullEntity(entity, x, y, z)) {
            cir.setReturnValue(false);
        }
    }
}
