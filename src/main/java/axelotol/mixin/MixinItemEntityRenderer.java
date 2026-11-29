package axelotol.mixin;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.entity.state.ItemStackEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import axelotol.modules.impl.render.ItemPhysic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public abstract class MixinItemEntityRenderer {
    @Overwrite
    public ItemEntityRenderState createRenderState() {
        return new ItemPhysic.State();
    }

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V", at = @At("HEAD"))
    private void phase(ItemEntity entity, ItemEntityRenderState state, float tickDelta, CallbackInfo ci) {
        ItemPhysic physic = ItemPhysic.getInstance();
        if (physic == null || !physic.isState()) return;
        ItemPhysic.update(entity, state, tickDelta);
    }

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
    private void collapseItemStack(ItemEntity entity, ItemEntityRenderState state, float tickDelta, CallbackInfo ci) {
        if (state.renderedAmount > 1 && axelotol.modules.impl.render.opt.CullEngine.shouldCollapseItemStack(state.squaredDistanceToCamera)) {
            state.renderedAmount = 1;
        }
    }

    @Redirect(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V", ordinal = 0))
    private void sink(MatrixStack matrices, float x, float y, float z, ItemEntityRenderState state, MatrixStack matricesArg, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
        ItemPhysic physic = ItemPhysic.getInstance();
        if (physic == null || !physic.isState() || !(state instanceof ItemPhysic.State s)) {
            matrices.translate(x, y, z);
            return;
        }
        Box box = state.itemRenderState.getModelBoundingBox();
        float airY = (float) box.getLengthY() * 0.5F + 0.05F;
        float stackExtra = Math.max(0, state.renderedAmount - 1) * 0.5F * 0.09375F;
        float groundY = Math.max((float) box.getLengthZ() * 0.5F, 0.02F) + stackExtra + 0.008F;
        matrices.translate(x, MathHelper.lerp(s.settle, airY, groundY) + s.bounce, z);
    }

    @Redirect(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/ItemEntityRenderer;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/ItemStackEntityRenderState;Lnet/minecraft/util/math/random/Random;Lnet/minecraft/util/math/Box;)V"))
    private void pose(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, ItemStackEntityRenderState stackState, Random random, Box box) {
        ItemPhysic physic = ItemPhysic.getInstance();
        if (physic != null && physic.isState() && stackState instanceof ItemPhysic.State s) {
            float bob = ItemEntity.getRotation(s.age, s.uniqueOffset);
            float centerY = (float) ((box.minY + box.maxY) * 0.5);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotation(s.yaw * MathHelper.RADIANS_PER_DEGREE - bob));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(s.pitch));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(s.roll));
            matrices.translate(0F, -centerY, 0F);
        }
        ItemEntityRenderer.render(matrices, queue, light, stackState, random, box);
    }
}