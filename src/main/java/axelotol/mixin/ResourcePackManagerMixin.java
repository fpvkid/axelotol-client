package axelotol.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourcePackManager;
import axelotol.util.panic.SelfDestructGuard;
import axelotol.util.render.studio.TextureStudioManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(ResourcePackManager.class)
public class ResourcePackManagerMixin {
    @Inject(method = "createResourcePacks", at = @At("RETURN"), cancellable = true)
    private void axelotol$appendStudioPack(CallbackInfoReturnable<List<ResourcePack>> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || (Object) this != mc.getResourcePackManager()) return;
        if (SelfDestructGuard.isActive() || !TextureStudioManager.hasOverrides()) return;
        List<ResourcePack> base = cir.getReturnValue();
        List<ResourcePack> merged = new ArrayList<>(base == null ? 1 : base.size() + 1);
        if (base != null) merged.addAll(base);
        merged.add(TextureStudioManager.createPack());
        cir.setReturnValue(merged);
    }
}
