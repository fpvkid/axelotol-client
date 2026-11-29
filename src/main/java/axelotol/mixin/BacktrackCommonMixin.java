package axelotol.mixin;

import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.common.CommonPingS2CPacket;
import axelotol.modules.impl.combat.Backtrack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonNetworkHandler.class)
public abstract class BacktrackCommonMixin {
    @Inject(method = "onPing", at = @At("HEAD"), cancellable = true)
    private void backtrackPing(CommonPingS2CPacket packet, CallbackInfo ci) {
        if ((Object) this instanceof ClientPlayNetworkHandler handler) {
            Backtrack backtrack = Backtrack.getInstance();
            if (backtrack != null && backtrack.receive(packet, handler)) ci.cancel();
        }
    }
}
