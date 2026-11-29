package axelotol.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.BlockDustParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleGroup;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.render.Optimizer;
import axelotol.modules.impl.render.opt.ParticleBudget;
import axelotol.util.crash.AntiCrashGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleManager.class)
public class ParticleManagerMixin {

    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"), cancellable = true)
    private void onAddParticleEffect(ParticleEffect parameters, double x, double y, double z,
                                     double velocityX, double velocityY, double velocityZ,
                                     CallbackInfoReturnable<Particle> cir) {
        if (parameters.getType() == ParticleTypes.EXPLOSION || parameters.getType() == ParticleTypes.EXPLOSION_EMITTER) {
            var crystal = axelotol.modules.impl.combat.AutoCrystal.getInstance();
            if (crystal != null && crystal.hideExplosion(x, y, z)) {
                cir.setReturnValue(null);
                return;
            }
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.world != null && mc.gameRenderer != null && mc.gameRenderer.getCamera() != null) {
            Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
            if (!ParticleBudget.allowSpawn(parameters.getType(), x, y, z, cam.x, cam.y, cam.z, mc.world.getTime())) {
                cir.setReturnValue(null);
                return;
            }
        } else if (Optimizer.removeDamage && parameters.getType() == ParticleTypes.BLOCK) {
            cir.setReturnValue(null);
            return;
        }
        if (!AntiCrashGuard.active() || !AntiCrashGuard.protects("Партиклы")) return;
        if (AntiCrashGuard.isInvalidDouble(x) || AntiCrashGuard.isInvalidDouble(y) || AntiCrashGuard.isInvalidDouble(z)
                || AntiCrashGuard.isInvalidDouble(velocityX) || AntiCrashGuard.isInvalidDouble(velocityY)
                || AntiCrashGuard.isInvalidDouble(velocityZ)) {
            cir.setReturnValue(null);
            return;
        }
        if (AntiCrashGuard.shouldBlockParticles(1)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
    private void onAddParticleInstance(Particle particle, CallbackInfo ci) {
        if (Optimizer.removeDamage && particle instanceof BlockDustParticle) {
            ci.cancel();
            return;
        }
        if (!AntiCrashGuard.active() || !AntiCrashGuard.protects("Партиклы")) return;
        if (AntiCrashGuard.shouldBlockParticles(1)) {
            ci.cancel();
        }
    }

    @Inject(method = "addTo", at = @At("HEAD"), cancellable = true)
    private void onAddToGroup(ParticleGroup group, int count, CallbackInfo ci) {
        if (!AntiCrashGuard.active() || !AntiCrashGuard.protects("Партиклы")) return;
        if (AntiCrashGuard.shouldBlockParticles(Math.max(1, count))) {
            ci.cancel();
        }
    }
}
