package axelotol.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.modules.impl.render.Cape;
import axelotol.modules.impl.render.cape.RealisticCapeFeatureRenderer;

@Mixin(CapeFeatureRenderer.class)
public class CapeFeatureRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/PlayerEntityRenderState;FF)V", at = @At("HEAD"), cancellable = true)
    private void cancelVanillaCape(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!RealisticCapeFeatureRenderer.physics(state)) return;
        if (RealisticCapeFeatureRenderer.preview(state)) {
            ci.cancel();
            return;
        }
        if (client.world == null) return;
        Entity entity = client.world.getEntityById(state.id);
        if (entity != null && Cape.shouldDisplay(entity)) {
            ci.cancel();
        }
    }
}
