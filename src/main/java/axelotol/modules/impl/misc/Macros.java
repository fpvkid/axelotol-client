package axelotol.modules.impl.misc;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.screens.menu.MacroCreateScreen;
import axelotol.util.repository.macro.Macro;
import axelotol.util.repository.macro.MacroRepository;
import axelotol.util.string.KeyHelper;
import lombok.Getter;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

@FunctionRegister(
        name = "Macros",
        category = ModuleCategory.MISC,
        description = "Создание макросов для чата/команд и печать по буквам с настройкой скорости"
)
public class Macros extends ModuleStructure {
    private static final String EMPTY_LABEL = "Нет макросов";

    @Getter
    private static Macros instance;

    private final ButtonSetting createMacroBtn = new ButtonSetting(
            "Создать макрос",
            "Открывает окно создания и настройки макроса (текст, клавиша, скорость печати)"
    ).setButtonName("Создать").setRunnable(this::openCreateScreen);

    private final SelectSetting savedMacros = new SelectSetting(
            "Список макросов",
            "Все созданные макросы (добавление и настройка скорости — в окне создания)"
    ).value(EMPTY_LABEL).selected(EMPTY_LABEL);

    private int lastMacroListHash = Integer.MIN_VALUE;

    public Macros() {
        instance = this;
        settings(createMacroBtn, savedMacros);
        refreshMacroList(true);
    }

    private void openCreateScreen() {
        mc.execute(() -> mc.setScreen(new MacroCreateScreen(mc.currentScreen, () -> refreshMacroList(true))));
    }

    private void refreshMacroList(boolean force) {
        List<Macro> list = MacroRepository.getInstance().getMacroList();
        int hash = list.hashCode();
        if (!force && hash == lastMacroListHash) return;
        lastMacroListHash = hash;

        if (list.isEmpty()) {
            savedMacros.value(EMPTY_LABEL).selected(EMPTY_LABEL);
            return;
        }

        List<String> labels = new ArrayList<>(list.size());
        for (Macro macro : list) {
            labels.add(formatMacroLabel(macro));
        }
        String prev = savedMacros.getSelected();
        savedMacros.value(labels.toArray(String[]::new));
        if (prev != null && labels.contains(prev)) {
            savedMacros.selected(prev);
        } else {
            savedMacros.selected(labels.get(0));
        }
    }

    private static String formatMacroLabel(Macro macro) {
        String keyLabel = macro.key() == GLFW.GLFW_KEY_UNKNOWN || macro.key() < 0
                ? "-"
                : KeyHelper.getKeyName(macro.key()).toLowerCase();
        String msg = macro.message().length() > 18 ? macro.message().substring(0, 18) + "..." : macro.message();
        String speed = macro.letterByLetter() ? macro.speed() : "Мгновенно";
        return macro.name() + " [" + keyLabel + ", " + speed + "] " + msg;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        refreshMacroList(false);
    }
}
