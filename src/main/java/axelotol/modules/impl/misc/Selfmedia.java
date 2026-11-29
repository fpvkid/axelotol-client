package axelotol.modules.impl.misc;

import lombok.Getter;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.media.SelfmediaRenderer;

@Getter
@FunctionRegister(name = "Selfmedia", category = ModuleCategory.MISC,
        description = "Локальный кадр с клиентом и чистый кадр для записи; Windows, оконный режим")
public final class Selfmedia extends ModuleStructure {
    private static Selfmedia instance;

    private final SliderSettings frameRate = new SliderSettings("Локальный FPS", "Частота изображения, которое видишь ты")
            .range(30, 120).setValue(60);
    private final BooleanSetting muteSounds = new BooleanSetting("Без звуков клиента", "Отключает сигналы клиента у тебя и в записи")
            .setValue(true);

    public Selfmedia() {
        instance = this;
        settings(frameRate, muteSounds);
    }

    public static Selfmedia getInstance() { return instance; }

    public static boolean enabled() {
        return instance != null && instance.state;
    }

    public static boolean shouldMuteSounds() {
        return enabled() && instance.muteSounds.isValue();
    }

    @Override
    public void deactivate() {
        SelfmediaRenderer.stop();
    }
}
