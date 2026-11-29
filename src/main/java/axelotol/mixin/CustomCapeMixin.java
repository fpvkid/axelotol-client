package axelotol.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import axelotol.modules.impl.render.Cape;

@Mixin(AbstractClientPlayerEntity.class)
public class CustomCapeMixin {

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void replaceCape(CallbackInfoReturnable<SkinTextures> cir) {
        AbstractClientPlayerEntity player = (AbstractClientPlayerEntity) (Object) this;

        if (!Cape.isCapeEnabled() || !Cape.shouldDisplay(player)) {
            return;
        }

        SkinTextures old = cir.getReturnValue();
        cir.setReturnValue(new SkinTextures(
                old.body(),
                Cape.asset(),
                old.elytra(),
                old.model(),
                old.secure()
        ));
    }
}
