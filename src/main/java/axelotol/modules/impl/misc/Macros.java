package axelotol.modules.impl.misc;

import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.BooleanSetting;
import axelotol.modules.module.setting.implement.SelectSetting;
import axelotol.util.chat.HumanChatTyper;
import lombok.Getter;

@FunctionRegister(
        name = "Macros",
        category = ModuleCategory.MISC,
        description = "Макросы: печать команд и сообщений по буквам с настройкой скорости"
)
public class Macros extends ModuleStructure {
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

    private final HumanChatTyper typer = new HumanChatTyper();

    public Macros() {
        instance = this;
        settings(letterByLetter, typeSpeed);
    }

    public boolean shouldTypeLetterByLetter() {
        return isState() && letterByLetter.isValue();
    }

    public void triggerMacroMessage(String message) {
        if (message == null || message.isEmpty()) return;
        if (typer.isTyping()) return;
        typer.start(message, typeSpeed.getSelected(), null);
    }

    @Override
    public void deactivate() {
        super.deactivate();
        typer.cancel();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        typer.tick();
    }
}
