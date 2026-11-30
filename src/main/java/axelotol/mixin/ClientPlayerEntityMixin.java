package axelotol.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.MovementType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.combat.kkkshkea.Angle;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import axelotol.events.api.EventManager;
import axelotol.events.api.types.EventType;
import axelotol.events.impl.*;
import axelotol.modules.impl.combat.kkkshkea.AngleConnection;
import axelotol.modules.impl.movement.GuiMove;
import axelotol.util.move.MoveUtil;

import static axelotol.util.IMinecraft.mc;

@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin extends AbstractClientPlayerEntity {

    @Inject(method = "dropSelectedItem", at = @At("HEAD"), cancellable = true)
    private void swapDrop(boolean entireStack, CallbackInfoReturnable<Boolean> cir) {
        var gui = GuiMove.getInstance();
        if (gui != null && gui.hasSwap()) cir.setReturnValue(false);
    }

    @Inject(method = "sendMovementPackets", at = @At("TAIL"))
    private void afterMove(CallbackInfo ci) {
        var criticals = axelotol.modules.impl.combat.Criticals.getInstance();
        if (criticals != null) criticals.afterMove();
        var aura = axelotol.modules.impl.combat.kkkkk.getInstance();
        if (aura != null) aura.afterMove();
    }

    @Shadow
    protected abstract void autoJump(float dx, float dz);

    @Shadow
    public abstract boolean isUsingItem();

    @Final
    @Shadow
    protected MinecraftClient client;

    @Shadow
    public Input input;

    @Shadow private @Nullable Hand activeHand;
    private double prevX = 0.0;
    private double prevZ = 0.0;
    private float prevBodyYaw = 0.0f;
    private float tickSendYaw = 0.0f;
    private float tickSendPitch = 0.0f;
    private boolean tickSendResolved = false;

    public ClientPlayerEntityMixin(ClientWorld world, GameProfile profile) {
        super(world, profile);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    public void tick(CallbackInfo info) {
        if (client.player != null && client.world != null) {
            GuiMove guiMove = GuiMove.getInstance();
            if (guiMove != null) guiMove.finishMovement();
            EventManager.callEvent(TickEvent.INSTANCE);
        }
    }

    @Inject(method = "tickMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/input/Input;tick()V"))
    private void onPreInputTick(CallbackInfo ci) {
        if (mc.player == null)
            return;

        GuiMove guiMove = GuiMove.getInstance();
        if (guiMove != null) {
            guiMove.handleMovement();
        }
    }

    @Inject(method = "tickMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/input/Input;tick()V", shift = At.Shift.AFTER))
    private void onPostInputTick(CallbackInfo ci) {
        if (mc.player == null)
            return;

        PlayerTravelEvent event = new PlayerTravelEvent(Vec3d.ZERO, false);
        EventManager.callEvent(event);
    }

    @Redirect(method = "applyMovementSpeedFactors", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/Vec2f;multiply(F)Lnet/minecraft/util/math/Vec2f;", ordinal = 1))
    private Vec2f cancelItemSlowdown(Vec2f vec2f, float multiplier) {
        UsingItemEvent event = new UsingItemEvent(EventType.ON);
        EventManager.callEvent(event);

        if (event.isCancelled() && this.isUsingItem() && !this.hasVehicle()) {
            return vec2f.multiply(1.0F);
        }

        return vec2f.multiply(multiplier);
    }

    @Inject(method = "closeHandledScreen", at = @At(value = "HEAD"), cancellable = true)
    private void closeHandledScreenHook(CallbackInfo info) {
        CloseScreenEvent event = new CloseScreenEvent(client.currentScreen);
        EventManager.callEvent(event);
        if (event.isCancelled())
            info.cancel();
    }

    @Inject(method = "pushOutOfBlocks", at = @At("HEAD"), cancellable = true)
    public void pushOutOfBlocks(double x, double z, CallbackInfo ci) {
        PushEvent event = new PushEvent(PushEvent.Type.BLOCK);
        EventManager.callEvent(event);
        if (event.isCancelled())
            ci.cancel();
    }

    @Inject(method = "move", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;move(Lnet/minecraft/entity/MovementType;Lnet/minecraft/util/math/Vec3d;)V"), cancellable = true)
    public void onMoveHook(MovementType movementType, Vec3d movement, CallbackInfo ci) {
        MoveEvent event = new MoveEvent(movement);
        EventManager.callEvent(event);
        double d = this.getX();
        double e = this.getZ();
        super.move(movementType, event.getMovement());
        this.autoJump((float) (this.getX() - d), (float) (this.getZ() - e));
        ci.cancel();
    }

    @ModifyExpressionValue(method = "sendMovementPackets", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getYaw()F"))
    private float hookSilentRotationYaw(float original) {
        if (tickSendResolved) {
            return tickSendYaw;
        }
        return original;
    }

    @ModifyExpressionValue(method = "sendMovementPackets", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getPitch()F"))
    private float hookSilentRotationPitch(float original) {
        if (tickSendResolved) {
            return tickSendPitch;
        }
        return net.minecraft.util.math.MathHelper.clamp(original, -90.0f, 90.0f);
    }

    @Inject(method = "sendMovementPackets", at = @At("HEAD"))
    private void onPreSendMovementPackets(CallbackInfo ci) {
        axelotol.modules.impl.combat.CombatLock.enterPostMoveWindow();
        resolveOutgoingRotation();
        EventManager.callEvent(new RotationUpdateEvent(EventType.POST));
    }

    @Unique
    private void resolveOutgoingRotation() {
        AngleConnection angle = AngleConnection.INSTANCE;
        tickSendResolved = false;
        if (mc.player == null) return;
        Angle current = angle.getCurrentAngle();
        if (current == null) {
            if (angle.isSilentServerAim()) {
                Angle outgoing = angle.getOutgoingAngle();
                tickSendYaw = outgoing.getYaw();
                tickSendPitch = net.minecraft.util.math.MathHelper.clamp(outgoing.getPitch(), -90.0f, 90.0f);
                tickSendResolved = true;
                angle.setOutgoing(tickSendYaw, tickSendPitch);
            } else {
                tickSendYaw = mc.player.getYaw();
                tickSendPitch = net.minecraft.util.math.MathHelper.clamp(mc.player.getPitch(), -90.0f, 90.0f);
                tickSendResolved = true;
                angle.syncIdleOutgoing(tickSendYaw, tickSendPitch);
                tickSendYaw = angle.getOutgoingAngle().getYaw();
            }
        } else {
            applyCurrentState(angle, current);
        }
    }

    @Unique
    private void applyCurrentState(AngleConnection angle, Angle current) {
        float currentYaw = current.getYaw();
        float newBodyYaw = MoveUtil.calculateBodyYaw(
                currentYaw, prevBodyYaw,
                prevX, prevZ,
                mc.player.getX(), mc.player.getZ(),
                mc.player.handSwingProgress
        );
        prevBodyYaw = newBodyYaw;
        prevX = mc.player.getX();
        prevZ = mc.player.getZ();
        mc.player.setBodyYaw(newBodyYaw);
        tickSendYaw = currentYaw;
        tickSendPitch = net.minecraft.util.math.MathHelper.clamp(current.getPitch(), -90.0f, 90.0f);
        tickSendResolved = true;
        angle.setOutgoing(tickSendYaw, tickSendPitch);
    }
}
