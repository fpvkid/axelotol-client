package axelotol.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.EndCrystalEntityRenderer;
import net.minecraft.client.render.entity.state.EndCrystalEntityRenderState;
import axelotol.modules.impl.combat.AutoCrystal;
import axelotol.util.render.shader.CrystalFx;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EndCrystalEntityRenderer.class)
public abstract class EndCrystalRendererMixin {
    @ModifyExpressionValue(method = "render(Lnet/minecraft/client/render/entity/state/EndCrystalEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/render/entity/EndCrystalEntityRenderer;END_CRYSTAL:Lnet/minecraft/client/render/RenderLayer;"))
    private RenderLayer material(RenderLayer original, EndCrystalEntityRenderState state) {
        AutoCrystal module = AutoCrystal.getInstance();
        return module != null && module.isState()
                && state.squaredDistanceToCamera < 1024 ? CrystalFx.layer() : original;
    }
}
