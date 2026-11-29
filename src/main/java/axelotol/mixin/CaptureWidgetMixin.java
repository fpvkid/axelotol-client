package axelotol.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import axelotol.util.media.CaptureWidgets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClickableWidget.class)
public abstract class CaptureWidgetMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void privateWidget(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo info) {
        if (CaptureWidgets.hidden((ClickableWidget) (Object) this)) info.cancel();
    }
}
