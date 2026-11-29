package axelotol.modules.impl.cosmetics;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import axelotol.modules.impl.cosmetics.model.Look;
import axelotol.modules.impl.cosmetics.model.Models;
import axelotol.modules.impl.cosmetics.model.ModelSurface;
import axelotol.modules.impl.cosmetics.pet.PetMotion;
import axelotol.modules.impl.cosmetics.pet.PetRenderer;
import axelotol.util.render.PreviewHook;

public final class ModelFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    public ModelFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack stack, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        float clock = PreviewHook.staged(state) ? (System.currentTimeMillis() % 360000) / 1000f : state.age / 20f;
        clock += state.id * 0.37f;
        Accessories accessories = Accessories.getInstance();
        if (accessories != null && CosmeticView.visible(state, accessories, accessories.targets)) {
            Look head = Models.find(Models.HEADS, accessories.head.getSelected());
            stack.push();
            stack.translate(0, accessories.yOffset.getValue(), accessories.zOffset.getValue());
            float fit = state.equippedHeadStack.isEmpty() ? 1 : 1.22f;
            draw(stack, queue, light, head, accessories.scale.getValue() * fit);
            stack.pop();
        }
        Pets pets = Pets.getInstance();
        if (PreviewHook.staged(state) && pets != null && CosmeticView.visible(state, pets, pets.targets)) renderPet(stack, queue, light, pets, clock);
    }

    private void renderPet(MatrixStack stack, OrderedRenderCommandQueue queue, int light, Pets module, float clock) {
        Look look = Models.find(Models.PETS, module.model.getSelected());
        if (look == null) return;
        boolean animated = module.animate.isValue();
        float phase = animated ? clock : 0;
        float orbit = module.position.isSelected("Орбита") ? phase * 0.45f : 0;
        float distance = module.distance.getValue();
        float side = switch (module.position.getSelected()) {
            case "Слева" -> distance;
            case "За спиной" -> 0;
            case "Орбита" -> (float) Math.cos(orbit) * distance;
            default -> -distance;
        };
        float behind = module.position.isSelected("За спиной") ? distance
                : module.position.isSelected("Орбита") ? (float) Math.sin(orbit) * distance : 0.2f;
        boolean flying = module.behavior.isSelected("Полёт") || module.behavior.isSelected("Естественно") && PetRenderer.flies(look);
        stack.push();
        getContextModel().getRootPart().applyTransform(stack);
        stack.translate(side, 1.5f - (flying ? module.height.getValue() : 0), behind);
        if (module.position.isSelected("Орбита")) stack.multiply(RotationAxis.POSITIVE_Y.rotation(-orbit));
        PetRenderer.draw(stack, queue, light, look, module.scale.getValue(), phase,
                new PetMotion.Frame(Vec3d.ZERO, 0, phase * 4, animated ? 0.45f : 0, 0, 0, 0, 0), 0, flying);
        stack.pop();
    }

    private void draw(MatrixStack stack, OrderedRenderCommandQueue queue, int light, Look look, float size) {
        if (look == null) return;
        for (Look.Part part : look.parts()) {
            stack.push();
            getContextModel().getRootPart().applyTransform(stack);
            bone(part.bone()).applyTransform(stack);
            stack.scale(size / 16, size / 16, size / 16);
            stack.translate(part.offsetX(), part.offsetY(), part.offsetZ());
            queue.submitCustom(stack, ModelSurface.layer(), (entry, vertices) -> part.mesh().render(entry, vertices, light));
            stack.pop();
        }
    }

    private ModelPart bone(Look.Bone bone) {
        PlayerEntityModel model = getContextModel();
        return switch (bone) {
            case HEAD -> model.head;
            case BODY -> model.body;
        };
    }
}
