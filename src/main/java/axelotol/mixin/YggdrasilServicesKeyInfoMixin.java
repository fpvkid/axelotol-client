package axelotol.mixin;

import com.mojang.authlib.properties.Property;
import com.mojang.authlib.yggdrasil.YggdrasilServicesKeyInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = YggdrasilServicesKeyInfo.class, remap = false)
public class YggdrasilServicesKeyInfoMixin {

    @Inject(method = "validateProperty", at = @At("HEAD"), cancellable = true)
    private void skipEmptySignature(Property property, CallbackInfoReturnable<Boolean> cir) {
        String sig = property.signature();
        if (sig == null || sig.isEmpty()) {
            cir.setReturnValue(true);
        }
    }
}
