package axelotol.modules.impl.player;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.MultiSelectSetting;
import axelotol.util.Instance;

@FunctionRegister(name = "NoDelay", category = ModuleCategory.PLAYER, description = "Убирает задержки некоторых действий")
public class NoDelay extends ModuleStructure {

    public MultiSelectSetting ignoreSetting = new MultiSelectSetting("Тип", "")
            .value("Прыжок", "Правый клик", "Пузырьки опыта", "Задержка ломания").selected("Прыжок");

    public NoDelay() {
        super();
        settings(ignoreSetting);
    }

    public static void onBottleUse() {
        NoDelay module = Instance.get(NoDelay.class);
        if (module != null && module.isState() && module.ignoreSetting.isSelected("Пузырьки опыта")) {
            mc.itemUseCooldown = 0;
        }
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.interactionManager == null) return;
        if (ignoreSetting.isSelected("Задержка ломания") && !mc.interactionManager.isBreakingBlock()) {
            mc.interactionManager.blockBreakingCooldown = 0;
        }
        if (ignoreSetting.isSelected("Прыжок")) {
            mc.player.jumpingCooldown = 0;
        }
        if (ignoreSetting.isSelected("Правый клик") && !mc.player.isUsingItem()) {
            mc.itemUseCooldown = 0;
        }
    }
}
