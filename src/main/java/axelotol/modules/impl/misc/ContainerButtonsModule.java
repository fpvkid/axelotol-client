package axelotol.modules.impl.misc;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.Instance;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "ContainerButtons", category = ModuleCategory.MISC, description = "Кнопки быстрых действий в инвентарях сундуков и шалкеров", enabledByDefault = true)
public class ContainerButtonsModule extends ModuleStructure {

    public static ContainerButtonsModule getInstance() {
        return Instance.get(ContainerButtonsModule.class);
    }

    public BooleanSetting showDropAll = new BooleanSetting("Выбросить всё", "Показывать кнопку 'Выбросить всё'")
            .setValue(true);

    public BooleanSetting showTakeAll = new BooleanSetting("Взять всё", "Показывать кнопку 'Взять всё'")
            .setValue(true);

    public BooleanSetting showStoreAll = new BooleanSetting("Сложить всё", "Показывать кнопку 'Сложить всё'")
            .setValue(true);

    public SelectSetting position = new SelectSetting("Расположение", "Расположение кнопок")
            .value("Справа", "Слева", "Сверху", "Снизу")
            .selected("Справа");

    public SelectSetting actionMode = new SelectSetting("Режим", "Скорость выполнения действий")
            .value("Моментально", "Легит")
            .selected("Моментально");

    public axelotol.modules.module.setting.implement.SliderSettings legitDelay =
            new axelotol.modules.module.setting.implement.SliderSettings("Задержка (мс)", "Задержка между слотами в легит режиме")
            .setValue(50).range(10, 300)
            .visible(() -> actionMode.isSelected("Легит"));

    public ContainerButtonsModule() {
        super();
        settings(showDropAll, showTakeAll, showStoreAll, position, actionMode, legitDelay);
    }
}
