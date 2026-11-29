package axelotol.mixin;

import net.minecraft.client.texture.SpriteAtlasTexture;
import axelotol.modules.impl.render.opt.OptConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpriteAtlasTexture.class)
public class SpriteAtlasTextureMixin {
    @Unique private int axelotol$atlasTick;

    @Inject(method = "tickAnimatedSprites", at = @At("HEAD"), cancellable = true)
    private void throttleAtlasAnimations(CallbackInfo ci) {
        if (!OptConfig.tickThrottle) return;
        int div = OptConfig.atlasTickDiv;
        if (div <= 0 || (++axelotol$atlasTick % div) != 0) {
            ci.cancel();
        }
    }
}
