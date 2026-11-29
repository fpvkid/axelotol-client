package axelotol.mixin;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.util.IMinecraft;
import axelotol.events.api.EventManager;
import axelotol.events.impl.EntitySpawnEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.impl.render.Ambience;
import axelotol.modules.impl.render.opt.OptConfig;
import axelotol.util.string.PlayerInteractionHelper;

@Mixin(ClientWorld.class)
public class ClientWorldMixin implements IMinecraft {

    @Shadow
    @Final
    private ClientWorld.Properties clientWorldProperties;

    @Unique
    private int axelotol$ambientTick;

    @Inject(method = "doRandomBlockDisplayTicks", at = @At("HEAD"), cancellable = true)
    private void throttleAmbientDisplayTicks(int centerX, int centerY, int centerZ, CallbackInfo ci) {
        if (!OptConfig.tickThrottle) return;
        int div = OptConfig.ambientTickDiv;
        if (div <= 0 || (++axelotol$ambientTick % div) != 0) {
            ci.cancel();
        }
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    public void initHook(CallbackInfo info) {
        EventManager.callEvent(new WorldLoadEvent());
    }

    @Inject(method = "addEntity", at = @At("HEAD"), cancellable = true)
    public void addEntityHook(Entity entity, CallbackInfo ci) {
        if (PlayerInteractionHelper.nullCheck()) return;
        EntitySpawnEvent event = new EntitySpawnEvent(entity);
        EventManager.callEvent(event);
        if (event.isCancelled()) ci.cancel();
    }

    @Inject(method = "tickTime", at = @At("RETURN"))
    private void onTickTime(CallbackInfo ci) {
        Ambience ambience = Ambience.getInstance();
        if (ambience != null && ambience.isState()) {
            ClientWorld world = (ClientWorld) (Object) this;
            if (ambience.overridesWeather()) {
                world.setRainGradient(ambience.getRainGradient());
                world.setThunderGradient(ambience.getThunderGradient());
            }
            if (ambience.overridesTime()) {
                this.clientWorldProperties.setTimeOfDay(ambience.getCustomTime());
            }
        }
    }
}
