package axelotol.mixin;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.entry.RegistryEntry;
import axelotol.modules.impl.render.NoRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.client.gui.hud.InGameHud$HeartType")
public class InGameHudHeartTypeMixin {
    @Redirect(method = "fromPlayerState", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerEntity;hasStatusEffect(Lnet/minecraft/registry/entry/RegistryEntry;)Z"))
    private static boolean onHasStatusEffect(PlayerEntity player, RegistryEntry<StatusEffect> effect) {
        if ((effect == StatusEffects.WITHER || effect.matches(StatusEffects.WITHER)) && NoRender.on("Чёрные сердечки")) {
            return false;
        }
        return player.hasStatusEffect(effect);
    }
}
