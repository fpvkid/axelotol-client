package axelotol.util.sounds;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.UtilityClass;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import axelotol.util.IMinecraft;
import axelotol.util.string.PlayerInteractionHelper;

@Setter
@Getter
@UtilityClass
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SoundManager implements IMinecraft {
    public SoundEvent KOLOKOLNIA_KILL = SoundEvent.of(Identifier.of("axelotol:kolokolnia_kill"));
    public SoundEvent MOAN1 = SoundEvent.of(Identifier.of("axelotol:moan1"));
    public SoundEvent MOAN2 = SoundEvent.of(Identifier.of("axelotol:moan2"));
    public SoundEvent MOAN3 = SoundEvent.of(Identifier.of("axelotol:moan3"));
    public SoundEvent MOAN4 = SoundEvent.of(Identifier.of("axelotol:moan4"));
    public SoundEvent MODULE_DISABLE = SoundEvent.of(Identifier.of("axelotol:module_disable"));
    public SoundEvent MODULE_ENABLE = SoundEvent.of(Identifier.of("axelotol:module_enable"));
    public SoundEvent OFF = SoundEvent.of(Identifier.of("axelotol:off"));
    public SoundEvent ON = SoundEvent.of(Identifier.of("axelotol:on"));
    public SoundEvent NOTICE = SoundEvent.of(Identifier.of("axelotol:notice"));
    public SoundEvent CRIME = SoundEvent.of(Identifier.of("axelotol:crime"));
    public SoundEvent METALLIC = SoundEvent.of(Identifier.of("axelotol:metallic"));
    public SoundEvent WELCOME = SoundEvent.of(Identifier.of("axelotol:welcome"));
    public SoundEvent A_WAY_OUT = SoundEvent.of(Identifier.of("axelotol:a_way_out"));

    public void playSound(SoundEvent sound) {
        playSound(sound, 1, 1);
    }

    public void playSound(SoundEvent sound, float volume, float pitch) {
        if (axelotol.modules.impl.misc.Selfmedia.shouldMuteSounds()) return;
        if (!PlayerInteractionHelper.nullCheck()) {
            mc.world.playSound(mc.player, mc.player.getBlockPos(), sound, SoundCategory.BLOCKS, volume, pitch);
        }
    }

    public void playSoundDirect(SoundEvent sound, float volume, float pitch) {
        if (axelotol.modules.impl.misc.Selfmedia.shouldMuteSounds()) return;
        mc.getSoundManager().play(PositionedSoundInstance.ui(sound, pitch, volume));
    }
}
