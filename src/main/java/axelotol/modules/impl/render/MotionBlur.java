package axelotol.modules.impl.render;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;
import axelotol.util.render.shader.MotionBlurRenderer;

@FunctionRegister(
        name = "MotionBlur",
        category = ModuleCategory.RENDER,
        description = "Оптимизированное GPU-размытие движения камеры и перемещения"
)
public class MotionBlur extends ModuleStructure {
    private final SliderSettings strength = new SliderSettings("Сила", "Интенсивность размытия движения")
            .range(0.2F, 3.5F)
            .setValue(1.65F);

    private final SliderSettings maxRadius = new SliderSettings("Макс. сдвиг", "Ограничение длины размытия для чёткости картинки")
            .range(0.02F, 0.18F)
            .setValue(0.095F);

    private final SelectSetting quality = new SelectSetting("Качество", "Количество сэмплов GPU (баланс плавности и FPS)")
            .value("Быстрое (4)", "Баланс (6)", "Ультра (8)")
            .selected("Баланс (6)");

    private final BooleanSetting keepHandSharp = new BooleanSetting("Чёткая рука", "Защищает предмет в руке от смазывания")
            .setValue(true);

    private final BooleanSetting radialMode = new BooleanSetting("От центра", "Смягчает размытие в центре экрана для прицеливания")
            .setValue(false);

    public MotionBlur() {
        settings(strength, maxRadius, quality, keepHandSharp, radialMode);
    }

    public static MotionBlur getInstance() {
        return Instance.get(MotionBlur.class);
    }

    @Override
    public void activate() {
        MotionBlurRenderer.getInstance().resetHistory();
    }

    @Override
    public void deactivate() {
        MotionBlurRenderer.getInstance().invalidate();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        MotionBlurRenderer.getInstance().resetHistory();
    }

    public float getStrengthValue() {
        return strength.getValue();
    }

    public float getMaxRadiusValue() {
        return maxRadius.getValue();
    }

    public int getSampleCount() {
        return switch (quality.getSelected()) {
            case "Быстрое (4)" -> 4;
            case "Ультра (8)" -> 8;
            default -> 6;
        };
    }

    public boolean isKeepHandSharp() {
        return keepHandSharp.isValue();
    }

    public boolean isRadialMode() {
        return radialMode.isValue();
    }
}
