package axelotol.mixin;

import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogModifier;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @Shadow @Final private static List<FogModifier> FOG_MODIFIERS;

    @Inject(method = "getFogColor", at = @At("HEAD"), cancellable = true)
    private void axelotol$fixFogCrash(Camera camera, float tickProgress, ClientWorld world, int viewDistance, float skyDarkness, CallbackInfoReturnable<Vector4f> cir) {
        if (world == null || camera == null) {
            cir.setReturnValue(new Vector4f(0.0f, 0.0f, 0.0f, 1.0f));
            return;
        }

        CameraSubmersionType type = camera.getSubmersionType();
        if (type == null || type == CameraSubmersionType.NONE) {
            type = CameraSubmersionType.ATMOSPHERIC;
        }

        Entity entity = camera.getFocusedEntity();
        boolean found = false;

        for (FogModifier modifier : FOG_MODIFIERS) {
            if (modifier.shouldApply(type, entity) && modifier.isColorSource()) {
                found = true;
                break;
            }
        }

        if (!found) {
            cir.setReturnValue(new Vector4f(0.0f, 0.0f, 0.0f, 1.0f));
        }
    }
}
