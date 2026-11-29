package axelotol.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import axelotol.util.IMinecraft;
import axelotol.events.api.EventManager;
import axelotol.events.impl.BoundingBoxControlEvent;
import axelotol.events.impl.PlayerVelocityStrafeEvent;
import axelotol.modules.impl.combat.HitBox;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;

@Mixin(Entity.class)
public abstract class EntityMixin implements IMinecraft {

    @ModifyVariable(method = "slowMovement", at = @At("HEAD"), argsOnly = true)
    private Vec3d noWeb(Vec3d speed, net.minecraft.block.BlockState state, Vec3d original) {
        if ((Object) this != mc.player || !state.isOf(net.minecraft.block.Blocks.COBWEB)) return speed;
        var web = axelotol.modules.impl.movement.NoWeb.getInstance();
        return web != null && web.ignoresWeb() ? Vec3d.ZERO : speed;
    }

    @Shadow private Box boundingBox;
    @Shadow public float yaw;
    @Unique
    private boolean client$local;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void onInit(EntityType<?> type, World world, CallbackInfo ci) {
        client$local = (Entity)(Object)this instanceof ClientPlayerEntity;
    }

    @Inject(method = "getBoundingBox", at = @At("HEAD"), cancellable = true)
    public final void getBoundingBox(CallbackInfoReturnable<Box> cir) {
        if (!HitBox.isEnabled()) return;
        BoundingBoxControlEvent event = new BoundingBoxControlEvent(boundingBox, (Entity) (Object) this);
        EventManager.callEvent(event);
        cir.setReturnValue(event.getBox());
    }

    @Redirect(method = "updateVelocity", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;movementInputToVelocity(Lnet/minecraft/util/math/Vec3d;FF)Lnet/minecraft/util/math/Vec3d;"))
    public Vec3d hookVelocity(Vec3d movementInput, float speed, float yaw) {
        if ((Object) this == mc.player) {
            PlayerVelocityStrafeEvent event = new PlayerVelocityStrafeEvent(movementInput, speed, yaw, Entity.movementInputToVelocity(movementInput, speed, yaw));
            EventManager.callEvent(event);
            return event.getVelocity();
        }
        return Entity.movementInputToVelocity(movementInput, speed, yaw);
    }

    @ModifyVariable(method = "getRotationVector(FF)Lnet/minecraft/util/math/Vec3d;", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private float modifyPitch(float pitch) {
        if ((Object) this instanceof ClientPlayerEntity && AngleConnection.INSTANCE.getCurrentAngle() != null) {
            return AngleConnection.INSTANCE.getCurrentAngle().getPitch();
        }
        return pitch;
    }

    @ModifyVariable(method = "getRotationVector(FF)Lnet/minecraft/util/math/Vec3d;", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    private float modifyYaw(float yaw) {
        if ((Object) this instanceof ClientPlayerEntity && AngleConnection.INSTANCE.getCurrentAngle() != null) {
            return AngleConnection.INSTANCE.getCurrentAngle().getYaw();
        }
        return yaw;
    }

    @Inject(method = "setPos(DDD)V", at = @At("HEAD"), cancellable = true)
    private void onSetPos(double x, double y, double z, CallbackInfo ci) {
        if (Double.isNaN(x) || Double.isInfinite(x) || Math.abs(x) > 3.2E7 ||
            Double.isNaN(y) || Double.isInfinite(y) || Math.abs(y) > 2.0E7 ||
            Double.isNaN(z) || Double.isInfinite(z) || Math.abs(z) > 3.2E7) {
            ci.cancel();
            triggerSetPosAlert();
        }
    }

    @Inject(method = "setVelocity(Lnet/minecraft/util/math/Vec3d;)V", at = @At("HEAD"), cancellable = true)
    private void onSetVelocityVec(Vec3d velocity, CallbackInfo ci) {
        if (velocity == null ||
            Double.isNaN(velocity.x) || Double.isInfinite(velocity.x) || Math.abs(velocity.x) > 1000.0 ||
            Double.isNaN(velocity.y) || Double.isInfinite(velocity.y) || Math.abs(velocity.y) > 1000.0 ||
            Double.isNaN(velocity.z) || Double.isInfinite(velocity.z) || Math.abs(velocity.z) > 1000.0) {
            ci.cancel();
            triggerSetPosAlert();
        }
    }

    @Inject(method = "setVelocity(DDD)V", at = @At("HEAD"), cancellable = true)
    private void onSetVelocityDoubles(double x, double y, double z, CallbackInfo ci) {
        if (Double.isNaN(x) || Double.isInfinite(x) || Math.abs(x) > 1000.0 ||
            Double.isNaN(y) || Double.isInfinite(y) || Math.abs(y) > 1000.0 ||
            Double.isNaN(z) || Double.isInfinite(z) || Math.abs(z) > 1000.0) {
            ci.cancel();
            triggerSetPosAlert();
        }
    }

    @Unique
    private static long lastWarnTime = 0L;

    @Unique
    private static void triggerSetPosAlert() {
        long now = System.currentTimeMillis();
        if (now - lastWarnTime > 8000L) {
            lastWarnTime = now;
            try {
                net.minecraft.client.MinecraftClient.getInstance().execute(() -> {
                    try {
                        axelotol.screens.hud.Notifications notifications = axelotol.screens.hud.Notifications.getInstance();
                        if (notifications != null) {
                            notifications.addNotificationUnique("crash:entity", "Внимание: Администратор пытался крашнуть игру (Сущность)", 8000L);
                        }
                        axelotol.screens.hud.StatusBarCenter.get().crashAttemptBlocked("Сущность");
                    } catch (Throwable ignored) {}
                });
            } catch (Throwable ignored) {}
        }
    }
}
