package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import axelotol.util.crash.AntiCrashGuard;

@Mixin(targets = "net.minecraft.client.particle.FireworksSparkParticle$FireworkParticle")
public class FireworksSparkParticleMixin {

    @WrapOperation(
            method = "addExplosionParticle",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleManager;addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;")
    )
    private Particle safeAddExplosionParticle(ParticleManager instance, ParticleEffect parameters, double x, double y, double z, double velocityX, double velocityY, double velocityZ, Operation<Particle> original) {
        if (AntiCrashGuard.active() && AntiCrashGuard.protects("Партиклы") && AntiCrashGuard.shouldBlockParticles(1)) {
            return null;
        }
        try {
            return original.call(instance, parameters, x, y, z, velocityX, velocityY, velocityZ);
        } catch (Throwable t) {
            return null;
        }
    }
}
