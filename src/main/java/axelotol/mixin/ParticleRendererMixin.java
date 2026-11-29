package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ParticleRenderer.class)
public class ParticleRendererMixin {

    @WrapOperation(
            method = "tickParticle",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/Particle;tick()V")
    )
    private void safeTickParticle(Particle instance, Operation<Void> original) {
        if (instance == null) return;
        try {
            original.call(instance);
        } catch (Throwable t) {
        }
    }
}
