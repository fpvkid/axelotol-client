package axelotol.mixin;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import axelotol.modules.impl.movement.NoWeb;
import axelotol.util.IMinecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class NoWebNetworkMixin implements IMinecraft {
    @Inject(method = "onPlayerPositionLook", at = @At("HEAD"))
    private void correction(PlayerPositionLookS2CPacket packet, CallbackInfo ci) {
        var web = NoWeb.getInstance();
        if (mc.isOnThread() && web != null && web.isState()) web.correction();
    }

    @Inject(method = "onBlockUpdate", at = @At("HEAD"))
    private void block(BlockUpdateS2CPacket packet, CallbackInfo ci) {
        NoWeb web = NoWeb.getInstance();
        if (web != null && web.isState()) web.block(packet.getPos(), packet.getState(), (ClientPlayNetworkHandler) (Object) this);
    }

    @Inject(method = "onChunkDeltaUpdate", at = @At("HEAD"))
    private void blocks(ChunkDeltaUpdateS2CPacket packet, CallbackInfo ci) {
        NoWeb web = NoWeb.getInstance();
        if (web != null && web.isState()) packet.visitUpdates((pos, state) -> web.block(pos, state, (ClientPlayNetworkHandler) (Object) this));
    }
}
