package axelotol.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.InactivityFpsLimiter;
import net.minecraft.util.Util;
import axelotol.modules.impl.render.opt.OptConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InactivityFpsLimiter.class)
public abstract class InactivityFpsLimiterMixin {

    @Shadow private MinecraftClient client;
    @Shadow private int maxFps;
    @Shadow private long lastInputTime;

    @Shadow public abstract InactivityFpsLimiter.LimitReason getLimitReason();

    @Inject(method = "<init>", at = @At("RETURN"))
    private void axelotol$seedInput(GameOptions options, MinecraftClient client, CallbackInfo ci) {
        this.lastInputTime = Util.getMeasuringTimeMs();
    }

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void axelotol$uncapMenu(CallbackInfoReturnable<Integer> cir) {
        if (this.client != null && axelotol.util.media.SelfmediaRenderer.isActiveWindow()
                && !this.client.getWindow().isMinimized()) {
            this.lastInputTime = Util.getMeasuringTimeMs();
            cir.setReturnValue(this.maxFps);
            return;
        }
        if (OptConfig.bgFpsCap && this.client != null && !this.client.isWindowFocused()) {
            cir.setReturnValue(15);
            return;
        }
        if (getLimitReason() == InactivityFpsLimiter.LimitReason.OUT_OF_LEVEL_MENU) {
            cir.setReturnValue(this.maxFps);
        }
    }
}
