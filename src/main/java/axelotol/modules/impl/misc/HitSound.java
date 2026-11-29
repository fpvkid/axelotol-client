package axelotol.modules.impl.misc;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundEvent;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.AttackEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.sounds.SoundManager;

import java.util.concurrent.ThreadLocalRandom;

@FunctionRegister(name = "HitSound", category = ModuleCategory.MISC, description = "Воспроизведение звука при ударе по игроку")
public class HitSound extends ModuleStructure {

    public static HitSound getInstance() {
        return Instance.get(HitSound.class);
    }

    private final SelectSetting soundType = new SelectSetting("Тип звука", "Тип звука при ударе")
            .value("Moan", "Metallic", "Crime")
            .selected("Moan");

    private final SliderSettings volume = new SliderSettings("Громкость", "Громкость")
            .range(0.1f, 2.0f)
            .setValue(1.0f);

    private final ButtonSetting preview = new ButtonSetting("Прослушать", "Воспроизвести выбранный звук")
            .setButtonName("Играть");

    public HitSound() {
        super();
        preview.setRunnable(this::playPreview);
        settings(soundType, volume, preview);
    }

    private void playPreview() {
        SoundEvent sound = resolveSound();
        if (sound != null) {
            SoundManager.playSoundDirect(sound, volume.getValue(), 1f);
        }
    }

    private SoundEvent resolveSound() {
        if (soundType.isSelected("Moan")) {
            return switch (ThreadLocalRandom.current().nextInt(4)) {
                case 0 -> SoundManager.MOAN1;
                case 1 -> SoundManager.MOAN2;
                case 2 -> SoundManager.MOAN3;
                default -> SoundManager.MOAN4;
            };
        }
        if (soundType.isSelected("Metallic")) return SoundManager.METALLIC;
        if (soundType.isSelected("Crime")) return SoundManager.CRIME;
        return null;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (!(event.getTarget() instanceof LivingEntity)) return;
        playSelectedSound();
    }
    private void playSelectedSound() {
        float vol = volume.getValue();
        if (soundType.isSelected("Moan")) {
            int random = ThreadLocalRandom.current().nextInt(4);
            switch (random) {
                case 0 -> SoundManager.playSound(SoundManager.MOAN1, vol, 1);
                case 1 -> SoundManager.playSound(SoundManager.MOAN2, vol, 1);
                case 2 -> SoundManager.playSound(SoundManager.MOAN3, vol, 1);
                case 3 -> SoundManager.playSound(SoundManager.MOAN4, vol, 1);
            }
        }
        if (soundType.isSelected("Metallic")) {
            SoundManager.playSound(SoundManager.METALLIC, vol, 1);
        }
        if (soundType.isSelected("Crime")) {
            SoundManager.playSound(SoundManager.CRIME, vol, 1);
        }
    }
}
