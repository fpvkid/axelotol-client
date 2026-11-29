package axelotol.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.FishingBobberEntity;
import axelotol.events.api.EventManager;
import axelotol.events.impl.PushEvent;
import axelotol.modules.impl.player.NoPush;
import axelotol.util.IMinecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FishingBobberEntity.class)
public abstract class FishingBobberEntityMixin implements IMinecraft {
    @Inject(method = "pullHookedEntity", at = @At("HEAD"), cancellable = true)
    private void pull(Entity entity, CallbackInfo ci) {
        if (entity != mc.player || !NoPush.isEnabled()) return;
        PushEvent event = new PushEvent(PushEvent.Type.FISHING_ROD);
        EventManager.callEvent(event);
        if (event.isCancelled()) ci.cancel();
    }
}
