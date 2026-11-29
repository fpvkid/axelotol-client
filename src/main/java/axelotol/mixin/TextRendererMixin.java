package axelotol.mixin;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.OrderedText;
import axelotol.util.render.font.VanillaLines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TextRenderer.class)
public class TextRendererMixin {
    @Inject(method = "prepare(Lnet/minecraft/text/OrderedText;FFIZZI)Lnet/minecraft/client/font/TextRenderer$GlyphDrawable;", at = @At("HEAD"), cancellable = true)
    private void hit(OrderedText text, float x, float y, int color, boolean shadow, boolean trackEmpty, int background, CallbackInfoReturnable<TextRenderer.GlyphDrawable> cir) {
        TextRenderer.GlyphDrawable cached = VanillaLines.get(text, x, y, color, shadow, trackEmpty, background);
        if (cached != null) cir.setReturnValue(cached);
    }

    @Inject(method = "prepare(Lnet/minecraft/text/OrderedText;FFIZZI)Lnet/minecraft/client/font/TextRenderer$GlyphDrawable;", at = @At("RETURN"))
    private void store(OrderedText text, float x, float y, int color, boolean shadow, boolean trackEmpty, int background, CallbackInfoReturnable<TextRenderer.GlyphDrawable> cir) {
        VanillaLines.put(text, x, y, color, shadow, trackEmpty, background, cir.getReturnValue());
    }
}
