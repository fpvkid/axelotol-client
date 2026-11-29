package axelotol.screens.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;
import axelotol.util.desktop.MediaTracker;
import axelotol.util.panic.SelfDestructGuard;

public final class MenuMusic {
    public static final SoundEvent TRACK = SoundEvent.of(Identifier.of("axelotol", "a_way_out"));
    private static SoundInstance track;

    private MenuMusic() {}

    public static SoundInstance getCurrent() {
        return track;
    }

    public static boolean isMenu(MinecraftClient client) {
        return client != null && client.world == null && !SelfDestructGuard.isActive();
    }

    public static void play() {
        if (MediaTracker.isPlaying()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        var sm = client.getSoundManager();
        if (sm == null) return;
        if (track != null && sm.isPlaying(track)) return;
        sm.stopSounds(null, SoundCategory.MUSIC);
        track = new LoopSound(TRACK);
        sm.play(track);
    }

    public static void stop() {
        if (track == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.getSoundManager() != null) {
            client.getSoundManager().stop(track);
        }
        track = null;
    }

    public static boolean isPlaying() {
        if (track == null) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        return client != null && client.getSoundManager() != null && client.getSoundManager().isPlaying(track);
    }

    public static void update() {
        if (MediaTracker.isPlaying()) {
            stop();
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (isMenu(client)) {
            play();
        } else if (client != null && client.world != null) {
            stop();
        }
    }

    private static final class LoopSound extends AbstractSoundInstance {
        LoopSound(SoundEvent event) {
            super(event, SoundCategory.MUSIC, Random.create());
            this.repeat = true;
            this.repeatDelay = 0;
            this.volume = 0.65f;
            this.pitch = 1f;
            this.relative = true;
            this.attenuationType = AttenuationType.NONE;
        }
    }
}
