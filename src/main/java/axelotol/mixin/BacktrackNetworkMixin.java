package axelotol.mixin;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.*;
import axelotol.modules.impl.combat.Backtrack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class BacktrackNetworkMixin {
    @Inject(method = "onEntity", at = @At("HEAD"), cancellable = true)
    private void backtrackMove(EntityS2CPacket packet, CallbackInfo ci) { delay(packet, ci); }

    @Inject(method = "onEntityPositionSync", at = @At("HEAD"), cancellable = true)
    private void backtrackSync(EntityPositionSyncS2CPacket packet, CallbackInfo ci) { delay(packet, ci); }

    @Inject(method = "onEntityPosition", at = @At("HEAD"), cancellable = true)
    private void backtrackPosition(EntityPositionS2CPacket packet, CallbackInfo ci) { delay(packet, ci); }

    @Inject(method = "onEntitySetHeadYaw", at = @At("HEAD"), cancellable = true)
    private void backtrackHead(EntitySetHeadYawS2CPacket packet, CallbackInfo ci) { delay(packet, ci); }

    @Inject(method = "onEntityVelocityUpdate", at = @At("HEAD"), cancellable = true)
    private void backtrackVelocity(EntityVelocityUpdateS2CPacket packet, CallbackInfo ci) { delay(packet, ci); }

    @Inject(method = "onEntitiesDestroy", at = @At("HEAD"))
    private void backtrackDestroy(EntitiesDestroyS2CPacket packet, CallbackInfo ci) { delay(packet, ci); }

    @Inject(method = "onPlayerPositionLook", at = @At("HEAD"))
    private void backtrackCorrection(PlayerPositionLookS2CPacket packet, CallbackInfo ci) { delay(packet, ci); }

    @Inject(method = "onGameJoin", at = @At("HEAD"))
    private void backtrackJoin(GameJoinS2CPacket packet, CallbackInfo ci) { delay(packet, ci); }

    @Inject(method = "onPlayerRespawn", at = @At("HEAD"))
    private void backtrackRespawn(PlayerRespawnS2CPacket packet, CallbackInfo ci) { delay(packet, ci); }

    @Unique
    private void delay(Packet<?> packet, CallbackInfo ci) {
        Backtrack backtrack = Backtrack.getInstance();
        if (backtrack != null && backtrack.receive(packet, (ClientPlayNetworkHandler) (Object) this)) ci.cancel();
    }
}
