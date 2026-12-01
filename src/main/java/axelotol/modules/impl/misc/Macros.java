package axelotol.modules.impl.misc;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BindSetting;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.ButtonSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.modules.module.setting.implement.TextSetting;
import axelotol.screens.hud.NotificationCenter;
import axelotol.util.chat.HumanChatTyper;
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

    private final BooleanSetting letterByLetter = new BooleanSetting(
            "Печать по буквам",
            "Печатает команды и сообщения макросов по буквам как в AutoWarden"
    ).setValue(true);

    private final SelectSetting typeSpeed = new SelectSetting(
            "Скорость печати",
            "Скорость набора символов: Медленно (~100 мс), Средне (~50 мс), Быстро (~20 мс)"
    ).value("Медленно", "Средне", "Быстро")
            .selected("Средне")
            .visible(letterByLetter::isValue);

    private final TextSetting macroName = new TextSetting(
            "Название макроса",
            "Короткое имя макроса (необязательно)"
    ).setText("");

    private final TextSetting macroText = new TextSetting(
            "Текст в чат",
            "Сообщение или /команда, которую напишет макрос"
    ).setText("");

    private final BindSetting macroKey = new BindSetting(
            "Клавиша",
            "Кнопка для срабатывания нового макроса"
    );

    private final ButtonSetting addMacroBtn = new ButtonSetting(
            "Создать макрос",
            "Сохраняет новый макрос с текстом и клавишей"
    ).setButtonName("Добавить").setRunnable(this::addMacroFromUi);

    private final SelectSetting savedMacros = new SelectSetting(
            "Мои макросы",
            "Список сохранённых макросов"
    ).value(EMPTY_LABEL).selected(EMPTY_LABEL);

    private final ButtonSetting runMacroBtn = new ButtonSetting(
            "Отправить выбранный",
            "Запускает выбранный макрос прямо сейчас"
    ).setButtonName("Выполнить").setRunnable(this::runSelectedMacro);

    private final ButtonSetting deleteMacroBtn = new ButtonSetting(
            "Удалить выбранный",
            "Удаляет выбранный макрос из списка"
    ).setButtonName("Удалить").setRunnable(this::deleteSelectedMacro);

    private final HumanChatTyper typer = new HumanChatTyper();
    private int lastMacroListHash = Integer.MIN_VALUE;

    public Macros() {
        instance = this;
        settings(
                letterByLetter,
                typeSpeed,
                macroName,
                macroText,
                macroKey,
                addMacroBtn,
                savedMacros,
                runMacroBtn,
                deleteMacroBtn
        );
        refreshMacroList(true);
    }

    public boolean shouldTypeLetterByLetter() {
        return isState() && letterByLetter.isValue();
    }

    public void triggerMacroMessage(String message) {
        if (message == null || message.isEmpty()) return;
        if (typer.isTyping()) return;
        if (shouldTypeLetterByLetter()) {
            typer.start(message, typeSpeed.getSelected(), null);
        } else if (mc.player != null && mc.player.networkHandler != null) {
            String trimmed = message.length() > 256 ? message.substring(0, 256) : message;
            if (trimmed.startsWith("/")) {
                mc.player.networkHandler.sendChatCommand(trimmed.substring(1));
            } else {
                mc.player.networkHandler.sendChatMessage(trimmed);
            }
        }
    }

    private void addMacroFromUi() {
        String text = macroText.getText() == null ? "" : macroText.getText().trim();
        if (text.isEmpty()) {
            NotificationCenter.get().warn("Macros: введите текст или команду для макроса", 2500L);
            return;
        }

        MacroRepository repo = MacroRepository.getInstance();
        String name = macroName.getText() == null ? "" : macroName.getText().trim();
        if (name.isEmpty()) {
            int idx = repo.size() + 1;
            while (repo.hasMacro("macro_" + idx)) {
                idx++;
            }
            name = "macro_" + idx;
        }

        if (repo.hasMacro(name)) {
            repo.deleteMacro(name);
        }

        int key = macroKey.getKey();
        repo.addMacroAndSave(name, text, key);
        macroName.setText("");
        macroText.setText("");
        macroKey.setKey(GLFW.GLFW_KEY_UNKNOWN);
        refreshMacroList(true);

        String keyLabel = key == GLFW.GLFW_KEY_UNKNOWN ? "без клавиши" : KeyHelper.getKeyName(key).toLowerCase();
        NotificationCenter.get().success("Macros: добавлен \"" + name + "\" [" + keyLabel + "]", 3000L);
    }

    private void runSelectedMacro() {
        Macro macro = getSelectedMacro();
        if (macro == null) {
            NotificationCenter.get().warn("Macros: выберите макрос из списка", 2200L);
            return;
        }
        triggerMacroMessage(macro.message());
    }

    private void deleteSelectedMacro() {
        Macro macro = getSelectedMacro();
        if (macro == null) {
            NotificationCenter.get().warn("Macros: нет выбранного макроса", 2200L);
            return;
        }
        MacroRepository.getInstance().deleteMacroAndSave(macro.name());
        refreshMacroList(true);
        NotificationCenter.get().info("Macros: удалён \"" + macro.name() + "\"", 2500L);
    }

    private Macro getSelectedMacro() {
        String selected = savedMacros.getSelected();
        if (selected == null || selected.isEmpty() || EMPTY_LABEL.equals(selected)) {
            return null;
        }
        for (Macro macro : MacroRepository.getInstance().getMacroList()) {
            if (selected.equals(macro.name()) || selected.equals(formatMacroLabel(macro))) {
                return macro;
            }
        }
        return null;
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
        String msg = macro.message().length() > 20 ? macro.message().substring(0, 20) + "..." : macro.message();
        return macro.name() + " [" + keyLabel + "] " + msg;
    }

    @Override
    public void deactivate() {
        super.deactivate();
        typer.cancel();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        refreshMacroList(false);
        typer.tick();
    }
}
