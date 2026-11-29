package axelotol.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import axelotol.modules.impl.render.NoRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public class AbstractClientPlayerEntityMixin {

    @Inject(method = "getFovMultiplier", at = @At("RETURN"), cancellable = true)
    private void axelotol$noFovZoom(CallbackInfoReturnable<Float> cir) {
        if (NoRender.on("Зум эффектов")) {
            cir.setReturnValue(1.0f);
        }
    }
}
