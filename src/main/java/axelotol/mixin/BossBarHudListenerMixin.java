package axelotol.mixin;

import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(targets = "net.minecraft.client.gui.hud.BossBarHud$1")
public class BossBarHudListenerMixin {

    @Shadow
    @Final
    BossBarHud field_29071;

    @Inject(method = "updateName", at = @At("HEAD"), cancellable = true)
    private void fixUpdateName(UUID uuid, Text name, CallbackInfo ci) {
        if (!field_29071.bossBars.containsKey(uuid)) ci.cancel();
    }

    @Inject(method = "updateProgress", at = @At("HEAD"), cancellable = true)
    private void fixUpdateProgress(UUID uuid, float progress, CallbackInfo ci) {
        if (!field_29071.bossBars.containsKey(uuid)) ci.cancel();
    }

    @Inject(method = "updateStyle", at = @At("HEAD"), cancellable = true)
    private void fixUpdateStyle(UUID uuid, BossBar.Color color, BossBar.Style style, CallbackInfo ci) {
        if (!field_29071.bossBars.containsKey(uuid)) ci.cancel();
    }

    @Inject(method = "updateProperties", at = @At("HEAD"), cancellable = true)
    private void fixUpdateProperties(UUID uuid, boolean darkenSky, boolean dragonMusic, boolean thickenFog, CallbackInfo ci) {
        if (!field_29071.bossBars.containsKey(uuid)) ci.cancel();
    }
}
