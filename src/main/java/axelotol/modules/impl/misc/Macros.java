package axelotol.modules.impl.misc;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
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
    private static final String CREATE_LABEL = "+ Создать макрос";

    @Getter
    private static Macros instance;

    private final SelectSetting savedMacros = new SelectSetting(
            "Список макросов",
            "Все созданные макросы; нажмите «+ Создать макрос» снизу для добавления"
    ).value(EMPTY_LABEL, CREATE_LABEL).selected(EMPTY_LABEL);

    private int lastMacroListHash = Integer.MIN_VALUE;
    private String lastValidSelection = EMPTY_LABEL;

    public Macros() {
        instance = this;
        savedMacros.onChange(() -> {
            if (CREATE_LABEL.equals(savedMacros.getSelected())) {
                String restore = lastValidSelection;
                if (restore == null || CREATE_LABEL.equals(restore) || !savedMacros.getList().contains(restore)) {
                    restore = savedMacros.getList().isEmpty() ? EMPTY_LABEL : savedMacros.getList().get(0);
                }
                savedMacros.selected(restore);
                openCreateScreen();
            } else {
                lastValidSelection = savedMacros.getSelected();
            }
        });
        settings(savedMacros);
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
            lastValidSelection = EMPTY_LABEL;
            savedMacros.value(EMPTY_LABEL, CREATE_LABEL).selected(EMPTY_LABEL);
            return;
        }

        List<String> labels = new ArrayList<>(list.size() + 1);
        for (Macro macro : list) {
            labels.add(formatMacroLabel(macro));
        }
        labels.add(CREATE_LABEL);

        String prev = savedMacros.getSelected();
        savedMacros.value(labels.toArray(String[]::new));
        if (prev != null && !CREATE_LABEL.equals(prev) && labels.contains(prev)) {
            lastValidSelection = prev;
            savedMacros.selected(prev);
        } else {
            lastValidSelection = labels.get(0);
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
