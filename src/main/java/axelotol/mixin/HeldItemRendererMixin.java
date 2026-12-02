package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import axelotol.events.api.EventManager;
import axelotol.events.impl.GlassHandsRenderEvent;
import axelotol.events.impl.HandAnimationEvent;
import axelotol.events.impl.HandOffsetEvent;
import axelotol.events.impl.HeldItemUpdateEvent;
import axelotol.events.impl.ItemRendererEvent;
import axelotol.modules.impl.render.GlassHands;
import axelotol.modules.impl.render.HandSmoke;

import java.util.ArrayList;
import java.util.List;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Shadow
    private ItemStack mainHand;

    @Shadow
    private ItemStack offHand;

    @Shadow
    private void renderFirstPersonMap(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, ItemStack stack) {}

    @Unique
    private boolean axelotolCustomAnimation = false;
    @Unique
    private static boolean axelotolRenderingDeferredMap = false;
    @Unique
    private final List<Matrix4f> axelotolMapPos = new ArrayList<>();
    @Unique
    private final List<Matrix3f> axelotolMapNorm = new ArrayList<>();
    @Unique
    private final List<Integer> axelotolMapLight = new ArrayList<>();
    @Unique
    private final List<ItemStack> axelotolMapStack = new ArrayList<>();

    @Unique
    private void axelotolClearMaps() {
        axelotolMapPos.clear();
        axelotolMapNorm.clear();
        axelotolMapLight.clear();
        axelotolMapStack.clear();
    }

    @Inject(method = "updateHeldItems", at = @At("TAIL"))
    private void onUpdateHeldItems(CallbackInfo ci) {
        HeldItemUpdateEvent event = new HeldItemUpdateEvent(this.mainHand, this.offHand);
        EventManager.callEvent(event);
        if (event.getMainHand() != this.mainHand) this.mainHand = event.getMainHand();
        if (event.getOffHand() != this.offHand) this.offHand = event.getOffHand();
    }

    @Unique
    private static boolean axelotolIsHandShaderActive() {
        GlassHands glassHands = GlassHands.getInstance();
        if (glassHands != null && glassHands.isState()) return true;
        HandSmoke handSmoke = HandSmoke.getInstance();
        return handSmoke != null && handSmoke.isState();
    }

    @Inject(method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V", at = @At("HEAD"))
    private void onRenderItemPre(float tickProgress, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, ClientPlayerEntity player, int light, CallbackInfo ci) {
        axelotolClearMaps();
        if (axelotolIsHandShaderActive()) {
            GlassHandsRenderEvent event = new GlassHandsRenderEvent(GlassHandsRenderEvent.Phase.PRE, matrices, tickProgress);
            EventManager.callEvent(event);
        }
    }

    @Inject(method = "renderFirstPersonMap", at = @At("HEAD"), cancellable = true)
    private void onRenderFirstPersonMap(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, ItemStack stack, CallbackInfo ci) {
        if (axelotolIsHandShaderActive() && !axelotolRenderingDeferredMap) {
            axelotolMapPos.add(new Matrix4f(matrices.peek().getPositionMatrix()));
            axelotolMapNorm.add(new Matrix3f(matrices.peek().getNormalMatrix()));
            axelotolMapLight.add(light);
            axelotolMapStack.add(stack.copy());
            ci.cancel();
        }
    }

    @Inject(method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V", at = @At("TAIL"))
    private void onRenderItemPost(float tickProgress, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, ClientPlayerEntity player, int light, CallbackInfo ci) {
        if (axelotolIsHandShaderActive()) {
            this.client.gameRenderer.getEntityRenderDispatcher().render();
            this.client.getBufferBuilders().getEntityVertexConsumers().draw();
            GlassHandsRenderEvent event = new GlassHandsRenderEvent(GlassHandsRenderEvent.Phase.POST, matrices, tickProgress);
            EventManager.callEvent(event);
        }
        if (!axelotolMapStack.isEmpty()) {
            axelotolRenderingDeferredMap = true;
            MatrixStack mapStack = new MatrixStack();
            for (int i = 0, n = axelotolMapStack.size(); i < n; i++) {
                mapStack.push();
                mapStack.peek().getPositionMatrix().set(axelotolMapPos.get(i));
                mapStack.peek().getNormalMatrix().set(axelotolMapNorm.get(i));
                this.renderFirstPersonMap(mapStack, orderedRenderCommandQueue, axelotolMapLight.get(i), axelotolMapStack.get(i));
                mapStack.pop();
            }
            axelotolClearMaps();
            axelotolRenderingDeferredMap = false;
            this.client.gameRenderer.getEntityRenderDispatcher().render();
            this.client.getBufferBuilders().getEntityVertexConsumers().draw();
        }
    }

    @WrapOperation(method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"))
    private void itemRenderHook(HeldItemRenderer instance, AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, Operation<Void> original) {
        ItemRendererEvent event = new ItemRendererEvent(player, item, hand);
        EventManager.callEvent(event);
        axelotol.modules.impl.render.KnifeSkins knifeSkins = axelotol.modules.impl.render.KnifeSkins.getInstance();
        if (knifeSkins != null && knifeSkins.shouldReplace(event.getHand(), event.getStack())) {
            knifeSkins.renderFirstPersonKnife(event.getPlayer(), event.getHand(), swingProgress, equipProgress, matrices, orderedRenderCommandQueue, light);
            return;
        }
        original.call(instance, event.getPlayer(), tickDelta, pitch, event.getHand(), swingProgress, event.getStack(), equipProgress, matrices, orderedRenderCommandQueue, light);
    }

    @Inject(method = "renderFirstPersonItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;push()V", shift = At.Shift.AFTER))
    private void renderFirstPersonItemHook(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress, ItemStack stack, float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, CallbackInfo ci) {
        HandOffsetEvent event = new HandOffsetEvent(matrices, stack, hand);
        EventManager.callEvent(event);
        float scale = event.getScale();
        if (scale != 1.0F) matrices.scale(scale, scale, scale);
    }

    @WrapOperation(method = "renderFirstPersonItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/HeldItemRenderer;applyEquipOffset(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/util/Arm;F)V"))
    private void wrapApplyEquipOffset(HeldItemRenderer instance, MatrixStack matrices, Arm arm, float equipProgress, Operation<Void> original, @Local(ordinal = 0, argsOnly = true) AbstractClientPlayerEntity player, @Local(ordinal = 0, argsOnly = true) Hand hand, @Local(ordinal = 2, argsOnly = true) float swingProgress, @Local(ordinal = 0, argsOnly = true) ItemStack stack) {
        boolean isUsingItem = player.isUsingItem() && player.getActiveHand() == hand;
        if (isUsingItem) {
            axelotolCustomAnimation = false;
            original.call(instance, matrices, arm, equipProgress);
            return;
        }

        HandAnimationEvent event = new HandAnimationEvent(matrices, hand, swingProgress);
        EventManager.callEvent(event);
        if (event.isCancelled()) {
            axelotolCustomAnimation = true;
            return;
        }

        axelotolCustomAnimation = false;
        original.call(instance, matrices, arm, equipProgress);
    }

    @WrapOperation(method = "renderFirstPersonItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/HeldItemRenderer;swingArm(FLnet/minecraft/client/util/math/MatrixStack;ILnet/minecraft/util/Arm;)V"))
    private void wrapSwingArm(HeldItemRenderer instance, float swingProgress, MatrixStack matrices, int armX, Arm arm, Operation<Void> original) {
        if (axelotolCustomAnimation) return;
        original.call(instance, swingProgress, matrices, armX, arm);
    }
}
