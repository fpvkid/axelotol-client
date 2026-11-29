package axelotol.mixin;

import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class ItemRestMixin {
    private static final int FULL = 20;

    @Shadow
    private int itemAge;

    @Shadow
    private int pickupDelay;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void rest(CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (self.getStack().isEmpty() || !self.getEntityWorld().isClient()) return;
        if (pickupDelay > 0 && pickupDelay != 32767) return;
        if (!self.isOnGround() || self.isTouchingWater() || self.isInLava()) return;
        Vec3d velocity = self.getVelocity();
        if (velocity.horizontalLengthSquared() > 1.0E-5 || Math.abs(velocity.y) > 1.0E-4) return;
        if ((self.getEntityWorld().getTime() + self.getId()) % FULL == 0) return;
        if (itemAge != -32768) itemAge++;
        ci.cancel();
    }
}
