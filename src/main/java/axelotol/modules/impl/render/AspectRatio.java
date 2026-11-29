package axelotol.modules.impl.render;

import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.Instance;

@FunctionRegister(name = "AspectRatio", category = ModuleCategory.RENDER, description = "Изменяет соотношение сторон экрана")
public class AspectRatio extends ModuleStructure {

    public final SelectSetting mode = new SelectSetting("Режим", "Режим соотношения сторон")
            .value("Свой", "16:9", "16:10", "4:3", "5:4", "21:9")
            .selected("Свой");

    public final SliderSettings ratio = new SliderSettings("Значение", "Соотношение ширины к высоте")
            .range(0.5F, 3.0F)
            .setValue(1.33F);

    public AspectRatio() {
        super();
        settings(mode, ratio);
    }

    public static AspectRatio getInstance() {
        return Instance.get(AspectRatio.class);
    }

    public float getAspectRatio() {
        return switch (mode.getSelected()) {
            case "16:9" -> 16.0F / 9.0F;
            case "16:10" -> 16.0F / 10.0F;
            case "4:3" -> 4.0F / 3.0F;
            case "5:4" -> 5.0F / 4.0F;
            case "21:9" -> 21.0F / 9.0F;
            default -> ratio.getValue();
        };
    }
}
