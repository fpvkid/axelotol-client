package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.ItemGuiElementRenderState;
import axelotol.util.render.item.GuiItem;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GuiRenderer.class)
public class GuiRendererMixin {
    @WrapMethod(method = "prepareItem")
    private void tint(ItemGuiElementRenderState state, float textureU, float textureV, int width, int height, Operation<Void> original) {
        int previous = GuiItem.tint;
        GuiItem.tint = state.state() instanceof GuiItem item ? item.color() : -1;
        try {
            original.call(state, textureU, textureV, width, height);
        } finally {
            GuiItem.tint = previous;
        }
    }
}
