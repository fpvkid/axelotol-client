package axelotol.mixin;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import axelotol.modules.impl.combat.Velocity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static axelotol.util.IMinecraft.mc;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class VelocityNetworkMixin {
    @Inject(method = "onEntityVelocityUpdate", at = @At("TAIL"))
    private void velocity(EntityVelocityUpdateS2CPacket packet, CallbackInfo ci) {
        Velocity module = Velocity.getInstance();
        if (module != null && mc.player != null && packet.getEntityId() == mc.player.getId()) module.accept(mc.player.getVelocity());
    }

    @Inject(method = "onExplosion", at = @At("TAIL"))
    private void explosion(ExplosionS2CPacket packet, CallbackInfo ci) {
        Velocity module = Velocity.getInstance();
        if (module != null && mc.player != null && packet.playerKnockback().isPresent()) module.accept(mc.player.getVelocity());
    }

    @Inject(method = "onPlayerPositionLook", at = @At("TAIL"))
    private void correction(PlayerPositionLookS2CPacket packet, CallbackInfo ci) {
        Velocity module = Velocity.getInstance();
        if (module != null) module.corrected();
    }
}
