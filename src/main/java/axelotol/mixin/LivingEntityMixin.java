package axelotol.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import axelotol.events.api.EventManager;
import axelotol.events.impl.JumpEvent;
import axelotol.events.impl.PushEvent;
import axelotol.events.impl.SwingDurationEvent;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.player.NoPush;

import java.lang.reflect.Method;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow
    public abstract boolean hasStatusEffect(RegistryEntry<StatusEffect> effect);
    @Shadow @Nullable
    public abstract StatusEffectInstance getStatusEffect(RegistryEntry<StatusEffect> effect);
    @Shadow public float bodyYaw;
    @Shadow public abstract boolean isInSwimmingPose();
    @Shadow protected abstract double getEffectiveGravity();

    @Unique private static boolean baritoneChecked = false;
    @Unique private static boolean baritoneAvailable = false;
    @Unique private static Method getProviderMethod;
    @Unique private static Method getPrimaryBaritoneMethod;
    @Unique private static Method getPathingBehaviorMethod;
    @Unique private static Method isPathingMethod;

    @Unique
    private boolean isBaritonePathing() {
        try {
            if (!baritoneChecked) {
                baritoneChecked = true;
                try {
                    Class<?> apiClass = Class.forName("baritone.api.BaritoneAPI");
                    getProviderMethod = apiClass.getMethod("getProvider");
                    Class<?> providerClass = Class.forName("baritone.api.IBaritoneProvider");
                    getPrimaryBaritoneMethod = providerClass.getMethod("getPrimaryBaritone");
                    Class<?> baritoneClass = Class.forName("baritone.api.IBaritone");
                    getPathingBehaviorMethod = baritoneClass.getMethod("getPathingBehavior");
                    Class<?> pathingClass = Class.forName("baritone.api.behavior.IPathingBehavior");
                    isPathingMethod = pathingClass.getMethod("isPathing");
                    baritoneAvailable = true;
                } catch (ClassNotFoundException | NoSuchMethodException e) {
                    baritoneAvailable = false;
                }
            }
            if (!baritoneAvailable) {
                return false;
            }
            Object provider = getProviderMethod.invoke(null);
            if (provider == null) return false;
            Object baritone = getPrimaryBaritoneMethod.invoke(provider);
            if (baritone == null) return false;
            Object pathingBehavior = getPathingBehaviorMethod.invoke(baritone);
            if (pathingBehavior == null) return false;
            Object result = isPathingMethod.invoke(pathingBehavior);
            return Boolean.TRUE.equals(result);
        } catch (Exception e) {
            return false;
        }
    }

    @Unique
    private static MinecraftClient axelotolClient() {
        return MinecraftClient.getInstance();
    }

    @Inject(method = "getStackInHand", at = @At("HEAD"), cancellable = true)
    private void appleStack(net.minecraft.util.Hand hand, CallbackInfoReturnable<net.minecraft.item.ItemStack> cir) {
        if (!isLocalPlayer() || hand != net.minecraft.util.Hand.MAIN_HAND) return;
        var apple = axelotol.modules.impl.combat.AutoGApple.getInstance();
        if (apple != null && apple.silent()) cir.setReturnValue(apple.useStack());
    }

    @Inject(method = "setStackInHand", at = @At("HEAD"), cancellable = true)
    private void appleStack(net.minecraft.util.Hand hand, net.minecraft.item.ItemStack stack, CallbackInfo ci) {
        if (!isLocalPlayer() || hand != net.minecraft.util.Hand.MAIN_HAND) return;
        var apple = axelotol.modules.impl.combat.AutoGApple.getInstance();
        if (apple != null && apple.silent()) {
            apple.useStack(stack);
            ci.cancel();
        }
    }

    @Unique
    private boolean isLocalPlayer() {
        MinecraftClient client = axelotolClient();
        return client != null && (Object) this == client.player;
    }

    @Unique
    private boolean shouldApplyAxelotolMoveCorrection() {
        return AngleConnection.INSTANCE.getCurrentAngle() != null && AngleConnection.INSTANCE.isLastMoveCorrection();
    }

    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    public void isPushable(CallbackInfoReturnable<Boolean> infoReturnable) {
        if (!NoPush.isEnabled()) return;
        PushEvent event = new PushEvent(PushEvent.Type.COLLISION);
        EventManager.callEvent(event);
        if (event.isCancelled()) infoReturnable.setReturnValue(false);
    }

    @ModifyExpressionValue(method = "jump", at = @At(value = "NEW", target = "(DDD)Lnet/minecraft/util/math/Vec3d;"))
    private Vec3d hookFixRotation(Vec3d original) {
        if (!isLocalPlayer()) {
            return original;
        }
        if (isBaritonePathing()) {
            return original;
        }
        if (!shouldApplyAxelotolMoveCorrection()) {
            return original;
        }
        float yaw = AngleConnection.INSTANCE.correctedMoveYaw() * 0.017453292F;
        return new Vec3d(-MathHelper.sin(yaw) * 0.2F, 0.0, MathHelper.cos(yaw) * 0.2F);
    }

    @Inject(method = "jump", at = @At("HEAD"), cancellable = true)
    private void jump(CallbackInfo info) {
        if ((Object) this instanceof ClientPlayerEntity player) {
            if (isBaritonePathing()) {
                return;
            }
            JumpEvent event = new JumpEvent(player);
            EventManager.callEvent(event);
            if (event.isCancelled()) info.cancel();
        }
    }

    @Inject(method = "getHandSwingDuration", at = @At("HEAD"), cancellable = true)
    private void swingProgressHook(CallbackInfoReturnable<Integer> cir) {
        MinecraftClient client = axelotolClient();
        if (client == null || (Object) this != client.player) {
            return;
        }
        SwingDurationEvent event = new SwingDurationEvent();
        EventManager.callEvent(event);
        if (event.isCancelled()) {
            float animation = event.getAnimation();
            if (StatusEffectUtil.hasHaste(client.player)) animation *= (6 - (1 + StatusEffectUtil.getHasteAmplifier(client.player)));
            else animation *= (hasStatusEffect(StatusEffects.MINING_FATIGUE) ? 6 + (1 + getStatusEffect(StatusEffects.MINING_FATIGUE).getAmplifier()) * 2 : 6);
            cir.setReturnValue((int) animation);
        }
    }

    @Inject(method = "calcGlidingVelocity", at = @At("HEAD"), cancellable = true)
    private void calcGlidingVelocityFull(Vec3d oldVelocity, CallbackInfoReturnable<Vec3d> cir) {
        if (!isLocalPlayer()) {
            return;
        }
        if (isBaritonePathing()) {
            return;
        }
        var rotationManager = AngleConnection.INSTANCE;
        if (rotationManager.getCurrentAngle() == null) {
            return;
        }
        var rotation = rotationManager.getRotation();
        Vec3d vec3d = rotation.toVector();
        float f = rotation.getPitch() * (float) (Math.PI / 180.0);
        double d = Math.sqrt(vec3d.x * vec3d.x + vec3d.z * vec3d.z);
        double e = oldVelocity.horizontalLength();
        double g = this.getEffectiveGravity();
        double h = MathHelper.square(Math.cos(f));
        oldVelocity = oldVelocity.add(0.0, g * (-1.0 + h * 0.75), 0.0);
        if (oldVelocity.y < 0.0 && d > 0.0) {
            double i = oldVelocity.y * -0.1 * h;
            oldVelocity = oldVelocity.add(vec3d.x * i / d, i, vec3d.z * i / d);
        }
        if (f < 0.0F && d > 0.0) {
            double i = e * -MathHelper.sin(f) * 0.04;
            oldVelocity = oldVelocity.add(-vec3d.x * i / d, i * 3.2, -vec3d.z * i / d);
        }
        if (d > 0.0) {
            oldVelocity = oldVelocity.add((vec3d.x / d * e - oldVelocity.x) * 0.1, 0.0, (vec3d.z / d * e - oldVelocity.z) * 0.1);
        }
        cir.setReturnValue(oldVelocity.multiply(0.99F, 0.98F, 0.99F));
        cir.cancel();
    }
}
