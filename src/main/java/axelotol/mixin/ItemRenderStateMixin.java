package axelotol.mixin;

import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.math.Box;
import axelotol.util.render.item.ItemBoxes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemRenderState.class)
public class ItemRenderStateMixin {
    @Shadow
    ItemDisplayContext displayContext;

    @Shadow
    private int layerCount;

    @Shadow
    private ItemRenderState.LayerRenderState[] layers;

    @Inject(method = "getModelBoundingBox", at = @At("HEAD"), cancellable = true)
    private void hit(CallbackInfoReturnable<Box> cir) {
        Box box = ItemBoxes.get(displayContext, layers, layerCount);
        if (box != null) cir.setReturnValue(box);
    }

    @Inject(method = "getModelBoundingBox", at = @At("RETURN"))
    private void store(CallbackInfoReturnable<Box> cir) {
        ItemBoxes.put(displayContext, layers, layerCount, cir.getReturnValue());
    }
}
