package axelotol.modules.impl.misc;
import net.minecraft.sound.SoundEvent;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.ModuleToggleEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.sounds.SoundManager;

@FunctionRegister(name = "ClientSounds", category = ModuleCategory.MISC, description = "Проигрывает звуки клиента при включении функций")
public class ClientSounds extends ModuleStructure {

    public static ClientSounds getInstance() {
        return Instance.get(ClientSounds.class);
    }

    private final SelectSetting soundType = new SelectSetting("Тип звука", "Набор звуков переключения")
            .value("New", "Old")
            .selected("New");

    private final SliderSettings volume = new SliderSettings("Громкость", "Громкость звуков")
            .range(0.1f, 2.0f)
            .setValue(1.0f);

    private final ButtonSetting previewOn = new ButtonSetting("Прослушать вкл", "Воспроизвести звук включения")
            .setButtonName("Играть");

    private final ButtonSetting previewOff = new ButtonSetting("Прослушать выкл", "Воспроизвести звук выключения")
            .setButtonName("Играть");

    public ClientSounds() {
        super();
        previewOn.setRunnable(() -> playPreview(true));
        previewOff.setRunnable(() -> playPreview(false));
        settings(soundType, volume, previewOn, previewOff);
    }

    private void playPreview(boolean enabled) {
        SoundEvent sound = resolveSound(enabled);
        if (sound != null) {
            SoundManager.playSoundDirect(sound, volume.getValue(), 1f);
        }
    }

    private SoundEvent resolveSound(boolean enabled) {
        boolean modern = soundType.isSelected("New");
        if (enabled) {
            return modern ? SoundManager.MODULE_ENABLE : SoundManager.ON;
        }
        return modern ? SoundManager.MODULE_DISABLE : SoundManager.OFF;
    }

    @EventHandler
    public void onModuleToggle(ModuleToggleEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (event.getModule() == this) return;
        playToggleSound(event.isEnabled());
    }
    private void playToggleSound(boolean enabled) {
        SoundEvent sound = resolveSound(enabled);
        if (sound != null) {
            SoundManager.playSound(sound, volume.getValue(), 1);
        }
    }
}
