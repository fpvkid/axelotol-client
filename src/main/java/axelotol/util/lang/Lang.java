package axelotol.util.lang;

import java.util.HashMap;
import java.util.Map;

public final class Lang {

    private static final Map<String, String[]> TABLE = new HashMap<>();

    private Lang() {}

    private static void put(String key, String ru, String ua, String en, String pl) {
        TABLE.put(key, new String[]{ru, ua, en, pl});
    }

    public static String t(String key) {
        String[] row = TABLE.get(key);
        if (row == null) return key;
        int index = Language.active().ordinal();
        String value = index < row.length ? row[index] : null;
        return value == null || value.isEmpty() ? row[0] : value;
    }

    static {
        put("view.modules", "Модули", "Модулі", "Modules", "Moduły");
        put("view.cosmetics", "Косметика", "Косметика", "Cosmetics", "Kosmetyki");
        put("view.manager", "Менеджер", "Менеджер", "Manager", "Menedżer");

        put("cat.all", "Все", "Всі", "All", "Wszystkie");
        put("cat.combat", "Бой", "Бій", "Combat", "Walka");
        put("cat.pve", "PVE", "PVE", "PVE", "PVE");
        put("cat.movement", "Движение", "Рух", "Movement", "Ruch");
        put("cat.render", "Визуал", "Візуал", "Render", "Wizual");
        put("cat.player", "Игрок", "Гравець", "Player", "Gracz");
        put("cat.party", "Пати", "Паті", "Party", "Drużyna");
        put("cat.misc", "Разное", "Різне", "Misc", "Różne");
        put("cat.theme", "Тема", "Тема", "Theme", "Motyw");
        put("cat.macros", "Макросы", "Макроси", "Macros", "Makra");
        put("cat.waypoints", "Вейпоинты", "Вейпоінти", "Waypoints", "Waypointy");
        put("cat.accessories", "Аксессуары", "Аксесуари", "Accessories", "Akcesoria");
        put("cat.knives", "Ножи", "Ножі", "Knives", "Noże");
        put("cat.capes", "Плащи", "Плащі", "Capes", "Peleryny");
        put("cat.pets", "Питомцы", "Улюбленці", "Pets", "Zwierzaki");

        put("rail.favorites", "Избранное", "Обране", "Favorites", "Ulubione");
        put("rail.tools", "Утилиты", "Утиліти", "Tools", "Narzędzia");
        put("rail.modules", "Функции", "Функції", "Modules", "Funkcje");
        put("rail.cosmetics", "Косметика", "Косметика", "Cosmetics", "Kosmetyki");
        put("rail.sections", "Разделы", "Розділи", "Sections", "Sekcje");

        put("page.themes", "Темы интерфейса", "Теми інтерфейсу", "Interface themes", "Motywy interfejsu");
        put("page.themes.hint", "Палитра GUI, HUD и уведомлений", "Палітра GUI, HUD та повідомлень",
                "Palette for GUI, HUD and notifications", "Paleta GUI, HUD i powiadomień");
        put("page.party", "Отряд", "Загін", "Party", "Drużyna");
        put("page.party.hint", "Создай группу или войди по PIN", "Створи групу або увійди за PIN",
                "Create a party or join by PIN", "Utwórz drużynę lub wejdź przez PIN");

        put("tab.overview", "Обзор", "Огляд", "Overview", "Przegląd");
        put("tab.configs", "Профили", "Профілі", "Profiles", "Profile");
        put("tab.scripts", "Скрипты", "Скрипти", "Scripts", "Skrypty");
        put("tab.studio", "Текстуры", "Текстури", "Textures", "Tekstury");
        put("tab.party", "Пати", "Паті", "Party", "Party");
        put("tab.theme", "Тема", "Тема", "Theme", "Motyw");
        put("tab.neural", "Нейросеть", "Нейромережа", "Neural", "Sieć");
        put("tab.cloud", "Облако", "Хмара", "Cloud", "Chmura");
        put("tab.chat", "Чат", "Чат", "Chat", "Czat");
        put("tab.settings", "Настройки", "Налаштування", "Settings", "Ustawienia");

        put("manager.overview", "Состояние клиента и быстрые действия", "Стан клієнта та швидкі дії", "Client status and quick actions", "Stan klienta i szybkie akcje");
        put("manager.configs", "Сохраняй и переключай настройки", "Зберігай і перемикай налаштування", "Save and switch your setup", "Zapisuj i zmieniaj ustawienia");
        put("manager.scripts", "Свои модули и редактор кода", "Власні модулі та редактор коду", "Custom modules and code editor", "Własne moduły i edytor kodu");
        put("manager.studio", "Рисуй прицел и меняй любые текстуры игры", "Малюй приціл і змінюй будь-які текстури гри", "Draw crosshair and edit any game texture", "Rysuj celownik i edytuj dowolne tekstury gry");
        put("manager.party", "Группа, пинги и общий фокус", "Група, пінги та спільний фокус", "Group, pings and shared focus", "Grupa, pingi i wspólny cel");
        put("manager.theme", "Цвета интерфейса и HUD", "Кольори інтерфейсу та HUD", "Interface and HUD colors", "Kolory interfejsu i HUD");
        put("overview.modules", "Модули", "Модулі", "Modules", "Moduły");
        put("overview.profile", "Профиль", "Профіль", "Profile", "Profil");
        put("overview.scripts", "Скрипты", "Скрипти", "Scripts", "Skrypty");
        put("overview.cloud", "Облако", "Хмара", "Cloud", "Chmura");
        put("overview.none", "Нет", "Немає", "None", "Brak");
        put("overview.active", "Включено сейчас", "Увімкнено зараз", "Running now", "Włączone teraz");
        put("overview.idle", "Ни один модуль не включён", "Жоден модуль не увімкнено", "No modules running", "Żaden moduł nie działa");
        put("overview.actions", "Быстрые действия", "Швидкі дії", "Quick actions", "Szybkie akcje");
        put("overview.save", "Сохранить профиль", "Зберегти профіль", "Save profile", "Zapisz profil");
        put("overview.session", "Сессия", "Сесія", "Session", "Sesja");
        put("cloud.locked", "Облако закрыто", "Хмара закрита", "Cloud is locked", "Chmura zablokowana");
        put("cloud.locked.hint", "Войди в аккаунт Axelotol, облако откроется само", "Увійди в акаунт Axelotol, хмара відкриється сама",
                "Sign in to Axelotol and the cloud opens by itself", "Zaloguj się do Axelotol, chmura otworzy się sama");
        put("cloud.state.busy", "Синхронизация…", "Синхронізація…", "Syncing…", "Synchronizacja…");
        put("cloud.state.synced", "Копия в облаке", "Копія в хмарі", "Backup in the cloud", "Kopia w chmurze");
        put("cloud.state.empty", "Копии пока нет", "Копії поки немає", "No backup yet", "Brak kopii");
        put("cloud.state.empty.hint", "Нажми «Сохранить», чтобы сделать первую копию", "Натисни «Зберегти», щоб зробити першу копію",
                "Press Save to make the first backup", "Naciśnij Zapisz, aby zrobić pierwszą kopię");
        put("cloud.refresh", "Обновить данные облака", "Оновити дані хмари", "Refresh cloud data", "Odśwież dane chmury");
        put("cloud.switch", "Выйти из аккаунта", "Вийти з акаунта", "Sign out", "Wyloguj się");
        put("cloud.save", "Сохранить", "Зберегти", "Save", "Zapisz");
        put("cloud.busy", "Обработка…", "Обробка…", "Working…", "Przetwarzanie…");
        put("cloud.restore", "Восстановить", "Відновити", "Restore", "Przywróć");
        put("cloud.mode", "При восстановлении", "При відновленні", "On restore", "Przy przywracaniu");
        put("cloud.merge", "Объединить", "Об'єднати", "Merge", "Scal");
        put("cloud.replace", "Заменить", "Замінити", "Replace", "Zastąp");
        put("cloud.merge.hint", "Новые локальные файлы остаются, совпадающие обновляются", "Нові локальні файли лишаються, однакові оновлюються",
                "New local files stay, matching ones are updated", "Nowe pliki lokalne zostają, pasujące są aktualizowane");
        put("cloud.replace.hint", "Локальные файлы выбранных разделов заменятся копией", "Локальні файли вибраних розділів заміняться копією",
                "Local files of the selected sections are replaced by the backup", "Pliki lokalne wybranych sekcji zostaną zastąpione kopią");
        put("cloud.sections", "Что синхронизировать", "Що синхронізувати", "What to sync", "Co synchronizować");
        put("cloud.all", "Все", "Усі", "All", "Wszystko");
        put("cloud.none", "Сброс", "Скинути", "None", "Nic");
        put("cloud.section.none", "Нет в облаке", "Немає в хмарі", "Not in the cloud", "Brak w chmurze");
        put("cloud.tools", "Инструменты", "Інструменти", "Tools", "Narzędzia");
        put("cloud.explorer", "Проводник", "Провідник", "Explorer", "Eksplorator");
        put("cloud.explorer.hint", "Файлы облака, превью, ревизии и откат", "Файли хмари, превʼю, ревізії та відкат",
                "Cloud files, previews, revisions and rollback", "Pliki w chmurze, podgląd, wersje i przywracanie");
        put("cloud.catalog", "Каталог", "Каталог", "Catalog", "Katalog");
        put("cloud.catalog.hint", "Публичные конфиги, оценки и импорт", "Публічні конфіги, оцінки та імпорт",
                "Public configs, ratings and import", "Publiczne konfiguracje, oceny i import");
        put("cloud.code", "Код копии", "Код копії", "Backup code", "Kod kopii");
        put("cloud.code.hint", "NX-код твоей копии для друга", "NX-код твоєї копії для друга", "NX code of your backup for a friend", "Kod NX twojej kopii dla znajomego");
        put("cloud.sec.profiles", "Профили", "Профілі", "Profiles", "Profile");
        put("cloud.sec.profiles.hint", "Текущий и все сохранённые конфиги", "Поточний і всі збережені конфіги", "Current and all saved configs", "Bieżąca i wszystkie zapisane konfiguracje");
        put("cloud.sec.interface", "GUI и HUD", "GUI і HUD", "GUI and HUD", "GUI i HUD");
        put("cloud.sec.interface.hint", "Позиции HUD, избранное и раскладка GUI", "Позиції HUD, обране та розкладка GUI", "HUD positions, favorites and GUI layout", "Pozycje HUD, ulubione i układ GUI");
        put("cloud.sec.social", "Списки", "Списки", "Lists", "Listy");
        put("cloud.sec.social.hint", "Друзья и staff", "Друзі та staff", "Friends and staff", "Znajomi i staff");
        put("cloud.sec.binds", "Бинды", "Бінди", "Binds", "Klawisze");
        put("cloud.sec.binds.hint", "Клавиши клиента", "Клавіші клієнта", "Client keys", "Klawisze klienta");
        put("cloud.sec.tools", "Инструменты", "Інструменти", "Tools", "Narzędzia");
        put("cloud.sec.tools.hint", "Макросы, точки, BlockESP и префикс", "Макроси, точки, BlockESP і префікс", "Macros, waypoints, BlockESP and prefix", "Makra, punkty, BlockESP i prefiks");
        put("cloud.sec.scripts", "Скрипты", "Скрипти", "Scripts", "Skrypty");
        put("cloud.sec.scripts.hint", "JS-скрипты и отключённые сценарии", "JS-скрипти та вимкнені сценарії", "JS scripts and disabled ones", "Skrypty JS i wyłączone");
        put("cloud.sec.ml_ac", "Neuro", "Neuro", "Neuro", "Neuro");
        put("cloud.sec.ml_ac.hint", "Датасет, модель и корпус", "Датасет, модель і корпус", "Dataset, model and corpus", "Zbiór danych, model i korpus");
        put("cloud.sec.autobuy", "Автобай", "Автобай", "Autobuy", "Autozakup");
        put("cloud.sec.autobuy.hint", "Наборы автопокупки", "Набори автокупівлі", "Autobuy sets", "Zestawy autozakupu");
        put("cloud.sec.vanilla", "Minecraft", "Minecraft", "Minecraft", "Minecraft");
        put("cloud.sec.vanilla.hint", "Настройки options.txt", "Налаштування options.txt", "options.txt settings", "Ustawienia options.txt");
        put("neural.recording", "Запись датасета", "Запис датасету", "Recording dataset", "Nagrywanie danych");
        put("neural.training", "Обучение модели", "Навчання моделі", "Training model", "Trening modelu");
        put("neural.ready", "Модель готова", "Модель готова", "Model ready", "Model gotowy");
        put("neural.idle", "Ожидание", "Очікування", "Idle", "Bezczynny");
        put("neural.step.record", "Запись", "Запис", "Record", "Nagranie");
        put("neural.step.train", "Обучение", "Навчання", "Train", "Trening");
        put("neural.step.model", "Модель", "Модель", "Model", "Model");
        put("neural.record", "Начать запись", "Почати запис", "Start recording", "Nagrywaj");
        put("neural.stop", "Стоп записи", "Зупинити запис", "Stop recording", "Zatrzymaj");
        put("neural.train", "Обучить", "Навчити", "Train", "Trenuj");
        put("neural.cancel", "Отменить", "Скасувати", "Cancel", "Anuluj");
        put("neural.reset", "Сброс датасета", "Скинути датасет", "Reset dataset", "Wyczyść dane");
        put("script.name", "Имя скрипта…", "Ім'я скрипта…", "Script name…", "Nazwa skryptu…");
        put("script.folder", "Папка", "Папка", "Folder", "Folder");
        put("script.folder.hint", "Открыть папку Axelotol/scripts", "Відкрити папку Axelotol/scripts", "Open the Axelotol/scripts folder", "Otwórz folder Axelotol/scripts");
        put("script.docs", "Доки", "Доки", "Docs", "Dokumentacja");
        put("script.docs.hint", "Документация API: Axelotol/scripts/docs", "Документація API: Axelotol/scripts/docs", "API docs: Axelotol/scripts/docs", "Dokumentacja API: Axelotol/scripts/docs");
        put("script.console.idle", "Консоль пуста · вывод print() и ошибки появятся здесь", "Консоль порожня · вивід print() і помилки зʼявляться тут",
                "Console is empty · print() output and errors show up here", "Konsola pusta · wyjście print() i błędy pojawią się tutaj");
        put("script.state.off", "выключен", "вимкнено", "off", "wyłączony");
        put("script.state.error", "ошибка", "помилка", "error", "błąd");
        put("script.state.live", "работает", "працює", "running", "działa");
        put("script.state.ready", "готов", "готовий", "ready", "gotowy");
        put("script.code", "Открыть в редакторе", "Відкрити в редакторі", "Open in editor", "Otwórz w edytorze");
        put("script.reload", "Перечитать файл", "Перечитати файл", "Reload the file", "Wczytaj ponownie");
        put("script.disable", "Выключить скрипт", "Вимкнути скрипт", "Disable the script", "Wyłącz skrypt");
        put("script.enable", "Включить скрипт", "Увімкнути скрипт", "Enable the script", "Włącz skrypt");
        put("script.delete", "Удалить скрипт", "Видалити скрипт", "Delete the script", "Usuń skrypt");
        put("manager.neural", "Записи, обучение и модели", "Записи, навчання та моделі", "Recordings, training and models", "Nagrania, trening i modele");
        put("manager.cloud", "Резервная копия и каталог", "Резервна копія та каталог", "Backup and catalog", "Kopia zapasowa i katalog");
        put("manager.chat", "Общение с игроками Axelotol", "Спілкування з гравцями Axelotol", "Talk to Axelotol players", "Rozmawiaj z graczami Axelotol");
        put("manager.settings", "Интерфейс клиента", "Інтерфейс клієнта", "Client interface", "Interfejs klienta");
        put("manager.search", "Найти в разделе", "Знайти в розділі", "Search this section", "Szukaj w sekcji");
        put("manager.backup", "Резервная копия", "Резервна копія", "Backup", "Kopia zapasowa");
        put("manager.catalog", "Открыть каталог", "Відкрити каталог", "Open catalog", "Otwórz katalog");
        put("manager.assigned", "назначено", "призначено", "assigned", "przypisano");
        put("manager.bind.hint", "Нажми на клавишу, чтобы изменить", "Натисни клавішу, щоб змінити", "Click a key to change it", "Kliknij klawisz, aby zmienić");
        put("manager.bind.clear", "Сбросить бинд", "Скинути бінд", "Clear bind", "Usuń skrót");
        put("manager.profile.apply", "Применить профиль", "Застосувати профіль", "Apply profile", "Zastosuj profil");
        put("manager.profile.save", "Сохранить текущие настройки", "Зберегти поточні налаштування", "Save current settings", "Zapisz bieżące ustawienia");
        put("manager.profile.copy", "Создать копию", "Створити копію", "Duplicate profile", "Duplikuj profil");
        put("manager.profile.delete", "Удалить профиль", "Видалити профіль", "Delete profile", "Usuń profil");
        put("manager.empty.configs", "Введи имя выше и сохрани первый профиль", "Введи ім'я вище та збережи перший профіль", "Name and save your first profile above", "Nazwij i zapisz pierwszy profil powyżej");
        put("manager.empty.scripts", "Создай скрипт или открой доки (Axelotol/scripts/docs)", "Створи скрипт або відкрий доки (Axelotol/scripts/docs)", "Create a script or view docs (Axelotol/scripts/docs)", "Utwórz skrypt lub zobacz dokumentację (Axelotol/scripts/docs)");
        put("manager.empty.friends", "Добавь ник игрока через поле выше", "Додай нік гравця через поле вище", "Add a player using the field above", "Dodaj gracza za pomocą pola powyżej");
        put("manager.empty.staff", "Добавь ник, чтобы видеть игрока в HUD", "Додай нік, щоб бачити гравця в HUD", "Add a name to track the player in your HUD", "Dodaj nick, aby śledzić gracza w HUD");
        put("manager.empty.binds", "Модули появятся после загрузки клиента", "Модулі з'являться після завантаження клієнта", "Modules appear once the client has loaded", "Moduły pojawią się po załadowaniu klienta");

        put("common.empty", "Пусто", "Пусто", "Empty", "Pusto");
        put("common.add", "Добавить", "Додати", "Add", "Dodaj");
        put("common.clear", "Очистить", "Очистити", "Clear", "Wyczyść");
        put("common.create", "Создать", "Створити", "Create", "Utwórz");
        put("common.open", "Открыть", "Відкрити", "Open", "Otwórz");
        put("common.bind", "Бинд", "Бінд", "Bind", "Bind");
        put("common.none", "Нет", "Немає", "None", "Brak");
        put("common.search", "Поиск", "Пошук", "Search", "Szukaj");
        put("search.placeholder", "Название функции", "Назва функції", "Module name", "Nazwa modułu");
        put("search.results", "Результаты поиска", "Результати пошуку", "Search results", "Wyniki wyszukiwania");
        put("common.nothing", "Ничего", "Нічого", "Nothing", "Nic");
        put("common.all", "Все", "Усі", "All", "Wszystko");
        put("common.of", "из", "з", "of", "z");
        put("panel.no.settings", "Нет настроек", "Немає налаштувань", "No settings", "Brak ustawień");
        put("panel.reset", "Сбросить настройки модуля", "Скинути налаштування модуля", "Reset module settings", "Resetuj ustawienia modułu");
        put("search.param", "Параметр: ", "Параметр: ", "Setting: ", "Parametr: ");
        put("module.on", "Включено", "Увімкнено", "Enabled", "Włączone");
        put("module.off", "Выключено", "Вимкнено", "Disabled", "Wyłączone");
        put("preview.cape.none", "Плащ не выбран", "Плащ не вибрано", "No cape selected", "Nie wybrano peleryny");
        put("preview.cape.disabled", "Предпросмотр · модуль выключен", "Перегляд · модуль вимкнено",
                "Preview · module disabled", "Podgląd · moduł wyłączony");
        put("theme.group.dark", "Тёмные", "Темні", "Dark", "Ciemne");
        put("theme.group.light", "Светлые", "Світлі", "Light", "Jasne");
        put("theme.light", "Светлая", "Світла", "Light", "Jasny");
        put("theme.custom", "Настроить свои цвета", "Налаштувати свої кольори", "Customize colors", "Dostosuj kolory");
        put("theme.note.Mica", "Графит и голубой", "Графіт і блакитний", "Graphite and blue", "Grafit i błękit");
        put("theme.note.Basalt", "Тёплый серый и песочный", "Теплий сірий і пісочний", "Warm gray and sand", "Ciepła szarość i piasek");
        put("theme.note.Fjord", "Глубокий сине-зелёный", "Глибокий синьо-зелений", "Deep blue-green", "Głęboki morski");
        put("theme.note.Heather", "Слива и сиреневый", "Слива і бузковий", "Plum and lilac", "Śliwka i lilia");
        put("theme.note.Cinder", "Тёмный бордо и розовый", "Темний бордо і рожевий", "Burgundy and rose", "Bordo i róż");
        put("theme.note.Olive", "Оливковый и шалфей", "Оливковий і шавлія", "Olive and sage", "Oliwka i szałwia");
        put("theme.note.Chalk", "Светлый серый и синий", "Світлий сірий і синій", "Cool white and blue", "Jasna szarość i błękit");
        put("theme.note.Linen", "Молочный и карамельный", "Молочний і карамельний", "Cream and caramel", "Krem i karmel");
        put("theme.note.Opal", "Светлая мята и нефрит", "Світла м’ята і нефрит", "Pale mint and jade", "Jasna mięta i jadeit");
        put("theme.note.Obsidian", "Чёрный и серебристый", "Чорний і сріблястий", "Black and silver", "Czerń i srebro");
        put("theme.note.Sakura", "Ночь и нежный розовый", "Ніч і ніжний рожевий", "Night and soft sakura", "Noc i róż wiśni");
        put("theme.note.Cyberpunk", "Неон и глубокий синий", "Неон і глибокий синій", "Cyan neon and navy", "Neon i głęboki granat");
        put("theme.note.Crimson", "Алый и тёмный гранат", "Алий і темний гранат", "Crimson and garnet", "Karmazyn i granat");
        put("theme.note.Emerald", "Изумруд и тёмный мох", "Смарагд і темний мох", "Emerald and deep moss", "Szmaragd i mech");
        put("theme.note.Amber", "Золото и тёплый уголь", "Золото й тепле вугілля", "Amber gold and charcoal", "Bursztyn i węgiel");
        put("theme.note.Nebula", "Космос и лаванда", "Космос і лаванда", "Deep space and violet", "Kosmos i fiolet");
        put("theme.note.Pearl", "Светлый жемчуг и индиго", "Світлі перли й індиго", "Light pearl and indigo", "Jasna perła i indygo");
        put("preview.controls", "ЛКМ: вращать · ПКМ: сброс", "ЛКМ: обертати · ПКМ: скинути",
                "LMB: rotate · RMB: reset", "LPM: obrót · PPM: reset");
        put("preview.drag", "Зажми ЛКМ и тяни для вращения. ПКМ сбросит ракурс.",
                "Затисни ЛКМ і тягни для обертання. ПКМ скине ракурс.",
                "Hold LMB and drag to rotate. RMB resets the view.", "Przytrzymaj LPM i przeciągnij, aby obracać. PPM resetuje widok.");
        put("preview.reset", "Сбросить ракурс · ПКМ", "Скинути ракурс · ПКМ", "Reset view · RMB", "Resetuj widok · PPM");
        put("preview.unavailable", "Предпросмотр игрока недоступен", "Перегляд гравця недоступний",
                "Player preview unavailable", "Podgląd gracza niedostępny");
        put("preview.idle", "Покой", "Спокій", "Idle", "Spoczynek");
        put("preview.moving", "Движение", "Рух", "Moving", "Ruch");
        put("preview.hit", "Попадание", "Влучання", "Hit", "Trafienie");
        put("preview.solo", "Один игрок", "Один гравець", "One player", "Jeden gracz");
        put("preview.group", "Группа", "Група", "Group", "Grupa");
        put("preview.above", "Над тобой", "Над тобою", "Above you", "Nad tobą");
        put("bind.wait", "Жду клавишу", "Чекаю клавішу", "Waiting for a key", "Czekam na klawisz");
        put("bind.tip", "Бинд · СКМ по карточке", "Бінд · СКМ по картці", "Bind · MMB on the card", "Bind · ŚPM na karcie");
        put("fav.add", "В избранное", "В обране", "Add to favorites", "Do ulubionych");
        put("fav.remove", "Убрать из избранного", "Прибрати з обраного", "Remove from favorites", "Usuń z ulubionych");

        put("swap.editor.hint", "Выбери слот, затем предмет", "Обери слот, потім предмет",
                "Pick a slot, then an item", "Wybierz slot, potem przedmiot");
        put("swap.editor.title", "Предметы для быстрого доступа", "Предмети для швидкого доступу",
                "Items for quick access", "Przedmioty do szybkiego dostępu");
        put("swap.wheel.title", "Колесо свапа", "Колесо свапу", "Swap wheel", "Koło zamiany");
        put("swap.add.hint", "Нажми на предмет в списке", "Натисни на предмет у списку",
                "Click an item in the list", "Kliknij przedmiot na liście");
        put("swap.save.hint", "Ctrl+S: сохранить", "Ctrl+S: зберегти", "Ctrl+S: save", "Ctrl+S: zapisz");
        put("swap.slots", "Слоты колеса", "Слоти колеса", "Wheel slots", "Sloty koła");
        put("swap.slot", "Слот", "Слот", "Slot", "Slot");
        put("swap.empty.slot", "Пустой слот", "Порожній слот", "Empty slot", "Pusty slot");
        put("swap.inventory", "Инвентарь", "Інвентар", "Inventory", "Ekwipunek");
        put("swap.catalog", "Все предметы", "Усі предмети", "All items", "Wszystkie");
        put("swap.refresh", "Обновить", "Оновити", "Refresh", "Odśwież");
        put("swap.search", "Название или ID предмета", "Назва або ID предмета", "Item name or ID", "Nazwa lub ID przedmiotu");
        put("swap.search.empty", "Попробуй другое название или ID", "Спробуй іншу назву або ID", "Try another name or ID", "Spróbuj innej nazwy lub ID");
        put("swap.inventory.empty", "Выбери предмет из каталога", "Обери предмет із каталогу", "Choose an item from All items", "Wybierz przedmiot z katalogu");
        put("swap.available", "В наличии:", "У наявності:", "Available:", "Dostępne:");
        put("swap.missing", "Нет в инвентаре", "Немає в інвентарі", "Not in inventory", "Brak w ekwipunku");
        put("swap.in.hand", "Уже в левой руке", "Вже в лівій руці", "Already in offhand", "Już w drugiej ręce");
        put("swap.hand", "Левая рука", "Ліва рука", "Offhand", "Druga ręka");
        put("swap.quick", "Быстрый", "Швидкий", "Quick swap", "Szybka zmiana");
        put("swap.make.quick", "Быстрое нажатие", "Швидке натискання", "Use for quick tap", "Szybkie naciśnięcie");
        put("swap.tap", "Короткое нажатие кнопки свапа", "Коротке натискання кнопки свапу", "Tap the swap key to equip", "Krótkie naciśnięcie klawisza zmiany");
        put("swap.remove", "Убрать", "Прибрати", "Remove", "Usuń");
        put("swap.clear.all", "Очистить колесо", "Очистити колесо", "Clear wheel", "Wyczyść koło");
        put("swap.undo", "Шаг назад", "Крок назад", "Undo", "Cofnij");
        put("swap.redo", "Повтор", "Повтор", "Redo", "Ponów");
        put("swap.presets", "Наборы", "Набори", "Presets", "Zestawy");
        put("swap.anarchy", "Анархия", "Анархія", "Anarchy", "Anarchia");
        put("swap.crystals", "Кристаллы", "Кристали", "Crystals", "Kryształy");
        put("swap.pvp", "ПВП", "ПВП", "PvP", "PvP");
        put("swap.pending", "Изменения ещё не сохранены", "Зміни ще не збережено", "Changes not saved yet", "Zmiany nie są zapisane");
        put("swap.keys", "Ctrl+Z: отмена шага · Ctrl+Y: повтор", "Ctrl+Z: скасувати крок · Ctrl+Y: повтор",
                "Ctrl+Z: undo · Ctrl+Y: redo", "Ctrl+Z: cofnij · Ctrl+Y: ponów");
        put("swap.cancel", "Отмена", "Скасувати", "Cancel", "Anuluj");
        put("swap.save", "Сохранить", "Зберегти", "Save", "Zapisz");
        put("swap.save.failed", "Не удалось сохранить. Попробуй ещё раз", "Не вдалося зберегти. Спробуй ще раз",
                "Could not save. Try again", "Nie udało się zapisać. Spróbuj ponownie");
        put("swap.pick", "Выбери предмет", "Обери предмет", "Choose an item", "Wybierz przedmiot");
        put("swap.release", "Отпусти клавишу или нажми ЛКМ", "Відпусти клавішу або натисни ЛКМ",
                "Release the key or left-click", "Puść klawisz lub kliknij LPM");
        put("swap.release.hint", "В центре выбор отменяется", "У центрі вибір скасовується", "Return to center to cancel", "Wróć do środka, aby anulować");
        put("swap.wheel.keys", "1–8: выбрать · Колесо: листать · Esc: отмена", "1–8: обрати · Колесо: гортати · Esc: скасувати",
                "1–8: equip · Scroll: select · Esc: cancel", "1–8: wybierz · Kółko: przewiń · Esc: anuluj");

        put("settings.language", "Язык клиента", "Мова клієнта", "Client language", "Język klienta");
        put("settings.language.hint", "Язык интерфейса GUI и HUD",
                "Мова інтерфейсу GUI та HUD", "GUI and HUD interface language",
                "Język interfejsu GUI i HUD");
        put("settings.motion", "Меньше движения", "Менше руху", "Reduced motion", "Mniej ruchu");
        put("settings.motion.hint", "Спокойные переходы и неподвижный фон меню", "Спокійні переходи та нерухомий фон меню", "Gentler transitions and a still menu background", "Spokojne przejścia i nieruchome tło menu");
        put("settings.performance", "Производительность", "Продуктивність", "Performance", "Wydajność");
        put("settings.blur.gui", "Размытие в меню", "Розмиття в меню", "Menu blur", "Rozmycie w menu");
        put("settings.blur.gui.hint", "Матовое стекло под окном GUI и главным меню", "Матове скло під вікном GUI та головним меню",
                "Frosted glass behind the GUI window and main menu", "Matowe szkło pod oknem GUI i menu głównym");
        put("settings.blur.hud", "Размытие HUD", "Розмиття HUD", "HUD blur", "Rozmycie HUD");
        put("settings.blur.hud.hint", "Стекло под плашками HUD. Выключи для прироста FPS", "Скло під плашками HUD. Вимкни для приросту FPS",
                "Glass behind HUD panels. Turn off for more FPS", "Szkło pod panelami HUD. Wyłącz dla większej liczby FPS");
        put("settings.shadows", "Мягкие тени", "М'які тіні", "Soft shadows", "Miękkie cienie");
        put("settings.shadows.hint", "Тени под окнами, плашками и клавишами", "Тіні під вікнами, плашками та клавішами",
                "Shadows under windows, panels and keys", "Cienie pod oknami, panelami i klawiszami");
        put("settings.hud", "HUD", "HUD", "HUD", "HUD");
        put("settings.client", "Клиент", "Клієнт", "Client", "Klient");
        put("settings.key.gui", "Клавиша меню", "Клавіша меню", "Menu key", "Klawisz menu");
        put("settings.key.gui.hint", "Нажми на клавишу справа, затем на новую", "Натисни на клавішу праворуч, потім на нову",
                "Click the key on the right, then press a new one", "Kliknij klawisz po prawej, potem naciśnij nowy");
        put("settings.key.done", "Меню открывается на", "Меню відкривається на", "Menu opens on", "Menu otwiera się na");
        put("settings.prefix", "Префикс команд", "Префікс команд", "Command prefix", "Prefiks komend");
        put("settings.prefix.hint", "До 4 символов без пробела, Enter чтобы применить", "До 4 символів без пробілу, Enter щоб застосувати",
                "Up to 4 characters, no spaces, Enter to apply", "Do 4 znaków bez spacji, Enter aby zastosować");
        put("settings.prefix.bad", "Префикс: 1-4 символа без пробела", "Префікс: 1-4 символи без пробілу",
                "Prefix: 1-4 characters, no spaces", "Prefiks: 1-4 znaki bez spacji");
        put("settings.prefix.done", "Префикс команд:", "Префікс команд:", "Command prefix:", "Prefiks komend:");
        put("settings.hud.reset", "Сбросить элементы HUD", "Скинути елементи HUD", "Reset HUD elements", "Resetuj elementy HUD");
        put("settings.hud.reset.hint", "Позиции, масштаб, прозрачность и опции всех элементов", "Позиції, масштаб, прозорість та опції всіх елементів",
                "Positions, scale, opacity and options of every element", "Pozycje, skala, przezroczystość i opcje wszystkich elementów");
        put("settings.hud.action", "Сбросить", "Скинути", "Reset", "Resetuj");
        put("settings.hud.confirm", "Точно?", "Точно?", "Sure?", "Na pewno?");
        put("settings.hud.again", "Нажми ещё раз для сброса HUD", "Натисни ще раз для скидання HUD", "Click again to reset the HUD", "Kliknij ponownie, aby zresetować HUD");
        put("settings.hud.done", "HUD сброшен", "HUD скинуто", "HUD reset", "HUD zresetowany");
        put("lang.ru", "Русский", "Російська", "Russian", "Rosyjski");
        put("lang.ua", "Українська", "Українська", "Ukrainian", "Ukraiński");
        put("lang.en", "English", "English", "English", "Angielski");
        put("lang.pl", "Polski", "Polski", "Polish", "Polski");
        put("fav.empty", "Нет избранных", "Немає обраного", "No favorites", "Brak ulubionych");
        put("fav.empty.hint", "Отметь модуль звёздочкой", "Познач модуль зіркою",
                "Star a module to pin it", "Oznacz moduł gwiazdką");
        put("cat.empty", "Категория пуста", "Категорія порожня", "Category is empty", "Kategoria jest pusta");
        put("cat.empty.hint", "Выбери другую вкладку", "Обери іншу вкладку",
                "Pick another tab", "Wybierz inną zakładkę");
        put("bind.none", "Нет", "Немає", "None", "Brak");
        put("bind.scroll.up", "Колесо вверх", "Колесо вгору", "Scroll up", "Kółko w górę");
        put("bind.scroll.down", "Колесо вниз", "Колесо вниз", "Scroll down", "Kółko w dół");
        put("bind.middle", "СКМ", "СКМ", "MMB", "ŚPM");

        put("bind.prompt", "Нажми клавишу для", "Натисни клавішу для", "Press a key for", "Naciśnij klawisz dla");
        put("bind.prompt.plain", "Нажми клавишу для бинда", "Натисни клавішу для бінда",
                "Press a key to bind", "Naciśnij klawisz by przypisać");
        put("bind.hint", "Esc отмена · Del сброс", "Esc скасувати · Del скинути",
                "Esc cancel · Del reset", "Esc anuluj · Del reset");
        put("bind.priority", "%s: приоритет у функции «%s». Действия Minecraft «%s» не сработают при этом сочетании.",
                "%s: пріоритет у функції «%s». Дії Minecraft «%s» не спрацюють із цим поєднанням.",
                "%s: module \"%s\" takes priority. Minecraft actions \"%s\" will not run with this combination.",
                "%s: funkcja „%s” ma priorytet. Działania Minecraft „%s” nie zadziałają przy tej kombinacji.");

        put("modules.empty", "Ничего не найдено", "Нічого не знайдено", "Nothing found", "Nic nie znaleziono");
        put("modules.empty.hint", "Измени запрос или сбрось фильтры", "Змінь запит або скинь фільтри",
                "Change the query or reset filters", "Zmień zapytanie lub zresetuj filtry");
        put("panel.empty", "Выбери модуль", "Обери модуль", "Pick a module", "Wybierz moduł");
        put("panel.noSettings", "Без настроек", "Без налаштувань", "No settings", "Bez ustawień");

        put("chat.login", "Войди в Axelotol, чтобы писать в чат", "Увійди в Axelotol, щоб писати в чат", "Sign in to Axelotol to chat", "Zaloguj się do Axelotol, aby pisać");
        put("chat.sending", "Отправляю…", "Надсилаю…", "Sending…", "Wysyłanie…");
        put("chat.unignore", "Снять игнор", "Зняти ігнор", "Unmute", "Wyłącz wyciszenie");
        put("party.connection.login", "Войди в Axelotol для сетевой пати", "Увійди в Axelotol для мережевого паті", "Sign in to Axelotol for online parties", "Zaloguj się do Axelotol, aby grać w drużynie");
        put("party.connection.wait", "Подключение к серверу…", "Підключення до сервера…", "Connecting to the server…", "Łączenie z serwerem…");
        put("party.connection.live", "На связи", "На зв'язку", "Connected", "Połączono");
        put("party.connection.update", "Нужно обновить сервер пати", "Потрібно оновити сервер паті", "Party server update required", "Wymagana aktualizacja serwera drużyny");
        put("party.connection.poll", "На связи · обновление каждые 3 с", "На зв'язку · оновлення кожні 3 с", "Connected · updates every 3 s", "Połączono · aktualizacja co 3 s");
        put("party.busy.action", "Ожидаю подтверждение…", "Очікую підтвердження…", "Waiting for confirmation…", "Czekam na potwierdzenie…");
        put("party.confirm", "Нажми ещё раз для подтверждения", "Натисни ще раз для підтвердження", "Click again to confirm", "Kliknij ponownie, aby potwierdzić");
        put("party.invites", "Приглашения", "Запрошення", "Invitations", "Zaproszenia");
        put("party.decline", "Отказ", "Відмова", "Decline", "Odrzuć");
        put("party.ready.yes", "Готов · отменить", "Готовий · скасувати", "Ready · undo", "Gotowy · cofnij");
        put("party.ready.no", "Я готов", "Я готовий", "I'm ready", "Jestem gotowy");
        put("party.ready.btn.on", "Готов", "Готовий", "Ready", "Gotowy");
        put("party.ready.btn.off", "Не готов", "Не готовий", "Not ready", "Niegotowy");
        put("party.ready.count", "готовы", "готові", "ready", "gotowych");
        put("party.stats.online", "в сети", "в мережі", "online", "online");
        put("party.stats.ready", "готовы", "готові", "ready", "gotowi");
        put("party.stats.totems", "тотемов", "тотемів", "totems", "totemów");
        put("party.quick.sos", "SOS!", "SOS!", "SOS!", "SOS!");
        put("party.quick.rally", "Сбор ко мне", "Збір до мене", "Rally here", "Zbiórka tu");
        put("party.quick.status", "Мой статус", "Мій статус", "My status", "Mój status");
        put("party.quick.focus", "Фокус цели", "Фокус цілі", "Focus target", "Skup cel");
        put("party.member.track", "Отслеживать", "Відстежувати", "Track ally", "Śledź");
        put("party.member.tracking", "Веду цель", "Веду ціль", "Tracking", "Śledzenie");
        put("party.member.ping", "Метка на союзника", "Мітка на союзника", "Ping ally", "Pinguj");
        put("party.tools.filter.all", "Все", "Усі", "All", "Wszystko");
        put("party.chat.nav", "Навигация", "Навігація", "Navigate", "Nawiguj");
        put("party.chat.preset.sos", "Нужна помощь!", "Потрібна допомога!", "Need backup!", "Pomocy!");
        put("party.chat.preset.rally", "Ко мне!", "До мене!", "On me!", "Do mnie!");
        put("party.chat.preset.status", "Статус", "Статус", "Status", "Status");
        put("party.chat.preset.cd", "Пёрл в КД", "Перл в КД", "Pearl on CD", "Perła w CD");
        put("party.chat.preset.totems", "Мало тотемов!", "Мало тотемів!", "Low totems!", "Mało totemów!");
        put("party.eta", "сек", "сек", "s", "s");
        put("party.inmenu", "в меню", "у меню", "in menu", "w menu");
        put("party.transfer", "Передать лидерство", "Передати лідерство", "Transfer leadership", "Przekaż przywództwo");
        put("party.pin.rotate", "Обновить PIN отряда", "Оновити PIN загону", "Change party PIN", "Zmień PIN drużyny");
        put("party.pin.rotate.hint", "Старый PIN и приглашения перестанут действовать", "Старий PIN і запрошення втратять чинність", "Old PIN and invitations will expire", "Stary PIN i zaproszenia wygasną");
        put("party.rally", "Точка сбора", "Точка збору", "Rally point", "Punkt zbiórki");
        put("party.ping.remove", "Удалить метку для всех", "Видалити мітку для всіх", "Remove ping for everyone", "Usuń znacznik dla wszystkich");
        put("party.start", "Собрать отряд", "Зібрати загін", "Start a party", "Zbierz drużynę");
        put("party.session", "Сессия", "Сесія", "Session", "Sesja");
        put("party.session.hint", "Распадётся, когда все выйдут", "Розпадеться, коли всі вийдуть",
                "Disbands when everyone leaves", "Rozpada się, gdy wszyscy wyjdą");
        put("party.persistent", "Постоянный", "Постійний", "Persistent", "Stała");
        put("party.persistent.hint", "Состав и права живут на сервере", "Склад і права живуть на сервері",
                "Roster and rules live on the server", "Skład i prawa żyją na serwerze");
        put("party.join", "Войти", "Увійти", "Join", "Wejdź");
        put("party.join.pin", "Войти по PIN", "Увійти за PIN", "Join by PIN", "Wejdź przez PIN");
        put("party.new", "Создать", "Створити", "Create", "Utwórz");
        put("party.create", "Создать отряд", "Створити загін", "Create a party", "Utwórz drużynę");
        put("party.or", "или по PIN", "або за PIN", "or by PIN", "albo przez PIN");
        put("party.paste", "Вставить PIN из буфера", "Вставити PIN з буфера",
                "Paste the PIN from the clipboard", "Wklej PIN ze schowka");
        put("party.refresh", "Обновить состояние отряда", "Оновити стан загону",
                "Refresh the party state", "Odśwież stan drużyny");
        put("party.busy.create", "Создаю отряд…", "Створюю загін…", "Creating the party…", "Tworzę drużynę…");
        put("party.busy.join", "Вхожу по PIN…", "Входжу за PIN…", "Joining by PIN…", "Wchodzę przez PIN…");
        put("party.busy.leave", "Выхожу…", "Виходжу…", "Leaving…", "Wychodzę…");
        put("party.busy.sync", "Обновляю…", "Оновлюю…", "Refreshing…", "Odświeżam…");
        put("party.leave", "Выйти", "Вийти", "Leave", "Wyjdź");
        put("party.invite", "Скопировать приглашение", "Скопіювати запрошення", "Copy invite", "Kopiuj zaproszenie");
        put("party.invite.hint", "Текст с названием и PIN, отправь его другу", "Текст з назвою і PIN, надішли його другу",
                "Text with the name and PIN, send it to a friend", "Tekst z nazwą i PIN, wyślij go znajomemu");
        put("party.invite.text", "Заходи в пати %s в Axelotol · PIN %s", "Заходь у паті %s у Axelotol · PIN %s",
                "Join my Axelotol party %s · PIN %s", "Dołącz do party %s w Axelotol · PIN %s");
        put("party.invite.copied", "Приглашение скопировано", "Запрошення скопійовано", "Invite copied", "Zaproszenie skopiowane");
        put("party.pin.hint", "Введи 4 цифры PIN или создай новый отряд",
                "Введи 4 цифри PIN або створи новий загін",
                "Enter the 4-digit PIN or create a new party",
                "Wpisz 4-cyfrowy PIN lub utwórz nową drużynę");
        put("party.pin.copy", "Скопировать PIN", "Скопіювати PIN", "Copy the PIN", "Skopiuj PIN");
        put("party.pin.paste", "Ctrl+V вставит код из буфера", "Ctrl+V вставить код із буфера",
                "Ctrl+V pastes the code from the clipboard", "Ctrl+V wklei kod ze schowka");
        put("party.members", "в отряде", "у загоні", "in the party", "w drużynie");
        put("party.roster", "Состав", "Склад", "Roster", "Skład");
        put("party.settings", "Настройки", "Налаштування", "Settings", "Ustawienia");
        put("party.alone", "Ты пока один", "Ти поки сам", "You are alone for now", "Jesteś sam");
        put("party.offline", "нет связи", "немає зв'язку", "no signal", "brak sygnału");
        put("party.lookup", "ЛКМ проверить ник · ПКМ копировать координаты",
                "ЛКМ перевірити нік · ПКМ копіювати координати",
                "LMB look up nickname · RMB copy coordinates", "LPM sprawdź nick · PPM kopiuj koordynaty");
        put("party.meters", "м", "м", "m", "m");
        put("party.ghost.hidden", "Координаты скрыты", "Координати приховані",
                "Coordinates hidden", "Koordynaty ukryte");

        put("party.policy", "Правила лидера", "Правила лідера", "Leader rules", "Zasady lidera");
        put("party.kick", "Выгнать из отряда", "Вигнати із загону", "Kick from the party", "Wyrzuć z drużyny");
        put("party.role.promote", "Сделать офицером", "Зробити офіцером", "Make an officer", "Zrób oficerem");
        put("party.role.demote", "Снять офицера", "Зняти офіцера", "Demote the officer", "Zdegraduj oficera");
        put("party.role.leader", "Владелец", "Власник", "Owner", "Właściciel");
        put("party.role.officer", "Офицер", "Офіцер", "Officer", "Oficer");
        put("party.role.member", "Участник", "Учасник", "Member", "Członek");
        put("party.locked", "Задано лидером группы", "Задано лідером групи",
                "Set by the party leader", "Ustawione przez lidera");
        put("party.ff", "Защита от урона по своим", "Захист від шкоди по своїх",
                "Friendly fire protection", "Ochrona przed atakiem swoich");
        put("party.ff.hint", "Ауры и киллауры не бьют по составу отряда",
                "Аури та кілаури не б'ють по складу загону",
                "Auras never swing at party members", "Aury nie atakują członków drużyny");
        put("party.focus", "Общий фокус цели", "Спільний фокус цілі", "Shared target focus", "Wspólny cel");
        put("party.focus.hint", "Участники могут выбрать общую цель во вкладке Тактика",
                "Учасники можуть вибрати спільну ціль у вкладці Тактика",
                "Members can choose a shared target in Tactics", "Członkowie mogą wybrać wspólny cel w Taktyce");
        put("party.coords", "Точные координаты", "Точні координати", "Exact coordinates", "Dokładne koordynaty");
        put("party.coords.hint", "Без него видно только мир и сервер",
                "Без нього видно лише світ і сервер",
                "Without it only world and server are shown", "Bez tego widać tylko świat i serwer");
        put("party.pings", "Метки участникам", "Мітки учасникам", "Pings for members", "Pingi dla członków");
        put("party.pings.hint", "Разрешает ставить метки всем, не только лидеру",
                "Дозволяє ставити мітки всім, не лише лідеру",
                "Lets everyone drop pings, not just the leader", "Pozwala pingować wszystkim");
        put("party.ghost", "Скрытность координат", "Приховані координати", "Ghost mode", "Tryb ukrycia");
        put("party.ghost.hint", "Координаты не отправляются, метки недоступны",
                "Координати не надсилаються, мітки недоступні",
                "Coordinates are not sent; pings are disabled", "Koordynaty nie są wysyłane; znaczniki są wyłączone");

        put("party.tactics", "Инструменты", "Інструменти", "Tools", "Narzędzia");
        put("party.target", "Общая цель", "Спільна ціль", "Shared target", "Wspólny cel");
        put("party.ping.here", "Метка здесь", "Мітка тут", "Ping here", "Ping tutaj");
        put("party.target.none", "Общей цели нет", "Спільної цілі немає", "No shared target", "Brak wspólnego celu");
        put("party.target.share", "Поделиться текущей целью", "Поділитися поточною ціллю",
                "Share the current target", "Udostępnij obecny cel");
        put("party.target.clear", "Сбросить общую цель", "Скинути спільну ціль",
                "Clear the shared target", "Wyczyść wspólny cel");
        put("party.target.empty", "Цели нет, наведись или начни бой",
                "Цілі немає, наведись або почни бій",
                "No target, aim at someone first", "Brak celu, najedź na kogoś");
        put("party.pings.none", "Метки пока не ставили", "Мітки поки не ставили",
                "No pings yet", "Brak pingów");
        put("party.ping.quick", "ЛКМ метка тут · ПКМ постоянный маркер",
                "ЛКМ мітка тут · ПКМ постійний маркер",
                "LMB ping here · RMB sticky marker", "LPM ping tutaj · PPM stały marker");
        put("party.ping.copy", "ЛКМ скопировать координаты", "ЛКМ скопіювати координати",
                "LMB copy the coordinates", "LPM skopiuj koordynaty");
        put("party.ping.sticky", "маркер", "маркер", "marker", "marker");
        put("ping.point", "точка", "точка", "point", "punkt");
        put("ping.loot", "лут", "лут", "loot", "łup");
        put("ping.danger", "опасно", "небезпечно", "danger", "zagrożenie");
        put("ping.enemy", "враг", "ворог", "enemy", "wróg");
        put("ping.rally", "сбор", "збір", "rally", "zbiórka");
        put("party.game.name", "В игре:", "У грі:", "In game:", "W grze:");
        put("party.you", "Ты", "Ти", "You", "Ty");
        put("party.totems", "Тотемы", "Тотеми", "Totems", "Totemy");
        put("party.singleplayer", "Одиночный мир", "Одиночний світ", "Singleplayer world", "Świat jednoosobowy");
        put("party.member.select", "Выбери участника для действий", "Обери учасника для дій", "Select a member for actions", "Wybierz członka, aby zobaczyć akcje");
        put("party.coords.copy", "Копировать координаты", "Копіювати координати", "Copy coordinates", "Kopiuj współrzędne");
        put("party.coords.copied", "Координаты скопированы", "Координати скопійовано", "Coordinates copied", "Współrzędne skopiowane");
        put("party.pin.copied", "PIN скопирован", "PIN скопійовано", "PIN copied", "PIN skopiowany");
        put("party.lookup.action", "Проверить игровой ник", "Перевірити ігровий нік", "Look up game name", "Sprawdź nazwę w grze");
        put("party.seconds", "сек", "сек", "sec", "s");
        put("party.minutes", "мин", "хв", "min", "min");
        put("party.tools.new", "Новая метка", "Нова мітка", "New marker", "Nowy znacznik");
        put("party.tools.aim", "По прицелу", "За прицілом", "At crosshair", "Na celowniku");
        put("party.tools.here", "Моя позиция", "Моя позиція", "My position", "Moja pozycja");
        put("party.tools.coords", "Координаты", "Координати", "Coordinates", "Współrzędne");
        put("party.tools.name", "Название метки · необязательно", "Назва мітки · необов'язково", "Marker name · optional", "Nazwa znacznika · opcjonalna");
        put("party.tools.permanent", "До удаления", "До видалення", "Until removed", "Do usunięcia");
        put("party.tools.place", "Поставить метку", "Поставити мітку", "Place marker", "Ustaw znacznik");
        put("party.tools.world", "Зайди в мир, чтобы ставить метки", "Зайди у світ, щоб ставити мітки", "Join a world to place markers", "Wejdź do świata, aby stawiać znaczniki");
        put("party.tools.hidden", "Метки отключены в режиме скрытности", "Мітки вимкнено у режимі прихованості", "Markers are disabled in ghost mode", "Znaczniki są wyłączone w trybie ukrycia");
        put("party.tools.locked", "Владелец запретил создание меток", "Власник заборонив створення міток", "The owner disabled marker creation", "Właściciel wyłączył tworzenie znaczników");
        put("party.tools.update", "Для новых инструментов обнови сервер пати", "Для нових інструментів онови сервер паті", "Update the party server for new tools", "Zaktualizuj serwer drużyny, aby używać nowych narzędzi");
        put("party.tools.visible", "Метка видна отряду на этом сервере и в этом мире", "Мітка видима загону на цьому сервері й у цьому світі", "Shared with your party on this server and in this world", "Widoczny dla drużyny na tym serwerze i w tym świecie");
        put("party.tools.active", "Метки отряда", "Мітки загону", "Party markers", "Znaczniki drużyny");
        put("party.tools.clear.mine", "Убрать мои метки", "Прибрати мої мітки", "Clear my markers", "Usuń moje znaczniki");
        put("party.tools.clear.all", "Очистить все метки", "Очистити всі мітки", "Clear all markers", "Usuń wszystkie znaczniki");
        put("party.tools.other.world", "Другой мир", "Інший світ", "Another world", "Inny świat");
        put("party.tools.track", "Показать путь", "Показати шлях", "Track", "Śledź");
        put("party.tools.tracking", "Путь включён", "Шлях увімкнено", "Tracking", "Śledzenie");
        put("party.tools.track.on", "Указатель включён", "Вказівник увімкнено", "Direction enabled", "Wskaźnik włączony");
        put("party.tools.track.off", "Указатель отключён", "Вказівник вимкнено", "Direction disabled", "Wskaźnik wyłączony");
        put("party.tools.copy", "Копировать", "Копіювати", "Copy", "Kopiuj");
        put("party.tools.keep", "Сохранить", "Зберегти", "Keep", "Zachowaj");
        put("party.tools.temporary", "На 5 минут", "На 5 хвилин", "For 5 minutes", "Na 5 minut");
        put("party.tools.remove", "Удалить", "Видалити", "Remove", "Usuń");

        put("party.visuals", "Визуал отряда", "Візуал загону", "Party visuals", "Wizual drużyny");
        put("party.visuals.on", "Модуль включён", "Модуль увімкнено", "Module enabled", "Moduł włączony");

        put("party.chat", "Командный чат", "Командний чат", "Party chat", "Czat drużyny");
        put("party.chat.open", "Открыть чат отряда", "Відкрити чат загону", "Open party chat", "Otwórz czat drużyny");
        put("party.chat.private", "Только участники отряда", "Лише учасники загону", "Party members only", "Tylko członkowie drużyny");
        put("party.chat.older", "Показать предыдущие сообщения", "Показати попередні повідомлення", "Show older messages", "Pokaż starsze wiadomości");
        put("party.chat.empty", "Сообщений ещё нет", "Повідомлень ще немає", "No messages yet", "Brak wiadomości");
        put("party.chat.hint", "Сообщение отряду", "Повідомлення загону", "Message to the party", "Wiadomość do drużyny");
        put("party.chat.tip", "{prefix}текст в игровом чате уходит в отряд",
                "{prefix}текст в ігровому чаті йде в загін",
                "{prefix}text in game chat goes to the party", "{prefix}tekst na czacie gry trafia do drużyny");
        put("party.chat.prefix.conflict", "Команды клиента используют {commands}. Для пати пиши {prefix}текст",
                "Команди клієнта використовують {commands}. Для загону пиши {prefix}текст",
                "Client commands use {commands}. Use {prefix}text for party chat",
                "Komendy klienta używają {commands}. Do drużyny pisz {prefix}tekst");
        put("party.chat.prefix.changed", "Префикс пати изменён: пиши {prefix}текст",
                "Префікс загону змінено: пиши {prefix}текст",
                "Party chat prefix changed: use {prefix}text",
                "Prefiks czatu drużyny zmieniony: pisz {prefix}tekst");
        put("party.send", "Отправить", "Надіслати", "Send", "Wyślij");

        put("menu.singleplayer", "Одиночная игра", "Одиночна гра", "Singleplayer", "Gra jednoosobowa");
        put("menu.multiplayer", "Сетевая игра", "Мережева гра", "Multiplayer", "Gra wieloosobowa");
        put("menu.realms", "Minecraft Realms", "Minecraft Realms", "Minecraft Realms", "Minecraft Realms");
        put("menu.options", "Настройки", "Налаштування", "Options", "Ustawienia");
        put("menu.quit", "Выйти из игры", "Вийти з гри", "Quit game", "Zamknij grę");
        put("menu.language", "Язык игры", "Мова гри", "Game language", "Język gry");
        put("menu.accessibility", "Специальные возможности", "Спеціальні можливості", "Accessibility", "Dostępność");
        put("menu.credits", "Авторы и лицензии", "Автори та ліцензії", "Credits and licenses", "Twórcy i licencje");
        put("menu.account", "Игровой аккаунт", "Ігровий акаунт", "Game account", "Konto gracza");
        put("menu.unavailable", "Недоступно для этого аккаунта", "Недоступно для цього акаунта", "Unavailable for this account", "Niedostępne dla tego konta");
        put("chat.global", "Общий чат", "Загальний чат", "Global chat", "Czat ogólny");
        put("chat.private", "Личный диалог", "Приватний діалог", "Direct message", "Wiadomość prywatna");
        put("chat.online", "в сети", "у мережі", "online", "online");
        put("chat.empty", "Сообщений пока нет", "Повідомлень поки немає", "No messages yet", "Brak wiadomości");
        put("chat.empty.hint", "Начни разговор с игроками Axelotol", "Почни розмову з гравцями Axelotol", "Start a conversation with Axelotol players", "Zacznij rozmowę z graczami Axelotol");
        put("chat.latest", "К последним", "До останніх", "Latest messages", "Najnowsze");
        put("chat.placeholder", "Написать сообщение…", "Написати повідомлення…", "Write a message…", "Napisz wiadomość…");
        put("chat.enter", "Enter отправить · ПКМ по сообщению скопировать", "Enter надіслати · ПКМ по повідомленню скопіювати", "Enter to send · Right-click a message to copy", "Enter wysyła · PPM kopiuje wiadomość");
        put("chat.user", "Игрок", "Гравець", "Player", "Gracz");
        put("chat.copy.name", "Копировать ник", "Скопіювати нік", "Copy name", "Kopiuj nick");
        put("chat.dm", "Личное сообщение", "Приватне повідомлення", "Direct message", "Wiadomość prywatna");
        put("chat.friend", "Добавить в друзья", "Додати в друзі", "Add friend", "Dodaj znajomego");
        put("chat.party", "Пригласить в отряд", "Запросити до загону", "Invite to party", "Zaproś do drużyny");
        put("chat.share", "Поделиться профилем", "Поділитися профілем", "Share profile", "Udostępnij profil");
        put("chat.ignore", "Игнорировать", "Ігнорувати", "Ignore player", "Ignoruj gracza");
        put("chat.import", "Импортировать профиль", "Імпортувати профіль", "Import profile", "Importuj profil");
        put("chat.importing", "Импортирую профиль…", "Імпортую профіль…", "Importing profile…", "Importowanie profilu…");
        put("chat.imported", "Профиль добавлен в облако", "Профіль додано до хмари", "Profile added to your cloud", "Profil dodany do chmury");
        put("chat.import.failed", "Не удалось импортировать профиль", "Не вдалося імпортувати профіль", "Could not import the profile", "Nie udało się zaimportować profilu");
        put("editor.save", "Сохранить", "Зберегти", "Save", "Zapisz");
        put("editor.find", "Найти в коде", "Знайти в коді", "Find in code", "Szukaj w kodzie");
        put("editor.focus", "Развернуть редактор", "Розгорнути редактор", "Expand editor", "Rozwiń edytor");
        put("editor.changed", "Есть изменения · Ctrl+S сохранить", "Є зміни · Ctrl+S зберегти", "Unsaved changes · Ctrl+S to save", "Niezapisane zmiany · Ctrl+S zapisuje");
        put("editor.saved", "Сохранено · Ctrl+F найти", "Збережено · Ctrl+F знайти", "Saved · Ctrl+F to find", "Zapisano · Ctrl+F szuka");
        put("loading.resources", "Загрузка ресурсов", "Завантаження ресурсів", "Loading resources", "Ładowanie zasobów");
        put("loading.ready", "Готово", "Готово", "Ready", "Gotowe");
        put("loading.hint", "Текстуры, шрифты и шейдеры", "Текстури, шрифти та шейдери", "Textures, fonts and shaders", "Tekstury, czcionki i shadery");
        put("loading.stage.init", "Запуск подсистем", "Запуск підсистем", "Starting subsystems", "Uruchamianie podsystemów");
        put("loading.stage.textures", "Текстуры и шрифты", "Текстури та шрифти", "Textures and fonts", "Tekstury i czcionki");
        put("loading.stage.shaders", "Графика и шейдеры", "Графіка та шейдери", "Graphics and shaders", "Grafika i shadery");
        put("loading.stage.final", "Последние штрихи", "Останні штрихи", "Finishing up", "Ostatnie poprawki");
        put("account.title", "Аккаунты", "Акаунти", "Accounts", "Konta");
        put("account.search", "Найти аккаунт", "Знайти акаунт", "Find an account", "Znajdź konto");
        put("account.empty", "Добавь локальный профиль или аккаунт Microsoft", "Додай локальний профіль або акаунт Microsoft", "Add a local profile or a Microsoft account", "Dodaj profil lokalny lub konto Microsoft");
        put("account.offline", "Локальный профиль", "Локальний профіль", "Local profile", "Profil lokalny");
        put("account.password", "Пароль хранилища IAS", "Пароль сховища IAS", "IAS storage password", "Hasło magazynu IAS");
        put("account.add", "Новый профиль", "Новий профіль", "New profile", "Nowy profil");
        put("account.edit", "Изменить профиль", "Змінити профіль", "Edit profile", "Edytuj profil");
        put("account.name", "Ник: 1–16 букв, цифры и _", "Нік: 1–16 літер, цифри та _", "Name: 1–16 letters, digits and _", "Nick: 1–16 liter, cyfr i _");
        put("account.cancel", "Отмена", "Скасувати", "Cancel", "Anuluj");
        put("account.login", "Войти", "Увійти", "Sign in", "Zaloguj");
        put("account.refresh", "Обновить вход", "Оновити вхід", "Refresh login", "Odśwież logowanie");
        put("account.restore.failed", "Войди в Microsoft-аккаунт %s ещё раз", "Увійди в Microsoft-акаунт %s ще раз", "Sign in to Microsoft account %s again", "Zaloguj się ponownie na konto Microsoft %s");
        put("account.deleted", "Профиль удалён", "Профіль видалено", "Profile removed", "Profil usunięty");
        put("account.exists", "Такой профиль уже сохранён", "Такий профіль уже збережено", "This profile is already saved", "Ten profil jest już zapisany");
        put("account.saved", "Аккаунт сохранён", "Акаунт збережено", "Account saved", "Konto zapisane");
        put("account.signing", "Вход в аккаунт…", "Вхід до акаунта…", "Signing in…", "Logowanie…");
        put("account.active", "Аккаунт выбран", "Акаунт вибрано", "Account selected", "Konto wybrane");
        put("account.failed", "Не удалось войти. Попробуй ещё раз", "Не вдалося увійти. Спробуй ще раз", "Sign-in failed. Try again", "Logowanie nieudane. Spróbuj ponownie");
        put("account.browser", "Продолжи вход в браузере", "Продовж вхід у браузері", "Continue signing in in your browser", "Kontynuuj logowanie w przeglądarce");
        put("account.browser.hint", "Закрыл вкладку? Нажми «Открыть снова»", "Закрив вкладку? Натисни «Відкрити знову»", "Closed the tab? Press “Open again”", "Zamknięto kartę? Kliknij „Otwórz ponownie”");
        put("account.ms.title", "Вход через Microsoft", "Вхід через Microsoft", "Microsoft sign-in", "Logowanie Microsoft");
        put("account.reopen", "Открыть снова", "Відкрити знову", "Open again", "Otwórz ponownie");
        put("account.cancelled", "Вход отменён", "Вхід скасовано", "Sign-in cancelled", "Logowanie anulowane");
        put("account.active.badge", "Активен", "Активний", "Active", "Aktywne");
        put("account.add.offline", "Локальный", "Локальний", "Offline", "Lokalny");
        put("account.filter.all", "Все", "Усі", "All", "Wszystkie");
        put("account.filter.offline", "Офлайн", "Офлайн", "Offline", "Offline");
        put("account.section.offline", "Локальные профили", "Локальні профілі", "Local profiles", "Profile lokalne");
        put("account.empty.title", "Аккаунтов пока нет", "Акаунтів поки немає", "No accounts yet", "Brak kont");
        put("account.none", "Ничего не найдено", "Нічого не знайдено", "Nothing found", "Nic nie znaleziono");
        put("account.none.hint", "Измени запрос или фильтр", "Зміни запит або фільтр", "Change the query or filter", "Zmień zapytanie lub filtr");
        put("account.reset", "Сбросить фильтр", "Скинути фільтр", "Reset filter", "Wyczyść filtr");
        put("account.nick", "Ник", "Нік", "Name", "Nick");
        put("account.random", "Tab или кубик · новый ник", "Tab або кубик · новий нік", "Tab or dice · fresh name", "Tab lub kostka · nowy nick");
        put("account.info.logins", "Входов", "Входів", "Logins", "Logowania");
        put("account.info.added", "Добавлен", "Додано", "Added", "Dodano");
        put("account.link", "Ссылка", "Посилання", "Link", "Link");
        put("account.link.copied", "Ссылка на вход скопирована", "Посилання на вхід скопійовано", "Sign-in link copied", "Link logowania skopiowany");
        put("account.step.open", "Открываем страницу входа", "Відкриваємо сторінку входу", "Opening the sign-in page", "Otwieramy stronę logowania");
        put("account.step.browser", "Подтверди вход в браузере", "Підтверди вхід у браузері", "Confirm in your browser", "Potwierdź w przeglądarce");
        put("account.step.profile", "Получаем профиль Minecraft", "Отримуємо профіль Minecraft", "Fetching the Minecraft profile", "Pobieramy profil Minecraft");
        put("account.delete", "Удалить", "Видалити", "Remove", "Usuń");
        put("account.delete.title", "Удалить аккаунт?", "Видалити акаунт?", "Remove account?", "Usunąć konto?");
        put("account.delete.ms", "Чтобы вернуть, снова войди через Microsoft", "Щоб повернути, знову увійди через Microsoft", "To restore it, sign in with Microsoft again", "Aby przywrócić, zaloguj się ponownie przez Microsoft");
        put("account.delete.offline", "Профиль можно будет создать заново", "Профіль можна буде створити знову", "You can create the profile again", "Profil można utworzyć ponownie");
        put("account.copied", "Ник скопирован", "Нік скопійовано", "Name copied", "Nick skopiowany");
        put("account.copied.id", "UUID скопирован", "UUID скопійовано", "UUID copied", "UUID skopiowany");
        put("account.type.microsoft", "Лицензия Microsoft", "Ліцензія Microsoft", "Microsoft license", "Licencja Microsoft");
        put("account.rename", "Имя", "Ім'я", "Rename", "Nazwa");
        put("account.pin", "Закрепить", "Закріпити", "Pin", "Przypnij");
        put("account.unpin", "Открепить", "Відкріпити", "Unpin", "Odepnij");
        put("account.info.id", "UUID", "UUID", "UUID", "UUID");
        put("account.info.seen", "Вход", "Вхід", "Login", "Logowanie");
        put("account.ago.never", "Ещё не входил", "Ще не входив", "Never used", "Jeszcze nieużywane");
        put("account.ago.now", "Только что", "Щойно", "Just now", "Przed chwilą");
        put("account.ago.min", "%d мин назад", "%d хв тому", "%d min ago", "%d min temu");
        put("account.ago.hour", "%d ч назад", "%d год тому", "%d h ago", "%d godz. temu");
        put("account.ago.day", "%d дн назад", "%d дн тому", "%d d ago", "%d dni temu");
        put("account.switch", "Сменить аккаунт", "Змінити акаунт", "Switch account", "Zmień konto");
        put("menu.quick", "Быстрый вход", "Швидкий вхід", "Quick join", "Szybkie dołączenie");
        put("menu.modes", "Играть", "Грати", "Play", "Graj");
        put("menu.servers", "Серверы", "Сервери", "Servers", "Serwery");
        put("menu.connect.placeholder", "Адрес сервера · Enter для входа", "Адреса сервера · Enter для входу", "Server address · Enter to join", "Adres serwera · Enter, aby dołączyć");
        put("menu.connect.invalid", "Укажи корректный адрес сервера", "Вкажи коректну адресу сервера", "Enter a valid server address", "Wpisz poprawny adres serwera");
        put("options.language", "Выбор языка", "Вибір мови", "Language", "Język");
        put("menu.language", "Выбор языка", "Вибір мови", "Language", "Język");
        put("menu.greet.first", "Добро пожаловать в Axelotol", "Ласкаво просимо до Axelotol", "Welcome to Axelotol", "Witaj w Axelotol");
        put("menu.greet.return", "С возвращением! Мы скучали", "З поверненням! Ми сумували", "Welcome back! We missed you", "Witaj z powrotem! Tęskniliśmy");
        put("menu.greet.first.pill", "Добро пожаловать в Axelotol · Рады видеть тебя", "Ласкаво просимо до Axelotol · Раді бачити тебе", "Welcome to Axelotol · Glad to have you here", "Witaj w Axelotol · Miło cię widzieć");
        put("menu.greet.return.pill", "С возвращением! Мы скучали и рады твоему возвращению", "З поверненням! Ми сумували й раді твоєму поверненню", "Welcome back! We missed you and are glad you're here", "Witaj z powrotem! Tęskniliśmy i cieszymy się, że jesteś");
        put("menu.welcome.first", "Рады видеть, %s", "Раді бачити, %s", "Glad to see you, %s", "Miło cię widzieć, %s");
        put("menu.welcome.first.text", "Меню, аккаунты и модули готовы. Приятной игры", "Меню, акаунти й модулі готові. Приємної гри",
                "Menu, accounts and modules are ready. Have fun", "Menu, konta i moduły są gotowe. Miłej gry");
        put("menu.welcome.back", "С возвращением, %s", "З поверненням, %s", "Welcome back, %s", "Witaj ponownie, %s");
        put("menu.welcome.back.text", "Тебя не было больше недели. Всё сохранено и ждёт тебя", "Тебе не було понад тиждень. Усе збережено й чекає на тебе",
                "You've been away for over a week. Everything is saved and waiting", "Nie było cię ponad tydzień. Wszystko czeka na ciebie");
        put("menu.welcome.go", "Продолжить", "Продовжити", "Continue", "Kontynuuj");
        put("menu.greet.morning", "Доброе утро", "Доброго ранку", "Good morning", "Dzień dobry");
        put("menu.greet.day", "Добрый день", "Добрий день", "Good afternoon", "Dzień dobry");
        put("menu.greet.evening", "Добрый вечер", "Добрий вечір", "Good evening", "Dobry wieczór");
        put("menu.greet.night", "Доброй ночи", "Доброї ночі", "Good night", "Dobranoc");
        put("menu.singleplayer.hint", "Миры на этом компьютере", "Світи на цьому комп'ютері", "Worlds on this computer", "Światy na tym komputerze");
        put("menu.multiplayer.hint", "Серверы и друзья", "Сервери та друзі", "Servers and friends", "Serwery i znajomi");

        put("login.hint", "Войди в аккаунт Axelotol, чтобы включить клиент", "Увійди в акаунт Axelotol, щоб увімкнути клієнт",
                "Sign in to your Axelotol account to enable the client", "Zaloguj się do konta Axelotol, aby włączyć klienta");
        put("login.account", "Логин или почта с сайта", "Логін або пошта з сайту", "Site login or email", "Login lub e-mail ze strony");
        put("login.password", "Пароль", "Пароль", "Password", "Hasło");
        put("login.otp", "Код 2FA", "Код 2FA", "2FA code", "Kod 2FA");
        put("login.captcha", "Капча", "Капча", "Captcha", "Captcha");
        put("login.captcha.answer", "Ответ", "Відповідь", "Answer", "Odpowiedź");
        put("login.captcha.need", "Пройдите проверку", "Пройдіть перевірку", "Complete the verification", "Przejdź weryfikację");
        put("login.captcha.browser", "Пройти в браузере", "Пройти в браузері", "Verify in browser", "Zweryfikuj w przeglądarce");
        put("login.captcha.reopen", "Открыть браузер снова", "Відкрити браузер знову", "Reopen browser", "Otwórz ponownie przeglądarkę");
        put("login.captcha.loading", "Загружаю проверку…", "Завантажую перевірку…", "Loading verification…", "Wczytywanie weryfikacji…");
        put("login.captcha.wait", "Пройдите проверку в браузере", "Пройдіть перевірку в браузері", "Complete verification in your browser", "Przejdź weryfikację w przeglądarce");
        put("login.captcha.verified", "Проверка пройдена", "Перевірку пройдено", "Verification complete", "Weryfikacja zakończona");
        put("login.captcha.failed", "Не удалось загрузить капчу", "Не вдалося завантажити капчу", "Could not load captcha", "Nie udało się wczytać captcha");
        put("login.challenge.expired", "Проверка устарела. Повторите вход", "Перевірка застаріла. Увійдіть знову", "Verification expired. Sign in again", "Weryfikacja wygasła. Zaloguj się ponownie");
        put("login.factor.hint", "Authenticator / резервный код", "Authenticator / резервний код", "Authenticator / backup code", "Authenticator / kod zapasowy");
        put("login.factor.need", "Введите код 2FA или резервный код", "Введіть код 2FA або резервний код", "Enter a 2FA or backup code", "Wpisz kod 2FA lub kod zapasowy");
        put("login.back", "Назад", "Назад", "Back", "Wstecz");
        put("login.refresh", "Обновить", "Оновити", "Refresh", "Odśwież");
        put("login.caps", "Авторизация", "Авторизація", "Sign in", "Logowanie");
        put("login.subtitle", "Аккаунт с сайта Axelotol", "Акаунт із сайту Axelotol", "Your Axelotol website account", "Konto ze strony Axelotol");
        put("login.ready", "Введите данные и пройдите проверку", "Введіть дані й пройдіть перевірку", "Enter your details and complete verification", "Wpisz dane i przejdź weryfikację");
        put("account.skin.title", "Скин игрока", "Скін гравця", "Player skin", "Skórka gracza");
        put("account.skin.loading", "Загрузка скина", "Завантаження скіна", "Loading skin", "Wczytywanie skórki");
        put("account.skin.ready", "Скин по нику", "Скін за ніком", "Profile skin", "Skórka profilu");
        put("account.skin.default", "Стандартный скин", "Стандартний скін", "Default skin", "Domyślna skórka");
        put("account.skin.failed", "Скин недоступен", "Скін недоступний", "Skin unavailable", "Skórka niedostępna");
        put("account.skin.drag", "Потяни для поворота", "Потягни для повороту", "Drag to rotate", "Przeciągnij, aby obrócić");
        put("account.random.failed", "Не удалось подобрать свободный ник", "Не вдалося підібрати вільний нік", "Could not generate an unused name", "Nie udało się wygenerować wolnego nicku");
        put("tut.preview", "Интерфейс клиента", "Інтерфейс клієнта", "Client interface", "Interfejs klienta");
        put("cat.unavailable", "Временно недоступно", "Тимчасово недоступно", "Temporarily unavailable", "Tymczasowo niedostępne");
        put("tut.guide", "Знакомство с Axelotol", "Знайомство з Axelotol", "Explore Axelotol", "Poznaj Axelotol");
        put("tut.overview", "Общий вид", "Загальний вигляд", "Overview", "Cały widok");
        put("tut.detail", "Крупно", "Зблизька", "Zoom in", "Zbliżenie");
        put("tut.0.a0", "Поиск", "Пошук", "Search", "Szukaj");
        put("tut.0.a1", "Косметика", "Косметика", "Cosmetics", "Kosmetyki");
        put("tut.0.a2", "Менеджер", "Менеджер", "Manager", "Menedżer");
        put("tut.1.a0", "Включение", "Увімкнення", "Toggle", "Włączanie");
        put("tut.1.a1", "Настройки", "Налаштування", "Settings", "Ustawienia");
        put("tut.1.a2", "Бинд", "Бінд", "Keybind", "Klawisz");
        put("tut.2.a0", "Положение", "Положення", "Position", "Pozycja");
        put("tut.2.a1", "Вид HUD", "Вигляд HUD", "HUD settings", "Wygląd HUD");
        put("tut.2.a2", "Элементы", "Елементи", "Widgets", "Widżety");
        put("tut.3.a0", "Профили", "Профілі", "Profiles", "Profile");
        put("tut.3.a1", "Загрузка", "Завантаження", "Loading", "Wczytywanie");
        put("tut.3.a2", "Интерфейс", "Інтерфейс", "Interface", "Interfejs");
        put("tut.4.a0", "Копия", "Копія", "Backup", "Kopia");
        put("tut.4.a1", "Файлы", "Файли", "Files", "Pliki");
        put("tut.4.a2", "Поделиться", "Поділитися", "Share", "Udostępnij");
        put("tut.5.a0", "Редактор", "Редактор", "Editor", "Edytor");
        put("tut.5.a1", "Создание", "Створення", "Create", "Utwórz");
        put("tut.5.a2", "Обновление", "Оновлення", "Reload", "Odśwież");
        put("tut.6.a0", "Клавиша GUI", "Клавіша GUI", "GUI key", "Klawisz GUI");
        put("tut.6.a1", "Команды", "Команди", "Commands", "Komendy");
        put("tut.6.a2", "Пати", "Паті", "Party", "Drużyna");
        put("login.title", "Вход в Axelotol", "Вхід до Axelotol", "Axelotol account", "Konto Axelotol");
        put("login.cancel", "Отменить", "Скасувати", "Cancel", "Anuluj");
        put("login.done", "Готово", "Готово", "Done", "Gotowe");
        put("login.welcome", "Вход выполнен", "Вхід виконано", "Signed in", "Zalogowano");
        put("login.signing", "Проверяю аккаунт…", "Перевіряю акаунт…", "Checking the account…", "Sprawdzam konto…");
        put("login.need", "Введи логин и пароль", "Введи логін і пароль", "Enter login and password", "Wpisz login i hasło");
        put("login.submit", "Войти", "Увійти", "Sign in", "Zaloguj");
        put("login.confirm", "Подтвердить код", "Підтвердити код", "Confirm the code", "Potwierdź kod");
        put("login.site", "Сайт", "Сайт", "Website", "Strona");
        put("login.quit", "Выйти из игры", "Вийти з гри", "Quit game", "Zamknij grę");

        put("tut.next", "Далее", "Далі", "Next", "Dalej");
        put("tut.back", "Назад", "Назад", "Back", "Wstecz");
        put("tut.skip", "Пропустить", "Пропустити", "Skip", "Pomiń");
        put("tut.start", "Начать играть", "Почати гру", "Start playing", "Zacznij grać");
        put("tut.l.toggle", "ЛКМ · вкл/выкл", "ЛКМ · вкл/викл", "LMB · toggle", "LPM · wł./wył.");
        put("tut.r.cfg", "ПКМ · настройки", "ПКМ · налаштування", "RMB · settings", "PPM · ustawienia");
        put("tut.m.bind", "СКМ · бинд", "СКМ · бінд", "MMB · bind", "ŚPM · bind");
        put("tut.l.drag", "ЛКМ · перетащить", "ЛКМ · перетягнути", "LMB · drag", "LPM · przeciągnij");
        put("tut.r.hud", "ПКМ · настройки HUD", "ПКМ · налаштування HUD", "RMB · HUD settings", "PPM · ustawienia HUD");
        put("tut.scale", "Масштаб", "Масштаб", "Scale", "Skala");
        put("tut.opacity", "Прозрачность", "Прозорість", "Opacity", "Przezroczystość");
        put("tut.reset", "Сбросить положение", "Скинути позицію", "Reset position", "Resetuj pozycję");

        put("tut.0.title", "Меню клиента", "Меню клієнта", "Client menu", "Menu klienta");
        put("tut.0.body", "Нажми %s в игре, чтобы открыть меню. Клавишу можно сменить в настройках.",
                "Натисни %s у грі, щоб відкрити меню. Клавішу можна змінити в налаштуваннях.",
                "Press %s in game to open the menu. You can rebind the key in settings.",
                "Naciśnij %s w grze, aby otworzyć menu. Klawisz zmienisz w ustawieniach.");
        put("tut.0.1", "Введи название модуля или настройки в поиск справа вверху.", "Введи назву модуля або налаштування в пошук праворуч угорі.",
                "Type a module or setting name in the search field at the top right.", "Wpisz nazwę modułu lub ustawienia w wyszukiwarce u góry po prawej.");
        put("tut.0.2", "Косметика: плащи и аксессуары", "Косметика: плащі та аксесуари",
                "Cosmetics: capes and accessories", "Kosmetyki: peleryny i akcesoria");
        put("tut.0.3", "Менеджер: профили, облако и скрипты", "Менеджер: профілі, хмара та скрипти",
                "Manager: profiles, cloud and scripts", "Menedżer: profile, chmura i skrypty");

        put("tut.1.title", "Управление модулями", "Керування модулями", "Controlling modules", "Sterowanie modułami");
        put("tut.1.body", "Всё делается мышью прямо на карточке модуля.", "Усе робиться мишею прямо на картці модуля.",
                "Everything is done with the mouse right on the module card.", "Wszystko robisz myszą, prosto na karcie modułu.");
        put("tut.1.1", "ЛКМ включает и выключает модуль", "ЛКМ вмикає та вимикає модуль",
                "LMB turns the module on or off", "LPM włącza i wyłącza moduł");
        put("tut.1.2", "ПКМ открывает настройки и предпросмотр", "ПКМ відкриває налаштування та попередній перегляд",
                "RMB opens settings and the preview", "PPM otwiera ustawienia i podgląd");
        put("tut.1.3", "СКМ назначает клавишу, Shift+ЛКМ добавляет в избранное", "СКМ призначає клавішу, Shift+ЛКМ додає в обране",
                "MMB assigns a key, Shift+LMB adds to favorites", "ŚPM przypisuje klawisz, Shift+LPM dodaje do ulubionych");

        put("tut.2.title", "HUD настраивается в игре", "HUD налаштовується в грі", "Tune the HUD in game", "HUD ustawiasz w grze");
        put("tut.2.body", "Открой чат и двигай любые элементы HUD мышью. Об этом знают не все.",
                "Відкрий чат і рухай будь-які елементи HUD мишею. Про це знають не всі.",
                "Open the chat and move any HUD element with the mouse. Many people miss this.",
                "Otwórz czat i przesuwaj dowolne elementy HUD myszą. Wiele osób o tym nie wie.");
        put("tut.2.1", "ЛКМ: перетащить, элементы липнут к краям и друг к другу", "ЛКМ: перетягнути, елементи липнуть до країв і один до одного",
                "LMB: drag, elements snap to edges and to each other", "LPM: przeciągnij, elementy przyciągają się do krawędzi i siebie");
        put("tut.2.2", "ПКМ по элементу: масштаб, прозрачность и сброс позиции", "ПКМ по елементу: масштаб, прозорість і скидання позиції",
                "RMB on an element: scale, opacity and position reset", "PPM na elemencie: skala, przezroczystość i reset pozycji");
        put("tut.2.3", "У некоторых элементов в этом же окне есть свои опции", "У деяких елементів у цьому ж вікні є власні опції",
                "Some elements add their own options to the same popup", "Niektóre elementy mają własne opcje w tym samym oknie");

        put("tut.3.title", "Менеджер", "Менеджер", "Manager", "Menedżer");
        put("tut.3.body", "Отдельная вкладка меню. Здесь всё, что сохраняется между сессиями.",
                "Окрема вкладка меню. Тут усе, що зберігається між сесіями.",
                "A separate tab of the menu. Everything that persists between sessions lives here.",
                "Osobna karta menu. Tu jest wszystko, co zostaje między sesjami.");
        put("tut.3.1", "Профили: сохраняй и переключай целые наборы настроек", "Профілі: зберігай і перемикай цілі набори налаштувань",
                "Profiles: save and switch whole setups", "Profile: zapisuj i przełączaj całe zestawy ustawień");
        put("tut.3.2", "Загрузи сохранённый профиль, чтобы применить его настройки", "Завантаж збережений профіль, щоб застосувати його налаштування",
                "Load a saved profile to apply its settings", "Wczytaj zapisany profil, aby zastosować jego ustawienia");
        put("tut.3.3", "Нейросеть, чат игроков Axelotol и настройки интерфейса", "Нейромережа, чат гравців Axelotol та налаштування інтерфейсу",
                "Neural tools, Axelotol player chat and interface settings", "Sieć neuronowa, czat graczy Axelotol i ustawienia interfejsu");

        put("tut.4.title", "Облако", "Хмара", "Cloud", "Chmura");
        put("tut.4.body", "Твои настройки хранятся на сервере Axelotol. Сменил ПК или переустановил игру: восстановил за пару кликов.",
                "Твої налаштування зберігаються на сервері Axelotol. Змінив ПК або перевстановив гру: відновив за пару кліків.",
                "Your setup is stored on the Axelotol server. New PC or fresh install: restore it in a couple of clicks.",
                "Twoje ustawienia są na serwerze Axelotol. Nowy komputer lub reinstalacja: przywrócisz je w kilka kliknięć.");
        put("tut.4.1", "Резервная копия: профили, бинды, HUD, тема и скрипты", "Резервна копія: профілі, бінди, HUD, тема та скрипти",
                "Backup: profiles, binds, HUD, theme and scripts", "Kopia: profile, klawisze, HUD, motyw i skrypty");
        put("tut.4.2", "Файлы с историей версий и сравнением изменений", "Файли з історією версій і порівнянням змін",
                "Files with version history and change diffs", "Pliki z historią wersji i porównaniem zmian");
        put("tut.4.3", "Делись конфигом по коду и бери чужие из каталога с оценками", "Ділися конфігом за кодом і бери чужі з каталогу з оцінками",
                "Share a config by code and grab others from the rated catalog", "Udostępniaj konfig kodem i bierz cudze z katalogu z ocenami");

        put("tut.5.title", "Скрипты на JS", "Скрипти на JS", "JS scripts", "Skrypty JS");
        put("tut.5.body", "Пиши свои модули и виджеты HUD без пересборки клиента.", "Пиши свої модулі та віджети HUD без перезбирання клієнта.",
                "Write your own modules and HUD widgets without rebuilding the client.", "Pisz własne moduły i widżety HUD bez przebudowy klienta.");
        put("tut.5.1", "Редактор в Менеджере: Ctrl+S сохраняет, Ctrl+F ищет", "Редактор у Менеджері: Ctrl+S зберігає, Ctrl+F шукає",
                "Editor in Manager: Ctrl+S saves, Ctrl+F searches", "Edytor w Menedżerze: Ctrl+S zapisuje, Ctrl+F szuka");
        put("tut.5.2", "%sscript new имя создаёт заготовку, %sscript docs открывает справку",
                "%sscript new ім'я створює заготовку, %sscript docs відкриває довідку",
                "%sscript new name creates a template, %sscript docs opens the reference",
                "%sscript new nazwa tworzy szablon, %sscript docs otwiera dokumentację");
        put("tut.5.3", "Файлы лежат в Axelotol/scripts, %sscript reload применяет правки", "Файли лежать у Axelotol/scripts, %sscript reload застосовує правки",
                "Files live in Axelotol/scripts, %sscript reload applies edits", "Pliki są w Axelotol/scripts, %sscript reload stosuje zmiany");

        put("tut.6.title", "Готово к игре", "Готово до гри", "Ready to play", "Gotowe do gry");
        put("tut.6.body", "Запомни клавишу меню и префикс команд. Их можно изменить в Менеджере → Настройки.", "Запам'ятай клавішу меню та префікс команд. Їх можна змінити в Менеджері → Налаштування.",
                "Keep your menu key and command prefix handy. Change them in Manager → Settings.", "Zapamiętaj klawisz menu i prefiks komend. Zmienisz je w Menedżerze → Ustawienia.");
        put("tut.6.1", "%s открывает GUI в игре. Нажми на поле клавиши в настройках, чтобы назначить другую.", "%s відкриває GUI у грі. Натисни поле клавіші в налаштуваннях, щоб призначити іншу.",
                "%s opens the GUI in game. Click the key field in settings to choose another key.", "%s otwiera GUI w grze. Kliknij pole klawisza w ustawieniach, aby wybrać inny.");
        put("tut.6.2", "Напиши %2$shelp в игровой чат, чтобы увидеть команды. Поле «Префикс» меняет символ перед командой.", "Напиши %2$shelp в ігровий чат, щоб побачити команди. Поле «Префікс» змінює символ перед командою.",
                "Type %2$shelp in game chat to see the commands. The Prefix field changes the character before each command.", "Wpisz %2$shelp na czacie gry, aby zobaczyć komendy. Pole Prefiks zmienia znak przed komendą.");
        put("tut.6.3", "Категория Пати: создай отряд и зови друзей по PIN", "Категорія Паті: створи загін і клич друзів за PIN",
                "Party category: create a squad and invite friends by PIN", "Kategoria Drużyna: utwórz drużynę i zapraszaj znajomych przez PIN");
    }
}
