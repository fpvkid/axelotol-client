package axelotol.mixin;

import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import axelotol.modules.impl.render.Esp;
import axelotol.modules.impl.render.opt.CullEngine;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin<T extends Entity, S extends EntityRenderState> {
    @Inject(method = "updateShadow(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/render/entity/state/EntityRenderState;)V",
            at = @At("HEAD"), cancellable = true)
    private void skipDistantShadow(T entity, S state, CallbackInfo ci) {
        if (CullEngine.shouldSkipShadow(entity, state.squaredDistanceToCamera)) {
            state.shadowPieces.clear();
            ci.cancel();
        }
    }

    @Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
    private void hookNametag(T entity, CallbackInfoReturnable<Text> cir) {
        Esp esp = Esp.getInstance();
        if (esp != null && esp.hidesLabel(entity)) {
            cir.setReturnValue(null);
            return;
        }
        if (axelotol.modules.impl.misc.NameProtect.isEnabled() && entity instanceof net.minecraft.entity.player.PlayerEntity player) {
            net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
            boolean isSelf = mc.player != null && (player == mc.player || player.getUuid().equals(mc.player.getUuid()));
            boolean isFriend = axelotol.util.repository.friend.FriendUtils.isFriend(player);
            if (isSelf || (isFriend && axelotol.modules.impl.misc.NameProtect.protectsFriends())) {
                cir.setReturnValue(Text.literal(axelotol.modules.impl.misc.NameProtect.getProtectedName()));
            }
        }
    }
}
