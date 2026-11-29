package axelotol.mixin;

import net.minecraft.client.sound.AbstractSoundInstance;
import axelotol.modules.impl.render.NoRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractSoundInstance.class)
public abstract class AbstractSoundInstanceMixin {

    @Inject(method = "getVolume", at = @At("RETURN"), cancellable = true)
    private void axelotol$quietSounds(CallbackInfoReturnable<Float> cir) {
        float scale = NoRender.soundScale(((AbstractSoundInstance) (Object) this).getId());
        if (scale < 1f) cir.setReturnValue(cir.getReturnValueF() * scale);
    }
}
