package axelotol.mixin;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {

    @Accessor("guiRenderer")
    GuiRenderer getGuiRenderer();

    @Accessor("fogRenderer")
    FogRenderer getFogRenderer();
}
