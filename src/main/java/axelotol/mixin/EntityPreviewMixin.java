package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.render.EntityGuiElementRenderer;
import net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState;
import net.minecraft.client.util.math.MatrixStack;
import axelotol.modules.impl.render.ArmorShader;
import axelotol.util.render.PreviewHook;
import axelotol.util.render.shader.ArmorFx;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(EntityGuiElementRenderer.class)
public class EntityPreviewMixin {
    @WrapMethod(method = "render(Lnet/minecraft/client/gui/render/state/special/EntityGuiElementRenderState;Lnet/minecraft/client/util/math/MatrixStack;)V")
    private void prepare(EntityGuiElementRenderState state, MatrixStack matrices, Operation<Void> original) {
        ArmorShader module = ArmorShader.getInstance();
        if (module == null || (!module.isState() && !PreviewHook.active("ArmorShader"))) {
            original.call(state, matrices);
            return;
        }
        ArmorFx.preview(state, matrices);
        try {
            original.call(state, matrices);
        } finally {
            ArmorFx.endPreview();
        }
    }
}
