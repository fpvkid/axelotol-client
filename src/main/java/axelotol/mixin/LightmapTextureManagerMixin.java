package axelotol.mixin;

import net.minecraft.client.render.LightmapTextureManager;
import axelotol.modules.impl.render.FullBright;
import axelotol.modules.impl.render.NoRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LightmapTextureManager.class)
public class LightmapTextureManagerMixin {
    @Shadow
    private boolean dirty;

    @Inject(method = "update", at = @At("HEAD"))
    private void onUpdate(float tickDelta, CallbackInfo ci) {
        if (axelotol.modules.impl.misc.Selfmedia.enabled()) this.dirty = true;
        FullBright fullBright = FullBright.getInstance();
        if (fullBright != null) {
            if (fullBright.checkAndResetNeedsUpdate() || (fullBright.isState() && fullBright.mode.isSelected("Динамический") && !fullBright.isTransitionComplete())) {
                this.dirty = true;
            }
        }
    }

    private static final String PUT_FLOAT = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;";

    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 0), index = 0)
    private float brightenAmbient(float original) {
        return blend(original, 1.0F);
    }

    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 1), index = 0)
    private float brightenSky(float original) {
        return blend(original, 1.0F);
    }

    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 3), index = 0)
    private float applyNightVision(float original) {
        return blend(original, 1.0F);
    }

    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 4), index = 0)
    private float removeDarkness(float original) {
        return blend(original, 0.0F);
    }

    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 5), index = 0)
    private float removeSkyDarkness(float original) {
        return blend(original, 0.0F);
    }

    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = PUT_FLOAT, ordinal = 6), index = 0)
    private float brightenGamma(float original) {
        return blend(original, 1.0F);
    }

    @Inject(method = "getDarkness", at = @At("HEAD"), cancellable = true)
    private void removeDarknessEffect(CallbackInfoReturnable<Float> cir) {
        FullBright fullBright = FullBright.getInstance();
        boolean fullBrightEnabled = fullBright != null && fullBright.isState();
        boolean darknessDisabled = NoRender.on("Темнота");
        if (fullBrightEnabled || darknessDisabled) {
            cir.setReturnValue(0.0F);
        }
    }

    private float blend(float original, float target) {
        FullBright fullBright = FullBright.getInstance();
        if (fullBright == null || !fullBright.isState()) return original;
        float strength = fullBright.getStrength();
        return original + (target - original) * strength;
    }
}
