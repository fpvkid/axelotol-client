package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.RenderCommandQueue;
import net.minecraft.client.render.entity.equipment.EquipmentModel;
import net.minecraft.client.render.entity.equipment.EquipmentRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.item.equipment.EquipmentAsset;
import net.minecraft.registry.RegistryKey;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import axelotol.modules.impl.render.ArmorShader;
import axelotol.util.IMinecraft;
import axelotol.util.render.shader.ArmorFx;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EquipmentRenderer.class)
public abstract class EquipmentRendererMixin implements IMinecraft {

    @WrapOperation(
            method = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/RenderLayers;armorCutoutNoCull(Lnet/minecraft/util/Identifier;)Lnet/minecraft/client/render/RenderLayer;"
            )
    )
    private RenderLayer redirectArmorLayer(Identifier texture, Operation<RenderLayer> original, EquipmentModel.LayerType layerType, RegistryKey<EquipmentAsset> assetKey, Model model, Object state) {
        ArmorShader armorShader = ArmorShader.getInstance();

        if (armorShader != null && (armorShader.isState() || axelotol.util.render.PreviewHook.active("ArmorShader"))
                && state instanceof BipedEntityRenderState renderState) {
            ArmorShader.TargetType type = ArmorShader.entityStates.getOrDefault(renderState, ArmorShader.TargetType.OTHER);
            boolean preview = axelotol.util.render.PreviewHook.staged(renderState)
                    && axelotol.util.render.PreviewHook.active("ArmorShader");
            RenderLayer customLayer = armorShader.getArmorLayer(texture, type, ArmorFx.isPreview(renderState), preview);

            if (customLayer != null) {
                return customLayer;
            }
        }
        return original.call(texture);
    }

    @WrapOperation(
            method = "render(Lnet/minecraft/client/render/entity/equipment/EquipmentModel$LayerType;Lnet/minecraft/registry/RegistryKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;II)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/command/RenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/texture/Sprite;ILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V")
    )
    private <S> void armorOrigin(RenderCommandQueue queue, Model<? super S> model, S state, MatrixStack matrices,
                                 RenderLayer layer, int light, int overlay, int color, Sprite sprite,
                                 int outlineColor, ModelCommandRenderer.CrumblingOverlayCommand crumbling,
                                 Operation<Void> original) {
        Identifier pipeline = layer.getRenderPipeline().getLocation();
        if (state instanceof BipedEntityRenderState entity && pipeline.getNamespace().equals("axelotol")
                && pipeline.getPath().startsWith("pipeline/armor_") && !ArmorFx.isPreview(entity)) {
            double y = entity.y + (entity.positionOffset == null ? 0.0 : entity.positionOffset.y);
            overlay = ArmorFx.packOriginY(y, mc.gameRenderer.getCamera().getCameraPos().y);
        }
        original.call(queue, model, state, matrices, layer, light, overlay, color, sprite, outlineColor, crumbling);
    }
}
