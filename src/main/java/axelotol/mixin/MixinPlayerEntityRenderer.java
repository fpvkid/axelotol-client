package axelotol.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.modules.impl.misc.NameProtect;
import axelotol.modules.impl.render.Esp;
import axelotol.util.repository.friend.FriendUtils;
import axelotol.modules.impl.render.cape.RealisticCapeFeatureRenderer;
import axelotol.modules.impl.render.chinahat.ChinaHatFeatureRenderer;

@Mixin(PlayerEntityRenderer.class)
public class MixinPlayerEntityRenderer {

    @SuppressWarnings("unchecked")
    @Inject(method = "<init>", at = @At("TAIL"))
    private void onInit(EntityRendererFactory.Context ctx, boolean slim, CallbackInfo ci) {
        PlayerEntityRenderer renderer = (PlayerEntityRenderer) (Object) this;
        renderer.addFeature(new ChinaHatFeatureRenderer(renderer));
        renderer.addFeature(new RealisticCapeFeatureRenderer(renderer));
        renderer.addFeature(new axelotol.modules.impl.cosmetics.AccessoryFeatureRenderer(renderer));
        renderer.addFeature(new axelotol.modules.impl.cosmetics.ModelFeatureRenderer(renderer));
    }

    @Inject(method = "setupTransforms(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;FF)V", at = @At("TAIL"))
    private void onSetupTransforms(PlayerEntityRenderState state, MatrixStack matrices, float animationProgress, float bodyYaw, CallbackInfo ci) {
        axelotol.modules.impl.render.Spijner spijner = axelotol.modules.impl.render.Spijner.getInstance();
        if (spijner != null && spijner.isState()) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player != null && state.id == mc.player.getId()) {
                if (spijner.f5Only.isValue() && mc.options.getPerspective().isFirstPerson()) return;
                if (!spijner.inGui.isValue() && mc.currentScreen != null) return;
                spijner.applyTransform(matrices);
            }
        }
    }

    @Inject(method = "renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V", at = @At("HEAD"), cancellable = true)
    private void hideBelownameScore(PlayerEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraRenderState, CallbackInfo ci) {
        axelotol.modules.impl.render.KillEffect killEffect = axelotol.modules.impl.render.KillEffect.getInstance();
        if (killEffect != null && killEffect.shouldHide(state.id)) {
            ci.cancel();
            return;
        }
        Esp esp = Esp.getInstance();
        var world = MinecraftClient.getInstance().world;
        if (esp != null && world != null && esp.hidesLabel(world.getEntityById(state.id))) ci.cancel();
    }

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V", at = @At("TAIL"))
    private void onUpdateRenderState(PlayerLikeEntity player, PlayerEntityRenderState state, float tickDelta, CallbackInfo ci) {
        axelotol.util.render.PreviewHook.unstage(state);
        Esp esp = Esp.getInstance();
        if (esp != null && esp.hidesLabel(player)) {
            state.playerName = null;
            state.displayName = null;
            return;
        }
        if (NameProtect.isEnabled()) {
            MinecraftClient mc = MinecraftClient.getInstance();
            boolean isSelf = mc.player != null && (player == mc.player || player.getUuid().equals(mc.player.getUuid()));
            boolean isFriend = FriendUtils.isFriend(player);
            if (isSelf || (isFriend && NameProtect.protectsFriends())) {
                state.displayName = Text.literal(NameProtect.getProtectedName());
                state.playerName = Text.literal(NameProtect.getProtectedName());
            } else {
                if (state.displayName != null) {
                    String orig = state.displayName.getString();
                    String rep = NameProtect.replace(orig);
                    if (!rep.equals(orig)) state.displayName = Text.literal(rep);
                }
                if (state.playerName != null) {
                    String pStr = state.playerName.getString();
                    String pRep = NameProtect.replace(pStr);
                    if (!pRep.equals(pStr)) state.playerName = Text.literal(pRep);
                }
            }
        }
    }
}
