package axelotol.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundSystem;
import net.minecraft.client.sound.TickableSoundInstance;
import net.minecraft.sound.SoundCategory;
import axelotol.events.api.EventManager;
import axelotol.events.impl.SoundPlayEvent;
import axelotol.screens.menu.MenuMusic;
import axelotol.util.desktop.MediaTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundSystem.class)
public class SoundSystemMixin {

    @Unique
    private static boolean shouldBlockMusic(SoundInstance sound) {
        if (sound == null || sound.getCategory() != SoundCategory.MUSIC) return false;
        if (sound != MenuMusic.getCurrent()) {
            return MenuMusic.isMenu(MinecraftClient.getInstance()) || MediaTracker.isPlaying();
        }
        return MediaTracker.isPlaying();
    }

    @Unique
    private static boolean shouldBlockClientSound(SoundInstance sound) {
        return sound != null && axelotol.modules.impl.misc.Selfmedia.shouldMuteSounds()
                && (sound.getId().getNamespace().equals("axelotol")
                || sound.getId().toString().equals("minecraft:ui.button.click"));
    }

    @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;)Lnet/minecraft/client/sound/SoundSystem$PlayResult;",
            at = @At("HEAD"), cancellable = true)
    private void onPlay(SoundInstance sound, CallbackInfoReturnable<SoundSystem.PlayResult> cir) {
        EventManager.callEvent(new SoundPlayEvent(sound));
        if (shouldBlockClientSound(sound) || shouldBlockMusic(sound)) {
            cir.setReturnValue(SoundSystem.PlayResult.NOT_STARTED);
        }
    }

    @Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;I)V",
            at = @At("HEAD"), cancellable = true)
    private void onPlayDelayed(SoundInstance sound, int delay, CallbackInfo ci) {
        if (shouldBlockClientSound(sound) || shouldBlockMusic(sound)) {
            ci.cancel();
        }
    }

    @Inject(method = "playNextTick", at = @At("HEAD"), cancellable = true)
    private void onPlayNextTick(TickableSoundInstance sound, CallbackInfo ci) {
        if (shouldBlockClientSound(sound) || shouldBlockMusic(sound)) {
            ci.cancel();
        }
    }
}
