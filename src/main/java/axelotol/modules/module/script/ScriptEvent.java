package axelotol.modules.module.script;

public enum ScriptEvent {

    TICK("tick", "Каждый игровой тик, 20 раз в секунду"),
    RENDER2D("render2d", "Отрисовка HUD на экране"),
    RENDER3D("render3d", "Отрисовка в мире, доступны 3D-координаты"),
    ATTACK("attack", "Игрок атакует сущность"),
    KEY("key", "Нажатие или отпускание клавиши"),
    MOVE("move", "Обработка движения игрока"),
    JUMP("jump", "Прыжок игрока"),
    ROTATION("rotation", "Обновление углов поворота"),
    PACKET("packet", "Отправка или получение пакета"),
    CHAT_SEND("chatSend", "Игрок отправляет сообщение"),
    CHAT_RECEIVE("chatReceive", "Клиент получил сообщение"),
    INTERACT("interact", "Взаимодействие с сущностью"),
    ENTITY_SPAWN("entitySpawn", "Появление сущности в мире"),
    SLOT_CLICK("slotClick", "Клик по слоту в инвентаре"),
    USE_ITEM("useItem", "Использование предмета"),
    SOUND("sound", "Проигрывание звука"),
    SCREEN("screen", "Смена экрана"),
    SCREEN_CLOSE("screenClose", "Закрытие GUI-экрана"),
    DEATH("death", "Экран смерти"),
    WORLD_LOAD("worldLoad", "Загрузка мира"),
    WORLD_CHANGE("worldChange", "Смена мира или измерения"),
    GAME_LEFT("gameLeft", "Выход с сервера или из мира"),
    MODULE_TOGGLE("moduleToggle", "Включение или выключение любого модуля"),
    HOTBAR_UPDATE("hotbarUpdate", "Смена активного слота хотбара"),
    BLOCK_BREAK("blockBreak", "Ломание блока игроком"),
    INPUT("input", "Ввод движения игрока (WASD, прыжок, приседание)"),
    CAMERA("camera", "Обновление позиции и углов камеры"),
    FOV("fov", "Расчёт поля зрения (FOV)"),
    TRAVEL("travel", "Физика перемещения игрока (до/после расчёта)"),
    STRAFE("strafe", "Расчёт вектора стрейфа и скорости движения"),
    PUSH("push", "Отталкивание от сущностей, блоков, воды или удочки"),
    COLLISION("collision", "Столкновение игрока с блоком"),
    SWIMMING("swimming", "Движение игрока в воде"),
    FIREWORK("firework", "Ускорение от фейерверка на элитрах"),
    MOUSE_ROTATION("mouseRotation", "Сдвиг мыши (cursorDeltaX / cursorDeltaY)"),
    CAMERA_POSITION("cameraPosition", "Позиция 3D-камеры в мире"),
    ENTITY_COLOR("entityColor", "Цвет подсветки/отрисовки сущностей"),
    BOUNDING_BOX("boundingBox", "Контроль хитбокса сущности"),
    HAND_ANIMATION("handAnimation", "Анимация взмаха и положения рук"),
    HAND_OFFSET("handOffset", "Смещение и масштаб предметов в руках"),
    SWING_DURATION("swingDuration", "Длительность анимации взмаха руки"),
    HOTBAR_SCROLL("hotbarScroll", "Прокрутка колёсика мыши по хотбару"),
    HANDLED_SCREEN("handledScreen", "Отрисовка поверх открытого контейнера/инвентаря"),
    TEXT("text", "Подмена любого отображаемого текста в клиенте");

    private final String key;
    private final String description;

    ScriptEvent(String key, String description) {
        this.key = key;
        this.description = description;
    }

    public String key() {
        return key;
    }

    public String description() {
        return description;
    }

    public String callbackName() {
        return "on" + Character.toUpperCase(key.charAt(0)) + key.substring(1);
    }

    public static ScriptEvent byKey(String key) {
        if (key == null) {
            return null;
        }
        for (ScriptEvent event : values()) {
            if (event.key.equalsIgnoreCase(key) || event.callbackName().equalsIgnoreCase(key)) {
                return event;
            }
        }
        return null;
    }
}
