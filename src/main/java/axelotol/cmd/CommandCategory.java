package axelotol.cmd;

public enum CommandCategory {

    CONFIG("Конфигурация"),
    SOCIAL("Игроки"),
    WORLD("Мир"),
    MOVEMENT("Перемещение"),
    COMBAT("Бой"),
    NEURO("Neuro"),
    SCRIPT("Скрипты"),
    UTIL("Утилиты"),
    MISC("Прочее");

    private final String title;

    CommandCategory(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }
}
