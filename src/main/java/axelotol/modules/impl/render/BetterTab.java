package axelotol.modules.impl.render;

import lombok.Getter;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.GameLeftEvent;
import axelotol.events.impl.WorldLoadEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ColorSetting;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.screens.hud.PlayerListAnimator;
import axelotol.util.Instance;

@Getter
@FunctionRegister(name = "BetterTab", category = ModuleCategory.RENDER, description = "Анимированный список игроков с подсветкой себя и друзей")
public final class BetterTab extends ModuleStructure {
    private final SliderSettings animationSpeed = new SliderSettings("Скорость", "Скорость открытия и закрытия списка")
            .range(8f, 28f).setValue(17f);
    private final BooleanSetting highlightSelf = new BooleanSetting("Выделять себя", "Подсвечивать вашу строку отдельным фоном")
            .setValue(true);
    private final ColorSetting selfColor = new ColorSetting("Цвет себя", "Цвет фона вашей строки")
            .value(0xFF4C8DFF).visible(highlightSelf::isValue);
    private final BooleanSetting highlightFriends = new BooleanSetting("Выделять друзей", "Подсвечивать друзей из списка friends")
            .setValue(true);
    private final ColorSetting friendColor = new ColorSetting("Цвет друзей", "Цвет фона строк друзей")
            .value(0xFF52D681).visible(highlightFriends::isValue);
    private final BooleanSetting fixedEntries = new BooleanSetting("Фиксировать своих", "Всегда добавлять вас и друзей в конец Tab, если сервер скрыл их из-за лимита")
            .setValue(true);

    public BetterTab() {
        settings(animationSpeed, fixedEntries, highlightSelf, selfColor, highlightFriends, friendColor);
    }

    @Override
    public void activate() {
        PlayerListAnimator.reset();
    }

    @Override
    public void deactivate() {
        PlayerListAnimator.reset();
    }

    @EventHandler
    public void onWorld(WorldLoadEvent event) {
        PlayerListAnimator.reset();
    }

    @EventHandler
    public void onLeave(GameLeftEvent event) {
        PlayerListAnimator.reset();
    }

    public static BetterTab getInstance() {
        return Instance.get(BetterTab.class);
    }
}
