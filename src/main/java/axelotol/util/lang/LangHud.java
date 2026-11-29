package axelotol.util.lang;

final class LangHud {

    private LangHud() {}

    static void load() {
        h1();
        h2();
        h3();
        h4();
        h5();
        h6();
    }

    private static void t(String ru, String ua, String en, String pl) {
        LangDict.t(ru, ua, en, pl);
    }

    private static void h1() {
        t("Компас", "Компас", "Compass", "Kompas");
        t("Сессия", "Сесія", "Session", "Sesja");
        t("Пройдено", "Пройдено", "Traveled", "Przebyto");
        t("Нет активных биндов", "Немає активних біндів", "No active binds", "Brak aktywnych skrótów");
        t("Нет активного динамита", "Немає динаміту поруч", "No active dynamite", "Brak aktywnego dynamitu");
        t("Нет эффектов", "Немає ефектів", "No effects", "Brak efektów");
        t("Нет перезарядок", "Немає перезарядок", "No cooldowns", "Brak odnowień");
        t("Пример HUD", "Приклад HUD", "HUD preview", "Podgląd HUD");
        t("Чат: перетащить / ПКМ: настроить", "Чат: перетягнути / ПКМ: налаштувати", "Chat: drag / Right click: customize", "Czat: przeciągnij / PPM: ustawienia");
        t("м", "м", "m", "m");
        t("Друг", "Друг", "Friend", "Znajomy");
        t("Над тобой", "Над тобою", "Overhead", "Nad tobą");
        t("Спереди", "Попереду", "Ahead", "Z przodu");
        t("Сзади", "Позаду", "Behind", "Z tyłu");
        t("Справа спереди", "Праворуч попереду", "Front right", "Z przodu po prawej");
        t("Справа сзади", "Праворуч позаду", "Back right", "Z tyłu po prawej");
        t("Слева спереди", "Ліворуч попереду", "Front left", "Z przodu po lewej");
        t("Слева сзади", "Ліворуч позаду", "Back left", "Z tyłu po lewej");
        t("Высота больше дистанции", "Висота більша за відстань", "Height exceeds range", "Wysokość przekracza zasięg");
        t("Увеличь дистанцию", "Збільш відстань", "Increase the range", "Zwiększ zasięg");
        t("Статус", "Статус", "Status", "Status");
        t("Пинг", "Пінг", "Ping", "Ping");
        t("Время", "Час", "Time", "Czas");
        t("Координаты", "Координати", "Coords", "Koordynaty");
        t("Скорость", "Швидкість", "Speed", "Prędkość");
        t("скопировано", "скопійовано", "copied", "skopiowano");
        t("Дистанция", "Дистанція", "Distance", "Odległość");
        t("Расположение", "Розташування", "Layout", "Układ");
        t("Горизонтально", "Горизонтально", "Horizontal", "Poziomo");
        t("Вертикально", "Вертикально", "Vertical", "Pionowo");
        t("Подсветка износа", "Підсвітка зносу", "Wear glow", "Podświetlenie zużycia");
        t("Проценты", "Відсотки", "Percent", "Procenty");
        t("Пустые слоты", "Порожні слоти", "Empty slots", "Puste sloty");
        t("Очки брони", "Очки броні", "Armor points", "Punkty zbroi");
        t("Кнопки мыши", "Кнопки миші", "Mouse buttons", "Przyciski myszy");
        t("Пробел", "Пробіл", "Space", "Spacja");
        t("Shift и Ctrl", "Shift і Ctrl", "Shift and Ctrl", "Shift i Ctrl");
        t("Полоса времени", "Смуга часу", "Progress bar", "Pasek postępu");
        t("Иконка", "Іконка", "Icon", "Ikona");
        t("Количество", "Кількість", "Count", "Ilość");
        t("Показывать пустую", "Показувати порожню", "Show empty", "Pokaż pustą");
        t("Пусто", "Порожньо", "Empty", "Pusto");
        t("График", "Графік", "Graph", "Wykres");
        t("Подсказки", "Підказки", "Hints", "Podpowiedzi");
    }

    private static void h2() {
        t("Показывать при наводке", "Показувати при наведенні", "Show on hover", "Pokaż przy celowaniu");
        t("Привязка к цели в мире", "Привʼязка до цілі у світі", "Anchor to target in world", "Przypnij do celu w świecie");
        t("Оповещения об интернете", "Оповіщення про інтернет", "Internet alerts", "Alerty internetu");
        t("Слет эффектов", "Злет ефектів", "Effect expiry", "Wygasanie efektów");
        t("Износ брони", "Зношення броні", "Armor wear", "Zużycie zbroi");
        t("Звук оповещения", "Звук оповіщення", "Alert sound", "Dźwięk alertu");
        t("Сообщения Windows", "Повідомлення Windows", "Windows messages", "Wiadomości Windows");
        t("Текст сообщений", "Текст повідомлень", "Message previews", "Podgląd wiadomości");
        t("Новое сообщение", "Нове повідомлення", "New message", "Nowa wiadomość");
        t("Проверить подключение", "Перевірити підключення", "Check connection", "Sprawdź połączenie");
        t("Ожидание уведомлений Windows", "Очікування сповіщень Windows", "Waiting for Windows notifications", "Oczekiwanie na powiadomienia Windows");
        t("Уведомления Windows доступны", "Сповіщення Windows доступні", "Windows notifications are available", "Powiadomienia Windows są dostępne");
        t("Нет доступа к уведомлениям Windows", "Немає доступу до сповіщень Windows", "Cannot access Windows notifications", "Brak dostępu do powiadomień Windows");
        t("Сообщения приложений доступны в Windows", "Повідомлення застосунків доступні у Windows", "App messages are available on Windows", "Wiadomości aplikacji są dostępne w Windows");
        t("Включите уведомления Windows в Discord и Telegram. Автор и текст берутся из превью уведомления.",
                "Увімкніть сповіщення Windows у Discord і Telegram. Автор і текст беруться з прев’ю сповіщення.",
                "Enable Windows notifications in Discord and Telegram. Sender and text come from the notification preview.",
                "Włącz powiadomienia Windows w Discord i Telegram. Nadawca i tekst pochodzą z podglądu powiadomienia.");
        t("Уведомления о свапах", "Повідомлення про свапи", "Swap notifications", "Powiadomienia o swapach");
        t("Вкл", "Увімк", "On", "Wł");
        t("Выкл", "Вимк", "Off", "Wył");
        t("Сила", "Сила", "Strength", "Siła");
        t("Сопротивление", "Опір", "Resistance", "Odporność");
        t("Шлем", "Шолом", "Helmet", "Hełm");
        t("Нагрудник", "Нагрудник", "Chestplate", "Napierśnik");
        t("Поножи", "Штани", "Leggings", "Nogawice");
        t("Ботинки", "Черевики", "Boots", "Buty");
        t("Броня", "Броня", "Armor", "Zbroja");
        t("ЛКМ перенос · ПКМ настройки · привязка к сетке",
                "ЛКМ перенос · ПКМ налаштування · привʼязка до сітки",
                "LMB move · RMB settings · grid snap",
                "LPM przenieś · PPM ustawienia · przyciąganie do siatki");
    }

    private static void h3() {
        t("включён", "увімкнено", "enabled", "włączony");
        t("выключен", "вимкнено", "disabled", "wyłączony");
        t("Переключил на", "Перемкнув на", "Switched to", "Przełączono na");
        t("Расширенный доступ", "Розширений доступ", "Extended access", "Rozszerzony dostęp");
        t("активен", "активний", "active", "aktywny");
        t("тотем", "тотем", "totem", "totem");
        t("Тотем сработал", "Тотем спрацював", "Totem popped", "Totem zadziałał");
        t("осталось", "залишилось", "left", "zostało");
        t("убит", "вбитий", "killed", "zabity");
        t("Соединение потеряно", "Зʼєднання втрачено", "Connection lost", "Utracono połączenie");
        t("Соединение восстановлено", "Зʼєднання відновлено", "Connection restored", "Połączenie przywrócone");
        t("Здесь появляются уведомления", "Тут зʼявляються повідомлення",
                "Notifications appear here", "Tutaj pojawiają się powiadomienia");
        t("Здесь появляются системные оповещения", "Тут зʼявляються системні оповіщення",
                "System alerts appear here", "Tutaj pojawiają się alerty systemowe");
        t("Нет соединения", "Немає зʼєднання", "No connection", "Brak połączenia");
        t("скоро слетит", "скоро злетить", "expiring soon", "wkrótce wygaśnie");
        t("почти сломана", "майже зламана", "almost broken", "prawie zniszczona");
        t("Краш заблокирован", "Краш заблоковано", "Crash blocked", "Crash zablokowany");
        t("Сенса изменена после обучения", "Сенсу змінено після навчання",
                "Sensitivity changed after training", "Czułość zmieniona po treningu");
        t("перезапиши PvP", "перезапиши PvP", "re-record PvP", "nagraj PvP ponownie");
        t("Сенса совпадает", "Сенса збігається", "Sensitivity matches", "Czułość zgodna");
        t("модель валидна", "модель валідна", "model is valid", "model jest poprawny");
    }

    private static void h4() {
        t("тики", "тіки", "ticks", "tiki");
        t("отбор", "відбір", "accept", "wybór");
        t("время", "час", "time", "czas");
        t("эпоха", "епоха", "epoch", "epoka");
        t("расхожд", "розходж", "divergence", "rozbieżność");
        t("стоп", "стоп", "stop", "stop");
        t("точность", "точність", "accuracy", "dokładność");
        t("шаг", "крок", "step", "krok");
        t("стиль", "стиль", "style", "styl");
        t("поколение", "покоління", "generation", "generacja");
        t("данные", "дані", "data", "dane");
        t("модель", "модель", "model", "model");
        t("нет", "немає", "none", "brak");
        t(".neuro stop — завершить запись", ".neuro stop — завершити запис",
                ".neuro stop — finish recording", ".neuro stop — zakończ nagrywanie");
        t("обучение идёт", "навчання триває", "training in progress", "trening w toku");
        t(".neuro record — собрать данные", ".neuro record — зібрати дані",
                ".neuro record — collect data", ".neuro record — zbierz dane");
        t(".neuro train — обучить модель", ".neuro train — навчити модель",
                ".neuro train — train the model", ".neuro train — wytrenuj model");
        t(".neuro train — нет метрик", ".neuro train — немає метрик",
                ".neuro train — no metrics", ".neuro train — brak metryk");
        t("включи Neuro в Aura", "увімкни Neuro в Aura", "enable Neuro in Aura", "włącz Neuro w Aura");
    }

    private static void h5() {
        t("Твой", "Твій", "Yours", "Twój");
        t("Эндер-пёрл", "Ендер-перл", "Ender Pearl", "Perła kresu");
        t("Стрела", "Стріла", "Arrow", "Strzała");
        t("Трезубец", "Тризуб", "Trident", "Trójząb");
        t("Заряд ветра", "Заряд вітру", "Wind Charge", "Ładunek wiatru");
        t("Зелье", "Зілля", "Potion", "Mikstura");
        t("Снежок", "Сніжка", "Snowball", "Śnieżka");
        t("Яйцо", "Яйце", "Egg", "Jajko");
        t("Снаряд", "Снаряд", "Projectile", "Pocisk");
        t("с", "с", "s", "s");
        t("Прицеливание", "Прицілювання", "Aiming", "Celowanie");
        t("Показывать траекторию при замахе или натяжении",
                "Показувати траєкторію при замаху або натягуванні",
                "Show trajectory when aiming or drawing bow",
                "Pokaż trajektorię podczas celowania lub naciągania");
        t("Игроки", "Гравці", "Players", "Gracze");
        t("Для кого строить траекторию прицеливания",
                "Для кого будувати траєкторію прицілювання",
                "Whom to predict aiming trajectory for",
                "Dla kogo przewidywać trajektorię celowania");
        t("Свои", "Свої", "Self", "Własne");
        t("Друзья", "Друзі", "Friends", "Znajomi");
        t("Чужие", "Чужі", "Others", "Obcy");
        t("Объекты и траектории игроков",
                "Обʼєкти та траєкторії гравців",
                "Objects and player trajectories",
                "Obiekty i trajektorie graczy");
        t("Зелья", "Зілля", "Potions", "Mikstury");
        t("Снежки", "Сніжки", "Snowballs", "Śnieżki");
        t("Не бить в инвентаре", "Не бити в інвентарі", "No hit in inventory", "Nie bij w ekwipunku");
        t("Бить в инвентаре", "Бити в інвентарі", "Hit in inventory", "Bij w ekwipunku");
    }

    private static void h6() {
        t("сек", "сек", "sec", "sek");
        t("Трапка", "Трапка", "Trap", "Pułapka");
        t("Взрывная трапка", "Вибухова трапка", "Explosive Trap", "Wybuchowa pułapka");
        t("Ледяная трапка", "Льодяна трапка", "Ice Trap", "Lodowa pułapka");
        t("Огненная трапка", "Вогняна трапка", "Fire Trap", "Ognista pułapka");
        t("Дезориентация", "Дезорієнтація", "Disorientation", "Dezorientacja");
        t("Огненный смерч", "Вогняний смерч", "Fire Swirl", "Ognista trąba");
        t("Явная пыль", "Явний пил", "Revealing Dust", "Ujawniający pył");
        t("Заморозка", "Заморозка", "Frost", "Zamrożenie");
        t("Божья аура", "Божа аура", "Divine Aura", "Boska aura");
        t("Пласт", "Пласт", "Barrier Slab", "Płyta barierowa");
        t("Найден блок", "Знайдено блок", "Block found", "Znaleziono blok");
        t("ЛКМ", "ЛКМ", "LMB", "LPM");
        t("ПКМ", "ПКМ", "RMB", "PPM");
        t("ЛКМ перенос · ПКМ настройки · колесо меняет значение",
                "ЛКМ перенос · ПКМ налаштування · колесо змінює значення",
                "LMB drag · RMB settings · scroll changes value",
                "LPM przeciągnij · PPM ustawienia · scroll zmienia wartość");
        t("верх-лево", "верх-ліво", "top-left", "góra-lewo");
        t("верх", "верх", "top", "góra");
        t("верх-право", "верх-право", "top-right", "góra-prawo");
        t("лево", "ліво", "left", "lewo");
        t("центр", "центр", "center", "środek");
        t("право", "право", "right", "prawo");
        t("низ-лево", "низ-ліво", "bottom-left", "dół-lewo");
        t("низ", "низ", "bottom", "dół");
        t("низ-право", "низ-право", "bottom-right", "dół-prawo");
        t("Раскладка", "Розкладка", "Layout", "Układ");
        t("Сбросить положение", "Скинути положення", "Reset position", "Zresetuj pozycję");
        t("край экрана", "край екрана", "screen edge", "krawędź ekranu");
        t("Слева сверху", "Зліва зверху", "Top-left", "Od góry z lewej");
        t("Сверху", "Зверху", "Top", "Z góry");
        t("Справа сверху", "Справа зверху", "Top-right", "Od góry z prawej");
        t("Слева", "Зліва", "Left", "Z lewej");
        t("Центр", "Центр", "Center", "Środek");
        t("Справа", "Справа", "Right", "Z prawej");
        t("Слева снизу", "Зліва знизу", "Bottom-left", "Od dołu z lewej");
        t("Снизу", "Знизу", "Bottom", "Z dołu");
        t("Справа снизу", "Справа знизу", "Bottom-right", "Od dołu z prawej");
        t("Аукцион", "Аукціон", "Auction", "Aukcja");
        t("ЛУЧШАЯ", "КРАЩА", "BEST", "NAJLEPSZA");
        t("ПРИБЫЛЬ", "ПРИБУТОК", "PROFIT", "ZYSK");
        t("МЕДИАНА", "МЕДІАНА", "MEDIAN", "MEDIANA");
        t("РЫНОК", "РИНОК", "MARKET", "RYNEK");
        t("мин", "мін", "min", "min");
        t("мед", "мед", "med", "med");
        t("макс", "макс", "max", "max");
        t("выборка", "вибірка", "sample", "próbka");
        t("Наведите на лот, чтобы увидеть рынок", "Наведіть на лот, щоб побачити ринок",
                "Hover over a lot to view market", "Najedź na ofertę, aby zobaczyć rynek");
        t("Мало данных по рынку, листайте страницы", "Мало даних про ринок, гортайте сторінки",
                "Not enough market data, browse pages", "Za mało danych rynkowych, przeglądaj strony");
        t("аукцион", "аукціон", "auction", "aukcja");
        t("не аукцион", "не аукціон", "not auction", "nie aukcja");
        t("лотов с ценой:", "лотів з ціною:", "priced lots:", "ofert z ceną:");
        t("порог", "поріг", "threshold", "próg");
        t("подсвечено:", "підсвічено:", "highlighted:", "podświetlono:");
        t("предметов в памяти:", "предметів у памʼяті:", "items in memory:", "przedmiotów w pamięci:");
        t("лотов:", "лотів:", "lots:", "ofert:");
    }
}
