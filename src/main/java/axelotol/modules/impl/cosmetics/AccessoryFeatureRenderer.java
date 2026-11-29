package axelotol.modules.impl.cosmetics;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public class AccessoryFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

    private record HeadFit(float scaleMul, float forwardAdd, float liftAdd) {}

    public AccessoryFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    private static HeadFit detectFit(ItemStack headStack) {
        if (headStack == null || headStack.isEmpty()) {
            return new HeadFit(1.0f, 0.0f, 0.0f);
        }
        var equippable = headStack.get(DataComponentTypes.EQUIPPABLE);
        if (equippable != null && equippable.slot() == EquipmentSlot.HEAD) {
            return new HeadFit(1.25f, -0.070f, -0.005f);
        }
        if (headStack.isOf(Items.CARVED_PUMPKIN)) {
            return new HeadFit(1.28f, -0.075f, 0.0f);
        }
        if (headStack.isOf(Items.PLAYER_HEAD) || headStack.isOf(Items.SKELETON_SKULL)
                || headStack.isOf(Items.WITHER_SKELETON_SKULL) || headStack.isOf(Items.ZOMBIE_HEAD)
                || headStack.isOf(Items.CREEPER_HEAD) || headStack.isOf(Items.PIGLIN_HEAD)) {
            return new HeadFit(1.15f, -0.045f, 0.0f);
        }
        return new HeadFit(1.22f, -0.060f, 0.0f);
    }

    @Override
    public void render(MatrixStack stack, OrderedRenderCommandQueue queue, int light,
                       PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        Accessories acc = Accessories.getInstance();
        if (acc == null || !CosmeticView.visible(state, acc, acc.targets)) return;

        if ("Очки".equals(acc.head.getSelected())) {
            renderGlasses(stack, queue, light, state, acc);
        } else if (acc.head.isSelected("Маска клоуна")) {
            renderHeadMask(stack, queue, light, state, acc, AccessoryModel.CLOWN_MASK);
        } else if (acc.head.isSelected("Маска хакера")) {
            renderHeadMask(stack, queue, light, state, acc, AccessoryModel.HACKER_MASK);
        }
    }

    private void renderHeadMask(MatrixStack stack, OrderedRenderCommandQueue queue, int light,
                                PlayerEntityRenderState state, Accessories acc, AccessoryModel model) {
        if (model == null) return;
        RenderLayer layer = RenderLayers.entityCutoutNoCull(model.getTexture());
        HeadFit fit = detectFit(state.equippedHeadStack);
        float scale = 0.072f * fit.scaleMul() * acc.scale.getValue();
        float lift = fit.liftAdd() + acc.yOffset.getValue();
        float forward = -0.045f + fit.forwardAdd() + acc.zOffset.getValue();

        stack.push();
        getContextModel().getRootPart().applyTransform(stack);
        getContextModel().head.applyTransform(stack);
        stack.translate(0f, -0.25f + lift, forward);
        stack.scale(-scale, -scale, scale);
        stack.translate(-8f, -8f, -8f);

        queue.submitCustom(stack, layer, (entry, consumer) -> model.render(entry, consumer, light));
        stack.pop();
    }

    private void renderGlasses(MatrixStack stack, OrderedRenderCommandQueue queue, int light,
                               PlayerEntityRenderState state, Accessories acc) {
        AccessoryModel model = AccessoryModel.GLASSES;
        if (model == null) return;
        RenderLayer layer = RenderLayers.entityCutoutNoCull(model.getTexture());

        HeadFit fit = detectFit(state.equippedHeadStack);
        float scale = 0.021f * fit.scaleMul() * acc.scale.getValue();
        float lift = fit.liftAdd() + acc.yOffset.getValue();
        float forward = -0.265f + fit.forwardAdd() + acc.zOffset.getValue();

        stack.push();
        getContextModel().getRootPart().applyTransform(stack);
        getContextModel().head.applyTransform(stack);
        stack.translate(0f, -0.225f + lift, forward);
        stack.scale(-scale, -scale, scale);
        stack.translate(0f, -2.5f, 0f);

        queue.submitCustom(stack, layer, (entry, consumer) -> model.render(entry, consumer, light));
        stack.pop();
    }
}
