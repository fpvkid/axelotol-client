package axelotol.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.terraformersmc.modmenu.ModMenu")
public class ModMenuMixin {
    @Inject(method = "onInitializeClient", at = @At("RETURN"), remap = false)
    private void onInit(CallbackInfo ci) {
        try {
            com.terraformersmc.modmenu.ModMenu.MODS.remove("moreculling");
            com.terraformersmc.modmenu.ModMenu.ROOT_MODS.remove("moreculling");
            com.terraformersmc.modmenu.ModMenu.PARENT_MAP.removeAll("moreculling");
        } catch (Throwable ignored) {}
    }
}
