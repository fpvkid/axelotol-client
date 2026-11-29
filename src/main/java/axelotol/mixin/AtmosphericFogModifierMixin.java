package axelotol.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.AtmosphericFogModifier;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import axelotol.modules.impl.render.Ambience;

@Mixin(AtmosphericFogModifier.class)
public class AtmosphericFogModifierMixin {

    @Inject(method = "getFogColor", at = @At("RETURN"), cancellable = true)
    private void axelotol$overrideFogColor(ClientWorld world, Camera camera, int skyColor,
                                         float tickDelta, CallbackInfoReturnable<Integer> cir) {
        Ambience ambience = Ambience.getInstance();
        if (ambience == null || !ambience.overridesFog()) return;

        int custom = ambience.getFogColor();
        int vanilla = cir.getReturnValueI();
        float strength = ambience.getFogStrength();

        int r = lerp((vanilla >> 16) & 0xFF, (custom >> 16) & 0xFF, strength);
        int g = lerp((vanilla >> 8) & 0xFF, (custom >> 8) & 0xFF, strength);
        int b = lerp(vanilla & 0xFF, custom & 0xFF, strength);

        cir.setReturnValue((0xFF << 24) | (r << 16) | (g << 8) | b);
    }

    @Inject(method = "applyStartEndModifier", at = @At("RETURN"))
    private void axelotol$applyCustomRange(FogData data, Camera camera, ClientWorld world,
                                         float viewDistance, RenderTickCounter tickCounter, CallbackInfo ci) {
        Ambience ambience = Ambience.getInstance();
        if (ambience == null || !ambience.overridesFog()) return;

        float start = ambience.getFogStart();
        float end = ambience.getFogEnd();
        float strength = ambience.getFogStrength();

        data.environmentalStart = lerpF(data.environmentalStart, start, strength);
        data.environmentalEnd = lerpF(data.environmentalEnd, end, strength);
        data.renderDistanceStart = lerpF(data.renderDistanceStart, start, strength);
        data.renderDistanceEnd = lerpF(data.renderDistanceEnd, end, strength);
        data.skyEnd = lerpF(data.skyEnd, end, strength);
        data.cloudEnd = lerpF(data.cloudEnd, end, strength);
    }

    private static int lerp(int from, int to, float amount) {
        return Math.round(from + (to - from) * amount);
    }

    private static float lerpF(float from, float to, float amount) {
        return from + (to - from) * amount;
    }
}
