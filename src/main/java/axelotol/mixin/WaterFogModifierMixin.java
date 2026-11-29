package axelotol.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.render.fog.WaterFogModifier;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.modules.impl.render.NoRender;

@Mixin(WaterFogModifier.class)
public class WaterFogModifierMixin {

    @Inject(method = "applyStartEndModifier", at = @At("RETURN"))
    private void axelotol$waterRange(FogData data, Camera camera, ClientWorld world,
                                   float viewDistance, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (NoRender.on("Туман в воде")) {
            float distance = Math.max(viewDistance, 32f);
            data.environmentalStart = distance * 4f;
            data.environmentalEnd = distance * 4f + 16f;
            data.skyEnd = data.environmentalEnd;
            data.cloudEnd = data.environmentalEnd;
        }
    }
}
