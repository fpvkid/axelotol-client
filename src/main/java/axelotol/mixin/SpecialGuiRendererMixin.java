package axelotol.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.special.OversizedItemGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.PlayerSkinGuiElementRenderState;
import axelotol.screens.menu.account.SkinPreview;
import axelotol.util.render.item.GuiItem;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SpecialGuiElementRenderer.class)
public class SpecialGuiRendererMixin {
    @WrapMethod(method = "renderElement")
    private void tint(SpecialGuiElementRenderState state, GuiRenderState gui, Operation<Void> original) {
        int previous = GuiItem.tint;
        GuiItem.tint = state instanceof OversizedItemGuiElementRenderState oversized
                && oversized.guiItemRenderState().state() instanceof GuiItem item ? item.color()
                : state instanceof PlayerSkinGuiElementRenderState skin ? SkinPreview.tint(skin.playerModel()) : -1;
        try {
            original.call(state, gui);
        } finally {
            GuiItem.tint = previous;
        }
    }
}
