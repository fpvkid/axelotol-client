package axelotol.mixin;

import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.particle.BillboardParticleSubmittable;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.render.opt.ParticleBudget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BillboardParticle.class)
public abstract class BillboardParticleMixin extends Particle {
    protected BillboardParticleMixin(ClientWorld world, double x, double y, double z) {
        super(world, x, y, z);
    }

    @Inject(method = "render(Lnet/minecraft/client/particle/BillboardParticleSubmittable;Lnet/minecraft/client/render/Camera;F)V",
            at = @At("HEAD"), cancellable = true)
    private void cullFarParticle(BillboardParticleSubmittable submittable, Camera camera, float tickProgress, CallbackInfo ci) {
        Vec3d cam = camera.getCameraPos();
        if (!ParticleBudget.allowRender(this.x, this.y, this.z, cam.x, cam.y, cam.z)) {
            ci.cancel();
        }
    }
}
