package axelotol.modules.impl.render;

import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.GroupSetting;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.SliderSettings;

@FunctionRegister(name = "ChinaHat", category = ModuleCategory.RENDER, description = "Рисует декоративную шляпу над игроком")
public class ChinaHat extends ModuleStructure {
    private static ChinaHat instance;
    public final ColorSetting color = new ColorSetting("Цвет", "Цвет декоративной шляпы")
            .value(0xFFFFFFFF).setColorMode(ColorSetting.CLIENT_MODE);
    public final MultiSelectSetting targets = new MultiSelectSetting("Отображать на", "На ком будет отображаться шляпа")
            .value("Себя", "Друзей", "Других").selected("Себя");
    public final SelectSetting shape = new SelectSetting("Профиль", "Прямые грани и острый силуэт шляпы")
            .value("Гранёный", "Конус").selected("Гранёный");
    public final BooleanSetting rim = new BooleanSetting("Кант", "Тонкая светлая кромка по краю шляпы").setValue(true);
    public final BooleanSetting ribs = new BooleanSetting("Рёбра", "Тонкие швы между гранями").setValue(true);
    public final SliderSettings radius = new SliderSettings("Радиус", "Ширина полей шляпы")
            .range(0.4f, 0.9f).setValue(0.64f);
    public final SliderSettings height = new SliderSettings("Высота", "Высота вершины над полями")
            .range(0.12f, 0.45f).setValue(0.28f);
    public final SliderSettings lift = new SliderSettings("Посадка", "Высота шляпы над головой с учётом шлема")
            .range(-0.08f, 0.15f).setValue(0f);
    public final SliderSettings opacity = new SliderSettings("Прозрачность", "Плотность материала шляпы")
            .range(0.2f, 1f).setValue(0.94f);

    public ChinaHat() {
        instance = this;
        settings(targets, shape, color, rim, ribs,
                new GroupSetting("Геометрия", "Размер и посадка шляпы").settings(radius, height, lift, opacity));
    }

    public static ChinaHat getInstance() {
        return instance;
    }
}
