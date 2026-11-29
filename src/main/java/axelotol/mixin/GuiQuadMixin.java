package axelotol.mixin;

import net.minecraft.client.gui.render.state.TexturedQuadGuiElementRenderState;
import axelotol.util.render.item.GuiItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(TexturedQuadGuiElementRenderState.class)
public class GuiQuadMixin {
    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, ordinal = 4)
    private static int tint(int color) {
        return GuiItem.tint == -1 ? color : GuiItem.tint;
    }
}
