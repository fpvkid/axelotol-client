package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.WorldChangeEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.render.shader.FrameGenRenderer;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "FrameGen", category = ModuleCategory.RENDER, description = "Генерация промежуточных кадров x2/x3 без размытия", extendedAccess = true)
public class FrameGen extends ModuleStructure {
    private static FrameGen instance;

    SelectSetting mode = new SelectSetting("Режим", "Интерполяция (макс. плавность) или Репроекция (без задержки)")
            .value("Интерполяция", "Репроекция")
            .selected("Интерполяция");

    SelectSetting multiplier = new SelectSetting("Множитель", "Во сколько раз умножать кадры")
            .value("x2", "x3")
            .selected("x2");

    BooleanSetting opticalFlow = new BooleanSetting("Оптический поток", "Отслеживать движение игроков, мобов и рук на GPU")
            .setValue(true)
            .visible(() -> mode.isSelected("Интерполяция"));

    SliderSettings sharpness = new SliderSettings("Резкость", "Адаптивная резкость CAS на сгенерированных кадрах")
            .range(0.0F, 1.0F)
            .setValue(0.35F);

    SelectSetting pacing = new SelectSetting("Выравнивание", "Баланс между макс. FPS и ровным фреймтаймом")
            .value("Авто", "Макс FPS", "Плавный")
            .selected("Авто");

    public FrameGen() {
        super();
        mode.onChange(() -> FrameGenRenderer.getInstance().resetHistory());
        multiplier.onChange(() -> FrameGenRenderer.getInstance().resetHistory());
        settings(mode, multiplier, opticalFlow, sharpness, pacing);
        instance = this;
    }

    public static FrameGen getInstance() {
        return instance;
    }

    public int getMultiplier() {
        return multiplier.isSelected("x3") ? 3 : 2;
    }

    public boolean isReprojectionMode() {
        return mode.isSelected("Репроекция");
    }

    public boolean isOpticalFlow() {
        return opticalFlow.isValue();
    }

    public float getSharpness() {
        return sharpness.getValue();
    }

    public int getPacingMode() {
        if (pacing.isSelected("Макс FPS")) return 0;
        if (pacing.isSelected("Плавный")) return 2;
        return 1;
    }

    @Override
    public void activate() {
        super.activate();
        FrameGenRenderer.getInstance().resetHistory();
    }

    @Override
    public void deactivate() {
        super.deactivate();
        FrameGenRenderer.getInstance().resetHistory();
    }

    @EventHandler
    public void onWorldChange(WorldChangeEvent event) {
        if (isState()) {
            FrameGenRenderer.getInstance().resetHistory();
        }
    }
}
