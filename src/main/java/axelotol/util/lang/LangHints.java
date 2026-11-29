package axelotol.util.lang;

final class LangHints {

    private LangHints() {}

    static void load() {
        h1();
        h2();
        h3();
        h4();
        h5();
        h6();
        h7();
        h8();
        h9();
        h10();
        h11();
        render();
        renderHints();
    }

    private static void t(String ru, String ua, String en, String pl) {
        LangDict.t(ru, ua, en, pl);
    }

    private static void render() {
        t("Радар вокруг прицела, метки под игроками или оба варианта", "Радар навколо прицілу, мітки під гравцями або обидва варіанти", "Crosshair radar, markers below players, or both", "Radar wokół celownika, znaczniki pod graczami lub oba");
        t("Расстояние от тебя до игрока в блоках", "Відстань від тебе до гравця в блоках", "Distance from you to the player in blocks", "Odległość od ciebie do gracza w blokach");
        t("Показывать друзей отдельным цветом", "Показувати друзів окремим кольором", "Show friends in a separate color", "Pokazuj znajomych w osobnym kolorze");
        t("Минимальное превышение над тобой в блоках", "Мінімальна висота над тобою в блоках", "Minimum height above you in blocks", "Minimalna wysokość nad tobą w blokach");
        t("Размер радара и подписей в процентах", "Розмір радара й підписів у відсотках", "Radar and label size as a percentage", "Rozmiar radaru i etykiet w procentach");
        t("Цвет стрелок и меток; по умолчанию из темы клиента", "Колір стрілок і міток; типово з теми клієнта", "Arrow and marker color; follows the client theme by default", "Kolor strzałek i znaczników; domyślnie z motywu klienta");
        t("Высота, размер и цвет", "Висота, розмір і колір", "Height, size and color", "Wysokość, rozmiar i kolor");
        t("Прямые грани и острый силуэт шляпы", "Прямі грані та гострий силует капелюха", "Straight facets and a pointed hat silhouette", "Proste ściany i spiczasta sylwetka kapelusza");
        t("Тонкая светлая кромка по краю шляпы", "Тонкий світлий край капелюха", "A thin bright rim around the hat", "Cienki jasny brzeg kapelusza");
        t("Тонкие швы между гранями", "Тонкі шви між гранями", "Fine seams between facets", "Cienkie szwy między ścianami");
        t("Ширина полей шляпы", "Ширина полів капелюха", "Hat brim width", "Szerokość ronda");
        t("Высота вершины над полями", "Висота вершини над полями", "Crown height above the brim", "Wysokość czubka nad rondem");
        t("Высота шляпы над головой с учётом шлема", "Висота капелюха над головою з урахуванням шолома", "Hat offset with helmet clearance", "Wysokość kapelusza z uwzględnieniem hełmu");
        t("Плотность материала шляпы", "Щільність матеріалу капелюха", "Hat material opacity", "Krycie materiału kapelusza");
        t("Размер и посадка шляпы", "Розмір і посадка капелюха", "Hat size and fit", "Rozmiar i osadzenie kapelusza");
        t("Информация рядом с игроком", "Інформація поруч із гравцем", "Information beside players", "Informacje obok graczy");
        t("Максимальная дистанция ESP", "Максимальна дистанція ESP", "Maximum ESP distance", "Maksymalna odległość ESP");
        t("Постоянный размер текста независимо от расстояния", "Сталий розмір тексту незалежно від відстані", "Constant text size at every distance", "Stały rozmiar tekstu niezależnie od odległości");
        t("Логотип перед ником пользователей с взаимной видимостью", "Логотип перед ніком користувачів із взаємною видимістю", "Logo before names of mutually visible client users", "Logo przed nickami wzajemnie widocznych użytkowników klienta");
        t("Форма рамки вокруг игрока", "Форма рамки навколо гравця", "Player box style", "Styl ramki gracza");
        t("Свободное пространство вокруг точки прицеливания", "Вільний простір навколо точки прицілювання", "Clear space around the aim point", "Wolna przestrzeń wokół punktu celowania");
        t("Радиус кольца или дуг", "Радіус кільця або дуг", "Ring or arc radius", "Promień pierścienia lub łuków");
        t("Точка внутри выбранной формы", "Точка всередині вибраної форми", "Dot inside the selected shape", "Kropka wewnątrz wybranego kształtu");
        t("Диаметр центральной точки", "Діаметр центральної точки", "Center dot diameter", "Średnica środkowej kropki");
        t("Контрастный край на светлом и тёмном фоне", "Контрастний край на світлому й темному тлі", "Contrasting edge on light and dark backgrounds", "Kontrastowy brzeg na jasnym i ciemnym tle");
        t("Небольшое расширение при движении или атаке", "Невелике розширення при русі чи атаці", "Subtle expansion during movement or attacks", "Niewielkie rozszerzenie przy ruchu lub ataku");
        t("Действия, которые расширяют прицел", "Дії, що розширюють приціл", "Actions that expand the crosshair", "Czynności rozszerzające celownik");
        t("Максимальное расширение прицела", "Максимальне розширення прицілу", "Maximum crosshair expansion", "Maksymalne rozszerzenie celownika");
        t("Меняет цвет при наведении на живую цель", "Змінює колір при наведенні на живу ціль", "Changes color when aiming at a living target", "Zmienia kolor przy celowaniu w żywy cel");
        t("Цвет прицела на противнике", "Колір прицілу на супротивнику", "Crosshair color on enemies", "Kolor celownika na przeciwniku");
        t("Готовность следующей атаки", "Готовність наступної атаки", "Next attack readiness", "Gotowość następnego ataku");
        t("Короткая отметка после урона по атакованной цели", "Коротка позначка після шкоди атакованій цілі", "Brief mark after the attacked target takes damage", "Krótki znacznik po obrażeniach atakowanego celu");
        t("Длительность отметки попадания в миллисекундах", "Тривалість позначки влучання в мілісекундах", "Hit marker duration in milliseconds", "Czas znacznika trafienia w milisekundach");
        t("Форма, размер и центральная точка", "Форма, розмір і центральна точка", "Shape, size and center dot", "Kształt, rozmiar i środkowa kropka");
        t("Контраст и прозрачность прицела", "Контраст і прозорість прицілу", "Crosshair contrast and opacity", "Kontrast i krycie celownika");
        t("Умеренная реакция на движение и атаку", "Помірна реакція на рух і атаку", "Restrained movement and attack response", "Subtelna reakcja na ruch i atak");
        t("Цель, готовность атаки и подтверждение попадания", "Ціль, готовність атаки та підтвердження влучання", "Target, attack readiness and hit confirmation", "Cel, gotowość ataku i potwierdzenie trafienia");
        t("Поведение стандартного прицела", "Поведінка стандартного прицілу", "Vanilla crosshair behavior", "Zachowanie domyślnego celownika");
    }

    private static void h1() {
        t("Neuro берёт шаг мыши и физпрофиль из обученной модели", "Neuro бере крок мишки і фізпрофіль з навченої моделі", "Neuro takes mouse step and physics profile from the trained model", "Neuro pobiera krok myszy i profil fizyki z wytrenowanego modelu");
        t("Автоматическая остановка для нанесения критов", "Автоматична зупинка для нанесення критів", "Auto stop to land crits", "Automatyczny stop dla krytów");
        t("Автоматическая фокусировка ротаций на цели", "Автоматичне фокусування ротацій на цілі", "Auto focus rotations on target", "Automatyczne skupienie rotacji na celu");
        t("Автоматически выключать модуль после использования", "Автоматично вимикати модуль після використання", "Auto disable the module after use", "Automatycznie wyłącz modułu po użyciu");
        t("Автоматический взлёт на элитре прямо из воды", "Автоматичний зліт на елітрі прямо з води", "Auto elytra takeoff straight out of water", "Automatyczny start na elytrze z wody");
        t("Автоматический взлёт при надетой элитре", "Автоматичний зліт при надітій елітрі", "Auto takeoff when elytra is equipped", "Automatyczny start z założoną elytrą");
        t("Автоматическое использование фейерверка при полёте", "Автоматичне використання феєрверка при польоті", "Auto firework use while flying", "Automatyczne użycie fajerwerku w locie");
        t("Автоматическое обнаружение FunTime и HolyWorld предметов", "Автоматичне виявлення FunTime і HolyWorld предметів", "Auto detect FunTime and HolyWorld items", "Automatyczna detekcja przedmiotów FunTime i HolyWorld");
        t("Автоопределение аукциона и память цен", "Автовизначення аукціону і памʼять цін", "Auction auto detect and price memory", "Auto detekcja aukcji i pamięć cen");
        t("Анимировать рамку подсветки", "Анімувати рамку підсвітки", "Animate the highlight frame", "Animuj ramkę podświetlenia");
        t("Атаковать только крит-ударами", "Атакувати тільки крит-ударами", "Attack with crit hits only", "Atakuj tylko krytami");
        t("Атаковать только критами", "Атакувати тільки критами", "Attack with crits only", "Atakuj tylko krytami");
        t("Базовый цвет метки и проекции", "Базовий колір мітки і проєкції", "Base color of the marker and projection", "Bazowy kolor znacznika i projekcji");
        t("Без слэша", "Без слеша", "Without slash", "Bez ukośnika");
        t("Безопасные действия для защиты от AFK", "Безпечні дії для захисту від AFK", "Safe actions for AFK protection", "Bezpieczne akcje chroniące od AFK");
        t("Бинд быстрой активации режима перегона", "Бінд швидкої активації режиму перегону", "Bind for quick overshoot mode", "Bind szybkiej aktywacji trybu przesady");
        t("Брать оттенок тумана из шейдера неба", "Брати відтінок туману з шейдера неба", "Take fog tint from the sky shader", "Pobierz odcień mgły z shadera nieba");
        t("Будет принимать запросы только от друзей", "Буде приймати запити тільки від друзів", "Accept requests from friends only", "Przyjmuj zapytania tylko od znajomych");
        t("Вернуть тотем/щит в левую руку после удара", "Повернути тотем/щит у ліву руку після удару", "Return totem/shield to off hand after the hit", "Wróć totem/tarczę do lewej ręki po ciosie");
        t("Вертикальная скорость", "Вертикальна швидкість", "Vertical speed", "Prędkość pionowa");
        t("Вертикальная скорость плавания", "Вертикальна швидкість плавання", "Vertical swim speed", "Pionowa prędkość pływania");
        t("Вертикальный луч от игрока к земле", "Вертикальний промінь від гравця до землі", "Vertical beam from the player to the ground", "Pionowy promień od gracza do ziemi");
        t("Взмах рукой при действии", "Замах рукою при дії", "Swing hand on action", "Zamach ręką przy akcji");
        t("Вид выделения блока", "Вид виділення блока", "Block highlight look", "Wygląd wyróżnienia bloku");
        t("Вид процедурного неба", "Вид процедурного неба", "Procedural sky look", "Wygląd proceduralnego nieba");
        t("Внешний вид подсветки", "Зовнішній вигляд підсвітки", "Highlight appearance", "Wygląd podświetlenia");
        t("Возвращать предыдущий слот после еды", "Повертати попередній слот після їжі", "Restore the previous slot after eating", "Przywróć poprzedni slot po jedzeniu");
        t("Воспроизвести выбранный звук", "Відтворити вибраний звук", "Play the selected sound", "Odtwórz wybrany dźwięk");
        t("Воспроизвести звук включения", "Відтворити звук увімкнення", "Play the enable sound", "Odtwórz dźwięk włączenia");
        t("Воспроизвести звук выключения", "Відтворити звук вимкнення", "Play the disable sound", "Odtwórz dźwięk wyłączenia");
        t("Время жизни (сек)", "Час життя (сек)", "Lifetime (s)", "Czas życia (s)");
        t("Время жизни частиц в секундах", "Час життя частинок у секундах", "Particle lifetime in seconds", "Czas życia cząstek w sekundach");
        t("Время жизни эффекта", "Час життя ефекту", "Effect lifetime", "Czas życia efektu");
        t("Всегда добавлять вас и друзей в конец Tab, если сервер скрыл их из-за лимита", "Завжди додавати вас і друзів у кінець Tab, якщо сервер сховав їх через ліміт", "Always append you and friends to Tab if the server hid them due to the limit", "Zawsze dodawaj siebie i znajomych na koniec Tab, gdy serwer ukrył ich z powodu limitu");
        t("Всплывашка, если чат не открыт", "Сплививашка, якщо чат не відкритий", "Popup when the chat is closed", "Popup, gdy czat jest zamknięty");
        t("Вторичный фон интерфейса", "Вторинний фон інтерфейсу", "Secondary interface background", "Drugorzędne tło interfejsu");
        t("Второй предмет", "Другий предмет", "Second item", "Drugi przedmiot");
        t("Вы замораживаетесь на месте", "Ви заморожуєтесь на місці", "You freeze in place", "Zamarzasz w miejscu");
        t("Выберите зелья для автоброса", "Виберіть зілля для автокидання", "Pick potions for auto throw", "Wybierz mikstury do auto rzutu");
        t("Выберите направление обхода", "Виберіть напрямок обходу", "Pick the bypass direction", "Wybierz kierunek obejścia");
        t("Выберите настройки", "Виберіть налаштування", "Pick settings", "Wybierz ustawienia");
        t("Выберите предметы, которые вор будет подбирать", "Виберіть предмети, які злодій буде підбирати", "Pick items the thief will collect", "Wybierz przedmioty, które zbierze złodziej");
        t("Выберите режим коррекции движения", "Виберіть режим корекції руху", "Pick the movement fix mode", "Wybierz tryb korekty ruchu");
        t("Выберите режим наводки", "Виберіть режим наведення", "Pick the aim mode", "Wybierz tryb celowania");
        t("Выберите режим обхода", "Виберіть режим обходу", "Pick the bypass mode", "Wybierz tryb obejścia");
    }

    private static void h2() {
        t("Выберите режим передвижения в инвентаре", "Виберіть режим руху в інвентарі", "Pick the inventory movement mode", "Wybierz tryb ruchu w ekwipunku");
        t("Выберите режим передвижения по воде", "Виберіть режим руху по воді", "Pick the water movement mode", "Wybierz tryb ruchu po wodzie");
        t("Выберите режим полета", "Виберіть режим польоту", "Pick the flight mode", "Wybierz tryb lotu");
        t("Выберите режим скорости", "Виберіть режим швидкості", "Pick the speed mode", "Wybierz tryb prędkości");
        t("Выберите режим уменьшения отдачи", "Виберіть режим зменшення відкату", "Pick the knockback reduce mode", "Wybierz tryb redukcji odrzutu");
        t("Выберите скорость для стрейфа", "Виберіть швидкість для стрейфу", "Pick the strafe speed", "Wybierz prędkość strafe");
        t("Выберите скорость камеры отладки", "Виберіть швидкість камери відладки", "Pick the debug camera speed", "Wybierz prędkość kamery debug");
        t("Выберите тип", "Виберіть тип", "Pick the type", "Wybierz typ");
        t("Выберите тип взмаха", "Виберіть тип замаху", "Pick the swing type", "Wybierz typ zamachu");
        t("Выберите тип стрейфов", "Виберіть тип стрейфів", "Pick the strafe type", "Wybierz typ strafe");
        t("Выберите типы целей", "Виберіть типи цілей", "Pick target types", "Wybierz typy celów");
        t("Выберите точку обхода в режиме Matrix", "Виберіть точку обходу в режимі Matrix", "Pick the bypass point in Matrix mode", "Wybierz punkt obejścia w trybie Matrix");
        t("Выберите элементы для игнорирования", "Виберіть елементи для ігнорування", "Pick elements to ignore", "Wybierz elementy do ignorowania");
        t("Выберите, в каких случаях произойдет выход", "Виберіть, у яких випадках відбудеться вихід", "Pick when the leave happens", "Wybierz, kiedy nastąpi wyjście");
        t("Выбирает режим", "Вибирає режим", "Picks the mode", "Wybiera tryb");
        t("Выбирает тип стила", "Вибирає тип стилю", "Picks the style type", "Wybiera typ stylu");
        t("Выбирете точку куда будет идти стрейф", "Виберіть точку куди буде йти стрейф", "Pick where the strafe goes", "Wybierz punkt, do którego idzie strafe");
        t("Выгода — дешевле рынка, Дешёвые — минимальная цена на странице", "Вигода — дешевше ринку, Дешеві — мінімальна ціна на сторінці", "Profit — below market, Cheap — lowest price on the page", "Zysk — poniżej rynku, Tanie — najniższa cena na stronie");
        t("Выделяет твой ник в тексте сообщений", "Виділяє твій нік у тексті повідомлень", "Highlights your name in message text", "Wyróżnia twój nick w treści wiadomości");
        t("Выключает функцию при дисконнекте", "Вимикає функцію при дисконекті", "Disables the module on disconnect", "Wyłącza funkcję przy rozłączeniu");
        t("Выключаться при нехватке ресурсов вместо ожидания", "Вимикатися при браку ресурсів замість очікування", "Disable when out of resources instead of waiting", "Wyłącz przy braku zasobów zamiast czekać");
        t("Высота набора, нагрудник и защита от крыши", "Висота набору, нагрудник і захист від даху", "Climb height, chestplate and roof guard", "Wysokość, napierśnik i ochrona dachu");
        t("Высота полёта над целью", "Висота польоту над ціллю", "Flight height above the target", "Wysokość lotu nad celem");
        t("Горизонтальная скорость", "Горизонтальна швидкість", "Horizontal speed", "Prędkość pozioma");
        t("Горизонтальная скорость плавания", "Горизонтальна швидкість плавання", "Horizontal swim speed", "Pozioma prędkość pływania");
        t("Готовая цветовая сцена", "Готова колірна сцена", "Ready-made color scene", "Gotowa scena kolorów");
        t("Готовый стиль GUI и HUD", "Готовий стиль GUI і HUD", "Ready-made GUI and HUD style", "Gotowy styl GUI i HUD");
        t("Градиент безопасного и опасного состояния", "Градієнт безпечного і небезпечного стану", "Gradient of safe and danger states", "Gradient stanu bezpiecznego i zagrożenia");
        t("Громкость", "Гучність", "Volume", "Głośność");
        t("Громкость звуков", "Гучність звуків", "Sound volume", "Głośność dźwięków");
        t("Громкость приглушённых звуков в процентах. При изменении играет пример, чтобы услышать результат", "Гучність приглушених звуків у відсотках. При зміні грає приклад, щоб почути результат", "Volume of muffled sounds in percent. Plays a sample on change so you hear the result", "Głośność stłumionych dźwięków w procentach. Przy zmianie gra próbka, by usłyszeć efekt");
        t("Дальность атаки до цели", "Дальність атаки до цілі", "Attack range to the target", "Zasięg ataku do celu");
        t("Дальность поиска цели во время полета на элитре", "Дальність пошуку цілі під час польоту на елітрі", "Target search range while flying on elytra", "Zasięg szukania celu w locie na elytrze");
        t("Дистанция взрыва", "Дистанція вибуху", "Explode distance", "Odległość wybuchu");
        t("Дистанция для постановки паутины", "Дистанція для постановки павутини", "Distance to place the web", "Odległość stawiania pajęczyny");
        t("Дистанция поиска цели", "Дистанція пошуку цілі", "Target search distance", "Odległość szukania celu");
        t("Дистанция поиска, упреждение и ротации", "Дистанція пошуку, упередження і ротації", "Search distance, lead and rotations", "Zasięg szukania, wyprzedzenie i rotacje");
        t("Дистанция полного тумана в блоках", "Дистанція повного туману в блоках", "Full fog distance in blocks", "Odległość pełnej mgły w blokach");
        t("Дистанция появления тумана в блоках", "Дистанція появи туману в блоках", "Fog start distance in blocks", "Odległość początku mgły w blokach");
        t("Дистанция совершения удара по цели", "Дистанція здійснення удару по цілі", "Distance at which the hit lands", "Odległość wykonania ciosu");
        t("Дистанция установки", "Дистанція встановлення", "Place distance", "Odległość stawiania");
        t("Дистанция через стену", "Дистанція через стіну", "Distance through the wall", "Odległość przez ścianę");
        t("Длина штрихов", "Довжина штрихів", "Dash length", "Długość kresek");
        t("Длительность анимации удара", "Тривалість анімації удару", "Hit animation duration", "Czas animacji ciosu");
        t("Длительность радиусных эффектов в секундах", "Тривалість радіусних ефектів у секундах", "Radius effect duration in seconds", "Czas efektów promienia w sekundach");
        t("Длительность таймера трапки в секундах", "Тривалість таймера трапки в секундах", "Trap timer duration in seconds", "Czas timera pułapki w sekundach");
    }

    private static void h3() {
        t("Для каких сущностей строить путь", "Для яких сутностей будувати шлях", "Which entities to path for", "Dla jakich istot budować ścieżkę");
        t("Добавить/удалить друга", "Додати/видалити друга", "Add/remove a friend", "Dodaj/usuń znajomego");
        t("Добавляет время перед сообщением", "Додає час перед повідомленням", "Adds a timestamp before the message", "Dodaje czas przed wiadomością");
        t("Добавляет плавное движение плаща", "Додає плавний рух плаща", "Adds smooth cape motion", "Dodaje płynny ruch peleryny");
        t("Добавляет случайные символы в конце для обхода анти-спама", "Додає випадкові символи в кінці для обходу анти-спаму", "Adds random characters at the end to bypass anti-spam", "Dodaje losowe znaki na końcu, by ominąć anty-spam");
        t("Дополнительная дистанция удара при полете", "Додаткова дистанція удару при польоті", "Extra hit distance while flying", "Dodatkowy zasięg ciosu w locie");
        t("Дополнительные настройки работы с тотемом", "Додаткові налаштування роботи з тотемом", "Extra totem handling options", "Dodatkowe ustawienia pracy z totemem");
        t("Дополнительные пост-эффекты", "Додаткові пост-ефекти", "Extra post effects", "Dodatkowe post-efekty");
        t("Дополнительные свойства цвета", "Додаткові властивості кольору", "Extra color properties", "Dodatkowe właściwości koloru");
        t("Дополнительный рич, упреждение и запуск фейерверков", "Додатковий рич, упередження і запуск феєрверків", "Extra reach, lead and firework launches", "Dodatkowy zasięg, wyprzedzenie i fajerwerki");
        t("Дополнительный цвет голограммы", "Додатковий колір голограми", "Extra hologram color", "Dodatkowy kolor hologramu");
        t("Дополнительный цвет интерфейса", "Додатковий колір інтерфейсу", "Extra interface color", "Dodatkowy kolor interfejsu");
        t("Дополнительный цвет эффекта", "Додатковий колір ефекту", "Extra effect color", "Dodatkowy kolor efektu");
        t("Есть из хотбара, иначе только с левой руки", "Їсти з хотбара, інакше тільки з лівої руки", "Eat from the hotbar, otherwise off hand only", "Jedz z hotbaru, inaczej tylko z lewej ręki");
        t("Задержка взрыва (тики)", "Затримка вибуху (тіки)", "Explode delay (ticks)", "Opóźnienie wybuchu (ticki)");
        t("Задержка возврата исходного предмета после добычи", "Затримка повернення початкового предмета після добування", "Delay before restoring the original item after mining", "Opóźnienie powrotu przedmiotu po kopaniu");
        t("Задержка между выстрелами", "Затримка між вистрілами", "Delay between shots", "Opóźnienie między strzałami");
        t("Задержка между запросами", "Затримка між запитами", "Delay between requests", "Opóźnienie między zapytaniami");
        t("Задержка между кликами", "Затримка між кліками", "Delay between clicks", "Opóźnienie między klikami");
        t("Задержка между кликами по слоту", "Затримка між кліками по слоту", "Delay between slot clicks", "Opóźnienie między klikami slotu");
        t("Задержка между отправкой сообщений в секундах", "Затримка між відправкою повідомлень у секундах", "Delay between sent messages in seconds", "Opóźnienie między wiadomościami w sekundach");
        t("Задержка между постановкой", "Затримка між постановкою", "Delay between placements", "Opóźnienie między stawianiem");
        t("Задержка перед броском жемчуга после ветрового заряда", "Затримка перед кидком жемчуга після вітрового заряду", "Delay before the pearl throw after a wind charge", "Opóźnienie rzutu perły po ładunku wiatru");
        t("Задержка установки (тики)", "Затримка встановлення (тіки)", "Place delay (ticks)", "Opóźnienie stawiania (ticki)");
        t("Замораживать движение в воздухе на дистанции атаки для 100% точности", "Заморожувати рух у повітрі на дистанції атаки для 100% точності", "Freeze air movement at attack range for 100% accuracy", "Zamroź ruch w powietrzu w zasięgu ataku dla 100% celności");
        t("Звук при появлении оповещения", "Звук при появі оповіщення", "Sound when a notification appears", "Dźwięk przy powiadomieniu");
        t("Игнорировать лоты дешевле (0 — без ограничения)", "Ігнорувати лоти дешевше (0 — без обмеження)", "Ignore lots cheaper than this (0 — no limit)", "Ignoruj oferty tańsze (0 — bez limitu)");
        t("Игнорировать лоты дороже (0 — без ограничения)", "Ігнорувати лоти дорожче (0 — без обмеження)", "Ignore lots pricier than this (0 — no limit)", "Ignoruj oferty droższe (0 — bez limitu)");
        t("Игнорировать мобов и животных", "Ігнорувати мобів і тварин", "Ignore mobs and animals", "Ignoruj moby i zwierzęta");
        t("Имя и превышение по высоте", "Імʼя і перевищення по висоті", "Name and height excess", "Nazwa i przewyższenie");
        t("Интервал использования фейерверка (мс)", "Інтервал використання феєрверка (мс)", "Firework use interval (ms)", "Interwał użycia fajerwerku (ms)");
        t("Интервал между действиями скролла", "Інтервал між діями скролу", "Interval between scroll actions", "Interwał między akcjami scrolla");
        t("Искать запрос в title и subtitle", "Шукати запит у title і subtitle", "Search the query in title and subtitle", "Szukaj zapytania w title i subtitle");
        t("Искать запрос в боссбаре", "Шукати запит у босбарі", "Search the query in the bossbar", "Szukaj zapytania w bossbarze");
        t("Искать запрос над хотбаром", "Шукати запит над хотбаром", "Search the query above the hotbar", "Szukaj zapytania nad hotbarem");
        t("Исключения из поиска", "Виключення з пошуку", "Search exceptions", "Wyjątki wyszukiwania");
        t("Использовать свои параметры тумана", "Використовувати свої параметри туману", "Use custom fog parameters", "Użyj własnych parametrów mgły");
        t("История отбора и точности модели", "Історія відбору і точності моделі", "Model selection and accuracy history", "Historia doboru i celności modelu");
        t("Как быстро дышит эффект", "Як швидко дихає ефект", "How fast the effect breathes", "Jak szybko oddycha efekt");
        t("Как быстро предмет ложится на землю", "Як швидко предмет лягає на землю", "How fast the item settles on the ground", "Jak szybko przedmiot ląduje na ziemi");
        t("Как ведут себя предметы", "Як поводяться предмети", "How items behave", "Jak zachowują się przedmioty");
        t("Как выглядит прицел", "Як виглядає приціл", "How the crosshair looks", "Jak wygląda celownik");
        t("Как долго помнить цены для сравнения", "Як довго помʼятати ціни для порівняння", "How long to remember prices for comparison", "Jak długo pamiętać ceny do porównania");
        t("Как считать рыночную цену предмета", "Як вважати ринкову ціну предмета", "How to compute the item market price", "Jak liczyć cenę rynkową przedmiotu");
        t("Какие звуки приглушать", "Які звуки приглушати", "Which sounds to muffle", "Które dźwięki tłumić");
        t("Какие лоты не считать выгодными", "Які лоти не вважати вигідними", "Which lots are not counted as profitable", "Których ofert nie liczyć jako zysk");
        t("Какой эффект варить", "Який ефект варити", "Which effect to brew", "Jaki efekt warzyć");
        t("Камера проходит сквозь блоки", "Камера проходить крізь блоки", "The camera passes through blocks", "Kamera przechodzi przez bloki");
    }

    private static void h4() {
        t("Клавиша анти полета", "Клавіша анти польоту", "Anti fly key", "Klawisz anty lotu");
        t("Клавиша божьей ауры", "Клавіша божої аури", "God aura key", "Klawisz boskiej aury");
        t("Клавиша взрывной трапки", "Клавіша вибухової трапки", "Explosive trap key", "Klawisz wybuchowej pułapki");
        t("Клавиша взрывной штучки", "Клавіша вибухової штучки", "Explosive gadget key", "Klawisz wybuchowego gadżetu");
        t("Клавиша дезориентации", "Клавіша дезорієнтації", "Disorient key", "Klawisz dezorientacji");
        t("Клавиша для восстановления клиента", "Клавіша для відновлення клієнта", "Client recovery key", "Klawisz przywracania klienta");
        t("Клавиша для свободного обзора", "Клавіша для вільного огляду", "Free look key", "Klawisz swobodnego widoku");
        t("Клавиша для увеличения камеры", "Клавіша для збільшення камери", "Camera zoom key", "Klawisz zoomu kamery");
        t("Клавиша зелья ассасина", "Клавіша зілля асасина", "Assassin potion key", "Klawisz mikstury asasyna");
        t("Клавиша зелья гнева", "Клавіша зілля гніву", "Rage potion key", "Klawisz mikstury gniewu");
        t("Клавиша зелья палладина", "Клавіша зілля паладина", "Paladin potion key", "Klawisz mikstury paladyna");
        t("Клавиша зелья радиации", "Клавіша зілля радіації", "Radiation potion key", "Klawisz mikstury radiacji");
        t("Клавиша обычной трапки", "Клавіша звичайної трапки", "Normal trap key", "Klawisz zwykłej pułapki");
        t("Клавиша огненного смерча", "Клавіша вогняного смерчу", "Fire tornado key", "Klawisz ognistej trąby");
        t("Клавиша пласта", "Клавіша пласта", "Slab key", "Klawisz pokładu");
        t("Клавиша пузыря опыта", "Клавіша бульбашки досвіду", "Experience bubble key", "Klawisz bańki doświadczenia");
        t("Клавиша рюкзака 1 уровня", "Клавіша рюкзака 1 рівня", "Level 1 backpack key", "Klawisz plecaka 1 poziomu");
        t("Клавиша рюкзака 2 уровня", "Клавіша рюкзака 2 рівня", "Level 2 backpack key", "Klawisz plecaka 2 poziomu");
        t("Клавиша рюкзака 3 уровня", "Клавіша рюкзака 3 рівня", "Level 3 backpack key", "Klawisz plecaka 3 poziomu");
        t("Клавиша рюкзака 4 уровня", "Клавіша рюкзака 4 рівня", "Level 4 backpack key", "Klawisz plecaka 4 poziomu");
        t("Клавиша светильника Джека", "Клавіша світильника Джека", "Jack o'lantern key", "Klawisz latarni Jacka");
        t("Клавиша свитка опыта", "Клавіша сувою досвіду", "Experience scroll key", "Klawisz zwoju doświadczenia");
        t("Клавиша святой воды", "Клавіша святої води", "Holy water key", "Klawisz święconej wody");
        t("Клавиша снежка", "Клавіша сніжка", "Snowball key", "Klawisz śnieżki");
        t("Клавиша снотворного", "Клавіша снодійного", "Sleeping draught key", "Klawisz środka nasennego");
        t("Клавиша стана", "Клавіша стану", "Stun key", "Klawisz ogłuszenia");
        t("Клавиша трапки", "Клавіша трапки", "Trap key", "Klawisz pułapki");
        t("Клавиша хлопушки", "Клавіша хлопавки", "Popper key", "Klawisz strzelby konfetti");
        t("Клавиша явной пыли", "Клавіша явного пилу", "Reveal dust key", "Klawisz pyłu ujawnienia");
        t("Клиент подменяет время суток мира", "Клієнт підміняє час доби світу", "The client overrides the world time of day", "Klient podmienia porę dnia świata");
        t("Клиент подменяет погоду мира", "Клієнт підміняє погоду світу", "The client overrides the world weather", "Klient podmienia pogodę świata");
        t("Кнопка для броска", "Кнопка для кидка", "Throw button", "Przycisk rzutu");
        t("Кнопка для заряда ветра", "Кнопка для заряду вітру", "Wind charge button", "Przycisk ładunku wiatru");
        t("Кнопка для использования фейерверка", "Кнопка для використання феєрверка", "Firework use button", "Przycisk użycia fajerwerku");
        t("Кнопка для комбо Заряд Ветра + Жемчуг", "Кнопка для комбо Заряд Вітру + Перл", "Wind Charge + Pearl combo button", "Przycisk combo Ładunek Wiatru + Perła");
        t("Кнопка для обмена предметов", "Кнопка для обміну предметів", "Item swap button", "Przycisk zamiany przedmiotów");
        t("Кнопка для обычного ветрового прыжка", "Кнопка для звичайного вітрового стрибка", "Normal wind jump button", "Przycisk zwykłego skoku wiatru");
        t("Кнопка для смены элитры/нагрудника", "Кнопка для зміни елітри/нагрудника", "Elytra/chestplate swap button", "Przycisk zamiany elytry/napierśnika");
        t("Когда спавнить партиклы", "Коли спавнити партикли", "When to spawn particles", "Kiedy spawnować cząstki");
        t("Кол-во партиклов в секунду при ходьбе", "К-сть партиклів на секунду при ходьбі", "Particles per second while walking", "Cząstek na sekundę przy chodzeniu");
        t("Кол-во партиклов при ударе", "К-сть партиклів при ударі", "Particles on hit", "Cząstek przy ciosie");
        t("Колесо вниз переносит все одинаковые стаки", "Колесо вниз переносить усі однакові стаки", "Wheel down moves all matching stacks", "Kółko w dół przenosi wszystkie te same stacki");
        t("Количество искр и сегментов волны", "Кількість іскр і сегментів хвилі", "Spark count and wave segments", "Liczba iskier i segmentów fali");
        t("Количество монет для ставки", "Кількість монет для ставки", "Coins to bet", "Liczba monet do zakładu");
        t("Количество тиков симуляции", "Кількість тіків симуляції", "Simulation tick count", "Liczba ticków symulacji");
        t("Количество частиц", "Кількість частинок", "Particle count", "Liczba cząstek");
        t("Кольцо вокруг прицела с направлением на игроков", "Кільце навколо прицілу з напрямком на гравців", "Ring around the crosshair pointing at players", "Pierścień wokół celownika wskazujący graczy");
        t("Композиция эффекта попадания", "Композиція ефекту попадання", "Hit effect composition", "Kompozycja efektu trafienia");
    }

    private static void h5() {
        t("Круг под игроком", "Коло під гравцем", "Circle under the player", "Koło pod graczem");
        t("Куда накладывать шейдер", "Куди накладати шейдер", "Where to apply the shader", "Gdzie nałożyć shader");
        t("Легитный — W-tap с человеческой вариативностью, Funtime — рандомизированный профиль, Пакетный — мгновенный reset с отложенным восстановлением", "Легітний — W-tap з людською варіативністю, Funtime — рандомізований профіль, Пакетний — миттєвий reset з відкладеним відновленням", "Legit — W-tap with human variance, Funtime — randomized profile, Packet — instant reset with delayed recovery", "Legit — W-tap z ludzką zmiennością, Funtime — losowy profil, Pakietowy — natychmiastowy reset z opóźnionym odzyskiem");
        t("Лежащие предметы повёрнуты по-разному", "Лежачі предмети повернуті по-різному", "Dropped items are rotated differently", "Leżące przedmioty są różnie obrócone");
        t("Лимит спавна партиклов за тик", "Ліміт спавну партиклів за тік", "Particle spawn limit per tick", "Limit spawnu cząstek na tick");
        t("Логика поиска выгодных лотов", "Логіка пошуку вигідних лотів", "Profitable lot search logic", "Logika szukania korzystnych ofert");
        t("Макс. кол-во в одном пакете", "Макс. к-сть в одному пакеті", "Max count in one packet", "Maks. liczba w jednej paczce");
        t("Максимальная дальность серверных визуалов", "Максимальна дальність серверних візуалів", "Max range of server visuals", "Maks. zasięg wizualizacji serwerowych");
        t("Максимальная дистанция для активации авто-выхода", "Максимальна дистанція для активації авто-виходу", "Max distance to trigger auto leave", "Maks. odległość aktywacji auto wyjścia");
        t("Максимальная дистанция до сущности", "Максимальна дистанція до сутності", "Max distance to the entity", "Maks. odległość do istoty");
        t("Максимальная дистанция объектов", "Максимальна дистанція обʼєктів", "Max object distance", "Maks. odległość obiektów");
        t("Максимальная дистанция отображения", "Максимальна дистанція відображення", "Max display distance", "Maks. odległość wyświetlania");
        t("Максимальное расстояние до игрока", "Максимальна відстань до гравця", "Max distance to the player", "Maks. odległość do gracza");
        t("Максимальное расстояние до опасного динамита", "Максимальна відстань до небезпечного динаміту", "Max distance to dangerous TNT", "Maks. odległość do groźnego TNT");
        t("Максимальное расстояние до опасного кристалла", "Максимальна відстань до небезпечного кристала", "Max distance to a dangerous crystal", "Maks. odległość do groźnego kryształu");
        t("Максимальное расстояние до опасной вагонетки", "Максимальна відстань до небезпечної вагонетки", "Max distance to a dangerous minecart", "Maks. odległość do groźnego wagonika");
        t("Максимальный размер круга", "Максимальний розмір кола", "Max circle size", "Maks. rozmiar koła");
        t("Максимальный размер эффекта", "Максимальний розмір ефекту", "Max effect size", "Maks. rozmiar efektu");
        t("Максимальный урон по себе", "Максимальна шкода по собі", "Max self damage", "Maks. obrażenia własne");
        t("Максимум отправок за сессию", "Максимум відправок за сесію", "Max sends per session", "Maks. wysyłek na sesję");
        t("Маркер предполагаемого столкновения", "Маркер передбачуваного зіткнення", "Predicted collision marker", "Marker przewidywanej kolizji");
        t("Масштаб эффекта", "Масштаб ефекту", "Effect scale", "Skala efektu");
        t("Мелкая точка по центру", "Дрібна точка по центру", "Small dot in the center", "Mała kropka w centrum");
        t("Меняет цвет зоны, когда противник вошёл внутрь", "Змінює колір зони, коли противник увійшов усередину", "Changes the zone color when an enemy steps inside", "Zmienia kolor strefy, gdy wróg wejdzie do środka");
        t("Меняет цвет, когда прицел на игроке", "Змінює колір, коли приціл на гравці", "Changes color when the crosshair is on a player", "Zmienia kolor, gdy celownik jest na graczu");
        t("Минимальная высота опасного падения", "Мінімальна висота небезпечного падіння", "Min height of a dangerous fall", "Min. wysokość groźnego upadku");
        t("Минимальное здоровье для взятия тотема", "Мінімальне здоровʼя для взяття тотема", "Min health to take a totem", "Min. zdrowie do wzięcia totemu");
        t("Минимальный бафф для свапа", "Мінімальний баф для свапа", "Min buff for the swap", "Min. buff do zamiany");
        t("Минимальный остаток прочности инструмента в процентах", "Мінімальний залишок міцності інструмента у відсотках", "Min remaining tool durability in percent", "Min. pozostała wytrzymałość narzędzia w procentach");
        t("Минимальный урон по врагу", "Мінімальна шкода по ворогу", "Min damage to the enemy", "Min. obrażenia wroga");
        t("Множитель скорости вращения и пульсации", "Множник швидкості обертання і пульсації", "Rotation and pulse speed multiplier", "Mnożnik prędkości obrotu i pulsowania");
        t("Мс до возврата тотема/щита", "Мс до повернення тотема/щита", "Ms before the totem/shield returns", "Ms do powrotu totemu/tarczy");
        t("Мс до восстановления", "Мс до відновлення", "Ms before recovery", "Ms do odzysku");
        t("Мс до остановки", "Мс до зупинки", "Ms before the stop", "Ms do zatrzymania");
        t("Мс между попытками", "Мс між спробами", "Ms between attempts", "Ms między próbami");
        t("Мс ожидания остановки", "Мс очікування зупинки", "Ms of stop wait", "Ms oczekiwania na stop");
        t("Мс перед отправкой", "Мс перед відправкою", "Ms before sending", "Ms przed wysłaniem");
        t("Мс перед свапом", "Мс перед свапом", "Ms before the swap", "Ms przed zamianą");
        t("Мс после свапа", "Мс після свапа", "Ms after the swap", "Ms po zamianie");
        t("Мягкий bloom по ярким участкам", "Мʼякий bloom по яскравих ділянках", "Soft bloom over bright areas", "Miękki bloom na jasnych obszarach");
        t("Мягкость переходов шейдера", "Мʼякість переходів шейдера", "Shader transition softness", "Miękkość przejść shadera");
        t("На ком будет отображаться шляпа", "На кому буде відображатися капелюх", "Who shows the hat", "Na kim pokazywać kapelusz");
        t("На ком отображать кастомный плащ", "На кому відображати кастомний плащ", "Who shows the custom cape", "Na kim pokazywać własną pelerynę");
        t("На чьей броне показывать шейдер", "На чиїй броні показувати шейдер", "Whose armor shows the shader", "Na czyjej zbroi pokazywać shader");
        t("Набор звуков переключения", "Набір звуків перемикання", "Toggle sound set", "Zestaw dźwięków przełączania");
        t("Название и время полёта над объектом", "Назва і час польоту над обʼєктом", "Name and flight time over the object", "Nazwa i czas lotu nad obiektem");
        t("Насколько выше тебя должен быть игрок", "Наскільки вище тебе має бути гравець", "How much higher than you the player must be", "O ile wyżej od ciebie musi być gracz");
        t("Насколько лот должен быть дешевле рынка", "Наскільки лот має бути дешевше ринку", "How far below market the lot must be", "O ile oferta musi być tańsza od rynku");
    }

    private static void h6() {
        t("Насколько плотно окрашен туман", "Наскільки щільно пофарбований туман", "How densely the fog is tinted", "Jak gęsto zabarwiona jest mgła");
        t("Насколько руки непрозрачные (меньше - видно мир сквозь них)", "Наскільки руки непрозорі (менше — видно світ крізь них)", "How opaque the hands are (lower — the world shows through)", "Jak nieprzezroczyste są ręce (mniej — świat widać przez nie)");
        t("Насколько шейдер перекрывает мир", "Наскільки шейдер перекриває світ", "How much the shader covers the world", "Jak mocno shader zakrywa świat");
        t("Настройка дистанции поиска", "Налаштування дистанції пошуку", "Search distance setup", "Ustawienia zasięgu szukania");
        t("Настройка дистанции удара", "Налаштування дистанції удару", "Hit distance setup", "Ustawienia zasięgu ciosu");
        t("Настройка значения X для второстепенной руки", "Налаштування значення X для другорядної руки", "Off hand X value", "Wartość X dla drugiej ręki");
        t("Настройка значения X для основной руки", "Налаштування значення X для основної руки", "Main hand X value", "Wartość X dla głównej ręki");
        t("Настройка значения Y для второстепенной руки", "Налаштування значення Y для другорядної руки", "Off hand Y value", "Wartość Y dla drugiej ręki");
        t("Настройка значения Y для основной руки", "Налаштування значення Y для основної руки", "Main hand Y value", "Wartość Y dla głównej ręki");
        t("Настройка значения Z для второстепенной руки", "Налаштування значення Z для другорядної руки", "Off hand Z value", "Wartość Z dla drugiej ręki");
        t("Настройка значения Z для основной руки", "Налаштування значення Z для основної руки", "Main hand Z value", "Wartość Z dla głównej ręki");
        t("Настройка расстояния камеры", "Налаштування відстані камери", "Camera distance setup", "Ustawienia odległości kamery");
        t("Настройка скорости передвижения", "Налаштування швидкості руху", "Movement speed setup", "Ustawienia prędkości ruchu");
        t("Настройка элементов интерфейса", "Налаштування елементів інтерфейсу", "Interface element setup", "Ustawienia elementów interfejsu");
        t("Настройки автоматического взлета и фейерверков", "Налаштування автоматичного зльоту і феєрверків", "Auto takeoff and firework setup", "Ustawienia auto startu i fajerwerków");
        t("Настройки движения и поведения частиц", "Налаштування руху і поведінки частинок", "Particle motion and behaviour setup", "Ustawienia ruchu i zachowania cząstek");
        t("Настройки для игроков", "Налаштування для гравців", "Player setup", "Ustawienia dla graczy");
        t("Настройки отображения и цвета", "Налаштування відображення і кольору", "Display and color setup", "Ustawienia wyświetlania i koloru");
        t("Насыщенность прицела", "Насиченість прицілу", "Crosshair saturation", "Nasycenie celownika");
        t("Не выбирать почти сломанные инструменты", "Не вибирати майже зламані інструменти", "Skip nearly broken tools", "Nie wybieraj prawie zepsutych narzędzi");
        t("Не менять выбранный слот на экране", "Не змінювати вибраний слот на екрані", "Do not change the visible selected slot", "Nie zmieniaj widocznego slotu");
        t("Не свапать талисман на мобах", "Не свапати талісман на мобах", "Do not swap the charm on mobs", "Nie zamieniaj talizmanu na mobach");
        t("Небольшой подскок при падении на землю", "Невеликий підскок при падінні на землю", "A small bounce on landing", "Mały odskok przy upadku na ziemię");
        t("Никнейм, который будет заменен на ваш", "Нікнейм, який буде замінений на ваш", "The nickname replaced with yours", "Nick, który zostanie zamieniony na twój");
        t("Обводить привязанные блоки в мире", "Обводити привʼязані блоки у світі", "Outline bound blocks in the world", "Obrysuj przypisane bloki w świecie");
        t("Объекты, дальность и длина прогноза", "Обʼєкти, дальність і довжина прогнозу", "Objects, range and prediction length", "Obiekty, zasięg i długość prognozy");
        t("Одевать нагрудник при выключении", "Одягати нагрудник при вимкненні", "Equip the chestplate on disable", "Zakładaj napierśnik przy wyłączeniu");
        t("Оповещения о потере соединения", "Оповіщення про втрату зʼєднання", "Connection loss alerts", "Powiadomienia o utracie połączenia");
        t("Оповещения о слёте PvP-эффектов", "Оповіщення про злет PvP-ефектів", "Alerts when PvP effects expire", "Powiadomienia o wygaśnięciu efektów PvP");
        t("Оповещения об износе брони", "Оповіщення про зношення броні", "Armor wear alerts", "Powiadomienia o zużyciu zbroi");
        t("Ориентация слотов брони", "Орієнтація слотів броні", "Armor slot orientation", "Orientacja slotów zbroi");
        t("Основной фон интерфейса", "Основний фон інтерфейсу", "Main interface background", "Główne tło interfejsu");
        t("Основной цвет", "Основний колір", "Main color", "Główny kolor");
        t("Основной цвет интерфейса", "Основний колір інтерфейсу", "Main interface color", "Główny kolor interfejsu");
        t("Основной цвет подсветки", "Основний колір підсвітки", "Main highlight color", "Główny kolor podświetlenia");
        t("Основной цвет текста", "Основний колір тексту", "Main text color", "Główny kolor tekstu");
        t("Основной цвет шейдера", "Основний колір шейдера", "Main shader color", "Główny kolor shadera");
        t("Основной цвет эффекта", "Основний колір ефекту", "Main effect color", "Główny kolor efektu");
        t("Основной цвет эффекта шейдера", "Основний колір ефекту шейдера", "Main shader effect color", "Główny kolor efektu shadera");
        t("Основные параметры кругов при прыжке", "Основні параметри кіл при стрибку", "Main parameters of jump circles", "Główne parametry kół przy skoku");
        t("Останавливает движение при закрытии инвентаря", "Зупиняє рух при закритті інвентаря", "Stops movement when the inventory closes", "Zatrzymuje ruch przy zamknięciu ekwipunku");
        t("Остановить WASD", "Зупинити WASD", "Stop WASD", "Zatrzymaj WASD");
        t("Остановить спринт", "Зупинити спринт", "Stop sprint", "Zatrzymaj sprint");
        t("Отключать ваши WASD пока бот работает", "Відключати ваші WASD поки бот працює", "Disable your WASD while the bot runs", "Wyłącz WASD, gdy bot pracuje");
        t("Отключать мышь пока бот работает", "Відключати мишку поки бот працює", "Disable the mouse while the bot runs", "Wyłącz mysz, gdy bot pracuje");
        t("Открывает проводник с папкой текста для спама", "Відкриває проводник з папкою тексту для спаму", "Opens the folder with spam text", "Otwiera folder z tekstem do spamu");
        t("Отображать TargetHUD в 3D пространстве над целью", "Відображати TargetHUD у 3D просторі над ціллю", "Show TargetHUD in 3D above the target", "Pokaż TargetHUD w 3D nad celem");
        t("Отображать пустую руку вне чата", "Відображати порожню руку поза чатом", "Show the empty hand outside chat", "Pokaż pustą rękę poza czatem");
        t("Отображать цель при наведении прицела", "Відображати ціль при наведенні прицілу", "Show the target when aimed at", "Pokaż cel przy najechaniu celownikiem");
    }

    private static void h7() {
        t("Отображение иконки предмета", "Відображення іконки предмета", "Item icon display", "Wyświetlanie ikony przedmiotu");
        t("Отображение количества / прочности", "Відображення кількості / міцності", "Amount / durability display", "Wyświetlanie ilości / wytrzymałości");
        t("Отправить пакет закрытия", "Відправити пакет закриття", "Send the close packet", "Wyślij paczkę zamknięcia");
        t("Отсечение слишком дешёвых и слишком дорогих лотов", "Відсічення надто дешевих і надто дорогих лотів", "Cut off too cheap and too pricey lots", "Odcięcie zbyt tanich i zbyt drogich ofert");
        t("Оттенок внешней границы", "Відтінок зовнішньої межі", "Outer border tint", "Odcień zewnętrznej granicy");
        t("Оттенок внутреннего эффекта", "Відтінок внутрішнього ефекту", "Inner effect tint", "Odcień wewnętrznego efektu");
        t("Оттенок подсветки", "Відтінок підсвітки", "Highlight tint", "Odcień podświetlenia");
        t("Оттенок ручной атмосферы", "Відтінок ручної атмосфери", "Manual atmosphere tint", "Odcień ręcznej atmosfery");
        t("Оттенок тумана", "Відтінок туману", "Fog tint", "Odcień mgły");
        t("Параметры атаки", "Параметри атаки", "Attack parameters", "Parametry ataku");
        t("Пароль для входа и регистрации", "Пароль для входу і реєстрації", "Password for login and registration", "Hasło do logowania i rejestracji");
        t("Первый предмет", "Перший предмет", "First item", "Pierwszy przedmiot");
        t("Первый цвет градиента", "Перший колір градієнта", "First gradient color", "Pierwszy kolor gradientu");
        t("Перезагружает чанки при включении и выключении", "Перезавантажує чанки при увімкненні і вимкненні", "Reloads chunks on enable and disable", "Przeładowuje chunki przy włączeniu i wyłączeniu");
        t("Плавное дыхание яркости эффекта", "Плавне дихання яскравості ефекту", "Smooth breathing of effect brightness", "Płynne oddychanie jasności efektu");
        t("Плотность заливки", "Щільність заливки", "Fill density", "Gęstość wypełnienia");
        t("Плотность эффекта", "Щільність ефекту", "Effect density", "Gęstość efektu");
        t("Погода в отображаемом мире", "Погода у відображуваному світі", "Weather in the displayed world", "Pogoda w wyświetlanym świecie");
        t("Подмена времени суток на клиенте", "Підміна часу доби на клієнті", "Client-side time of day override", "Podmiana pory dnia po stronie klienta");
        t("Подмена погоды на клиенте", "Підміна погоди на клієнті", "Client-side weather override", "Podmiana pogody po stronie klienta");
        t("Подписывать превышение в метрах", "Підписувати перевищення в метрах", "Label the height excess in meters", "Podpisuj przewyższenie w metrach");
        t("Подсвечивает ник друга в сообщении", "Підсвічує нік друга в повідомленні", "Highlights a friend's name in the message", "Podświetla nick znajomego w wiadomości");
        t("Подсвечивать вашу строку отдельным фоном", "Підсвічувати ваш рядок окремим фоном", "Highlight your line with its own background", "Podświetl swój wiersz osobnym tłem");
        t("Подсвечивать друзей из списка friends", "Підсвічувати друзів зі списку friends", "Highlight friends from the friends list", "Podświetlaj znajomych z listy friends");
        t("Подсказка следующего действия", "Підказка наступної дії", "Next action hint", "Podpowiedź następnej akcji");
        t("Позволяет выбрать тип выхода", "Дозволяє вибрати тип виходу", "Lets you pick the exit type", "Pozwala wybrać typ wyjścia");
        t("Позволяет выбрать тип сервера", "Дозволяє вибрати тип сервера", "Lets you pick the server type", "Pozwala wybrać typ serwera");
        t("Позволяет настроить работу стрейфов", "Дозволяє налаштувати роботу стрейфів", "Lets you tune strafe behaviour", "Pozwala ustawić działanie strafe");
        t("Позволяет расширить хитбокс по оси Y", "Дозволяє розширити хітбокс по осі Y", "Lets you expand the hitbox on Y", "Pozwala rozszerzyć hitbox w osi Y");
        t("Позволяет расширить хитбокс по осям XZ", "Дозволяє розширити хітбокс по осях XZ", "Lets you expand the hitbox on XZ", "Pozwala rozszerzyć hitbox w osiach XZ");
        t("Показывает анимацию только при взмахе", "Показує анімацію тільки при замаху", "Shows the animation only on swing", "Pokazuje animację tylko przy zamachu");
        t("Показывает анимацию только при включенной киллауре", "Показує анімацію тільки при увімкненій кілаурі", "Shows the animation only with KillAura on", "Pokazuje animację tylko przy włączonej KillAurze");
        t("Показывает готовность удара", "Показує готовність удару", "Shows hit readiness", "Pokazuje gotowość ciosu");
        t("Показывать FPS в ватермарке", "Показувати FPS у ватермарці", "Show FPS in the watermark", "Pokaż FPS w watermarku");
        t("Показывать TPS в ватермарке", "Показувати TPS у ватермарці", "Show TPS in the watermark", "Pokaż TPS w watermarku");
        t("Показывать восстановленное здоровье", "Показувати відновлене здоровʼя", "Show restored health", "Pokaż odzyskane zdrowie");
        t("Показывать кнопки мыши", "Показувати кнопки мишки", "Show mouse buttons", "Pokaż przyciski myszy");
        t("Показывать кнопку 'Взять всё'", "Показувати кнопку 'Взяти все'", "Show the 'Take all' button", "Pokaż przycisk 'Weź wszystko'");
        t("Показывать кнопку 'Выбросить всё'", "Показувати кнопку 'Викинути все'", "Show the 'Drop all' button", "Pokaż przycisk 'Wyrzuć wszystko'");
        t("Показывать кнопку 'Сложить всё'", "Показувати кнопку 'Скласти все'", "Show the 'Stack all' button", "Pokaż przycisk 'Złóż wszystko'");
        t("Показывать координаты в ватермарке", "Показувати координати у ватермарці", "Show coords in the watermark", "Pokaż koordynaty w watermarku");
        t("Показывать координаты новых блоков в чате", "Показувати координати нових блоків у чаті", "Show new block coords in chat", "Pokaż koordynaty nowych bloków w czacie");
        t("Показывать метку других пользователей клиента с взаимной видимостью", "Показувати мітку інших користувачів клієнта з взаємною видимістю", "Show a marker for other client users with mutual visibility", "Pokaż znacznik innych użytkowników klienta z wzajemną widocznością");
        t("Показывать незаполненные слоты", "Показувати незаповнені слоти", "Show empty slots", "Pokaż puste sloty");
        t("Показывать пинг в ватермарке", "Показувати пінг у ватермарці", "Show ping in the watermark", "Pokaż ping w watermarku");
        t("Показывать позицию лота", "Показувати позицію лота", "Show the lot position", "Pokaż pozycję oferty");
        t("Показывать полосу прогресса трека", "Показувати смугу прогресу треку", "Show the track progress bar", "Pokaż pasek postępu utworu");
    }

    private static void h8() {
        t("Показывать предупреждения в HUD", "Показувати попередження в HUD", "Show warnings in the HUD", "Pokaż ostrzeżenia w HUD");
        t("Показывать приседание и спринт", "Показувати присідання і спринт", "Show sneak and sprint", "Pokaż skradanie i sprint");
        t("Показывать пробел", "Показувати пробіл", "Show space", "Pokaż spację");
        t("Показывать расстояние до игрока", "Показувати відстань до гравця", "Show distance to the player", "Pokaż odległość do gracza");
        t("Показывать рассчитанную цену", "Показувати розраховану ціну", "Show the computed price", "Pokaż wyliczoną cenę");
        t("Показывать секунды во времени", "Показувати секунди в часі", "Show seconds in the clock", "Pokaż sekundy w zegarze");
        t("Показывать скорость (BPS) в ватермарке", "Показувати швидкість (BPS) у ватермарці", "Show speed (BPS) in the watermark", "Pokaż prędkość (BPS) w watermarku");
        t("Показывать статистику распознавания поверх GUI", "Показувати статистику розпізнавання поверх GUI", "Show recognition stats over the GUI", "Pokaż statystyki rozpoznawania nad GUI");
        t("Показывать суммарную защиту", "Показувати сумарний захист", "Show total protection", "Pokaż sumaryczną ochronę");
        t("Показывать часы в ватермарке", "Показувати годинник у ватермарці", "Show the clock in the watermark", "Pokaż zegar w watermarku");
        t("Показывать, кто бросил снаряд", "Показувати, хто кинув снаряд", "Show who threw the projectile", "Pokaż, kto rzucił pocisk");
        t("Показывать, насколько лот дешевле рынка", "Показувати, наскільки лот дешевше ринку", "Show how far below market the lot is", "Pokaż, o ile oferta jest tańsza od rynku");
        t("Полный урон — ждать 100% кулдауна (максимальный урон и стабильный крит), Стандартная — 97%, Адаптивная — 99% и ускорение только когда цель убегает, Ускоренная — минимальные пороги для спама", "Повна шкода — чекати 100% кулдауну (максимальна шкода і стабільний крит), Стандартна — 97%, Адаптивна — 99% і прискорення тільки коли ціль тікає, Прискорена — мінімальні пороги для спаму", "Full damage — wait for 100% cooldown (max damage and stable crit), Normal — 97%, Adaptive — 99% and speed-up only when the target runs, Fast — minimal thresholds for spam", "Pełne obrażenia — czekaj na 100% cooldownu (maks. obrażenia i stabilny kryt), Standardowa — 97%, Adaptacyjna — 99% i przyspieszenie tylko gdy cel ucieka, Przyspieszona — minimalne progi dla spamu");
        t("Полупрозрачная заливка внутри бокса", "Напівпрозора заливка всередині боксу", "Translucent fill inside the box", "Półprzezroczyste wypełnienie wewnątrz boxa");
        t("Порог для определения остановки", "Порог для визначення зупинки", "Threshold for stop detection", "Próg detekcji zatrzymania");
        t("Порог здоровья для еды", "Порог здоровʼя для їжі", "Health threshold for eating", "Próg zdrowia do jedzenia");
        t("Порог здоровья при полёте на элитрах", "Порог здоровʼя при польоті на елітрах", "Health threshold while flying on elytra", "Próg zdrowia w locie na elytrze");
        t("Предсказание движения врага (тики)", "Передбачення руху ворога (тіки)", "Enemy motion prediction (ticks)", "Predykcja ruchu wroga (ticki)");
        t("Предугадывать позицию убегающей цели", "Передбачати позицію тікаючої цілі", "Predict the position of a fleeing target", "Przewiduj pozycję uciekającego celu");
        t("Прерывать пикирование, если цель скрылась под деревьями или крышей", "Перривати пікірування, якщо ціль сховалася під деревами або дахом", "Abort the dive if the target hides under trees or a roof", "Przerwij nurkowanie, gdy cel skryje się pod drzewami lub dachem");
        t("Приглушённый цвет текста", "Приглушений колір тексту", "Muted text color", "Wyciszony kolor tekstu");
        t("Прозрачность игрока", "Прозорість гравця", "Player opacity", "Przezroczystość gracza");
        t("Прозрачность проекции", "Прозорість проєкції", "Projection opacity", "Przezroczystość projekcji");
        t("Профиль обхода для разных серверов", "Профіль обходу для різних серверів", "Bypass profile for different servers", "Profil obejścia dla różnych serwerów");
        t("Профиль обхода и клавиши быстрой активации", "Профіль обходу і клавіші швидкої активації", "Bypass profile and quick keys", "Profil obejścia i klawisze szybkiej aktywacji");
        t("Процедурное небо поверх мира", "Процедурне небо поверх світу", "Procedural sky over the world", "Proceduralne niebo nad światem");
        t("Прочность в процентах под слотом", "Міцність у відсотках під слотом", "Durability in percent under the slot", "Wytrzymałość w procentach pod slotem");
        t("Пульсация и хроматизм на малом здоровье", "Пульсація і хроматизм на малому здоровʼї", "Pulse and chromatic aberration at low health", "Pulsowanie i chromatyzm przy niskim zdrowiu");
        t("Радиальное размытие при быстром движении", "Радіальне розмиття при швидкому русі", "Radial blur on fast movement", "Rozmycie radialne przy szybkim ruchu");
        t("Радиус обхода вокруг цели", "Радіус обходу навколо цілі", "Bypass radius around the target", "Promień obejścia wokół celu");
        t("Радиус поиска блоков", "Радіус пошуку блоків", "Block search radius", "Promień szukania bloków");
        t("Радиус поиска цели вокруг игрока", "Радіус пошуку цілі навколо гравця", "Target search radius around the player", "Promień szukania celu wokół gracza");
        t("Разброс таймингов удара и наведения", "Розкид таймінгів удару і наведення", "Spread of hit and aim timings", "Rozrzut czasów ciosu i celowania");
        t("Размер свечения", "Розмір світіння", "Glow size", "Rozmiar poświaty");
        t("Размер частиц", "Розмір частинок", "Particle size", "Rozmiar cząstek");
        t("Размытие фона под панелями. Выключи для прироста FPS", "Розмиття фону під панелями. Вимкни для приросту FPS", "Background blur under panels. Turn off for more FPS", "Rozmycie tła pod panelami. Wyłącz dla więcej FPS");
        t("Разрешать взаимодействие во время приседания", "Дозволяти взаємодію під час присідання", "Allow interaction while sneaking", "Zezwól na interakcję przy skradaniu");
        t("Распознаёт брошенные и именованные серверные сущности", "Розпізнає кинуті і названі серверні сутності", "Recognizes thrown and named server entities", "Rozpoznaje rzucone i nazwane istoty serwerowe");
        t("Расположение кнопок", "Розташування кнопок", "Button layout", "Układ przycisków");
        t("Расстояние до цели для активации зависания", "Відстань до цілі для активації зависання", "Distance to the target for hover", "Odległość do celu dla zawisu");
        t("Расстояние метки от центра экрана", "Відстань мітки від центру екрана", "Marker distance from the screen center", "Odległość znacznika od środka ekranu");
        t("Расстояние от центра", "Відстань від центру", "Distance from the center", "Odległość od środka");
        t("Расходится при движении и замахе", "Розходиться при русі і замаху", "Spreads on movement and swing", "Rozchodzi się przy ruchu i zamachu");
        t("Расходящееся кольцо при ударе", "Розбіжне кільце при ударі", "Expanding ring on hit", "Rozchodzący się pierścień przy ciosie");
        t("Редстоун удлиняет, порох делает взрывным", "Редстоун подовжує, порох робить вибуховим", "Redstone extends, gunpowder makes it explosive", "Redstone wydłuża, proch czyni wybuchowym");
        t("Режим дуэли", "Режим дуелі", "Duel mode", "Tryb duelu");
        t("Режим обнаружения ботов", "Режим виявлення ботів", "Bot detection mode", "Tryb detekcji botów");
        t("Режим поворота головы при броске", "Режим повороту голови при кидку", "Head turn mode on throw", "Tryb obrotu głowy przy rzucie");
    }

    private static void h9() {
        t("Режим полного освещения", "Режим повного освітлення", "Full bright mode", "Tryb pełnego oświetlenia");
        t("Режим работы под сервер", "Режим роботи під сервер", "Server-specific mode", "Tryb pracy pod serwer");
        t("Рисовать процедурное небо", "Малювати процедурне небо", "Draw the procedural sky", "Rysuj proceduralne niebo");
        t("Ручная длительность серверных эффектов", "Ручна тривалість серверних ефектів", "Manual duration of server effects", "Ręczny czas efektów serwerowych");
        t("Ручное время суток в тиках", "Ручний час доби в тіках", "Manual time of day in ticks", "Ręczna pora dnia w tickach");
        t("Сбивать щит топором перед ударом булавой", "Збивати щит сокирою перед ударом булавою", "Break the shield with an axe before the mace hit", "Zbij tarczę siekierą przed ciosem maczugi");
        t("Светящаяся обводка слотов брони", "Світна обводка слотів броні", "Glowing outline of armor slots", "Świecący obrys slotów zbroi");
        t("Сервер, режим и типы целей", "Сервер, режим і типи цілей", "Server, mode and target types", "Serwer, tryb i typy celów");
        t("Сила 3D преломления и искажения", "Сила 3D заломлення і викривлення", "3D refraction and distortion strength", "Siła refrakcji 3D i zniekształcenia");
        t("Сила анимации взмаха", "Сила анімації замаху", "Swing animation strength", "Siła animacji zamachu");
        t("Сила полного освещения", "Сила повного освітлення", "Full bright strength", "Siła pełnego oświetlenia");
        t("Сила разброса частиц в стороны", "Сила розкиду частинок у боки", "Sideways particle spread strength", "Siła rozrzutu cząstek na boki");
        t("Сила эффекта и света", "Сила ефекту і світла", "Effect and light strength", "Siła efektu i światła");
        t("Сила эффекта накладываемого шейдера", "Сила ефекту накладеного шейдера", "Strength of the applied shader effect", "Siła nałożonego efektu shadera");
        t("Силуэт игрока на земле под ним", "Силует гравця на землі під ним", "Player silhouette on the ground below", "Sylwetka gracza na ziemi pod nim");
        t("Сколько живёт подпись, мс", "Скільки живе підпис, мс", "Label lifetime, ms", "Czas życia podpisu, ms");
        t("Сколько игроков показывать на радаре", "Скільки гравців показувати на радарі", "How many players to show on the radar", "Ilu graczy pokazać na radarze");
        t("Сколько предложений подсвечивать", "Скільки пропозицій підсвічувати", "How many offers to highlight", "Ile ofert podświetlać");
        t("Сколько раз указывать пароль", "Скільки разів вказувати пароль", "How many times to enter the password", "Ile razy podać hasło");
        t("Сколько слотов с ценой считать аукционом", "Скільки слотів з ціною вважати аукціоном", "How many priced slots count as an auction", "Ile slotów z ceną liczyć jako aukcję");
        t("Сколько цен нужно накопить, чтобы считать выгоду", "Скільки цін потрібно накопити, щоб вважати вигоду", "How many prices to collect before judging profit", "Ile cen zebrać, by liczyć zysk");
        t("Скорость анимации материала", "Швидкість анімації матеріалу", "Material animation speed", "Szybkość animacji materiału");
        t("Скорость вращения падающего предмета", "Швидкість обертання падаючого предмета", "Rotation speed of a falling item", "Prędkość obrotu spadającego przedmiotu");
        t("Скорость выполнения действий", "Швидкість виконання дій", "Action execution speed", "Szybkość wykonywania akcji");
        t("Скорость голограммы", "Швидкість голограми", "Hologram speed", "Prędkość hologramu");
        t("Скорость движения узора", "Швидкість руху узору", "Pattern motion speed", "Prędkość ruchu wzoru");
        t("Скорость движения частиц", "Швидкість руху частинок", "Particle motion speed", "Prędkość ruchu cząstek");
        t("Скорость движения эффекта", "Швидкість руху ефекту", "Effect motion speed", "Prędkość ruchu efektu");
        t("Скорость открытия и закрытия списка", "Швидкість відкриття і закриття списку", "List open and close speed", "Szybkość otwierania i zamykania listy");
        t("Скорость стрейфа", "Швидкість стрейфу", "Strafe speed", "Prędkość strafe");
        t("Скрывает никнеймы друзей", "Ховає нікнейми друзів", "Hides friends' nicknames", "Ukrywa nicki znajomych");
        t("Скрывает повторы и помечает их счётчиком", "Ховає повтори і позначає їх лічильником", "Hides repeats and marks them with a counter", "Ukrywa powtórzenia i oznacza licznikiem");
        t("Слом щита и дистанция удара", "Злам щита і дистанція удару", "Shield break and hit distance", "Łamanie tarczy i zasięg ciosu");
        t("Снимает ванильный лимит строк", "Знімає ванільний ліміт рядків", "Removes the vanilla line limit", "Usuwa vanillowy limit linii");
        t("Собственные параметры тумана", "Власні параметри туману", "Custom fog parameters", "Własne parametry mgły");
        t("Состав и анимация серверных зон", "Склад і анімація серверних зон", "Server zone composition and animation", "Skład i animacja stref serwerowych");
        t("Способ броска", "Спосіб кидка", "Throw method", "Sposób rzutu");
        t("Способ выделения найденных блоков", "Спосіб виділення знайдених блоків", "How found blocks are highlighted", "Sposób wyróżniania znalezionych bloków");
        t("Способ использования фейерверка", "Спосіб використання феєрверка", "Firework use method", "Sposób użycia fajerwerku");
        t("Способ набора крита", "Спосіб набору криту", "Crit build-up method", "Sposób budowania krytu");
        t("Способ наведения ротации", "Спосіб наведення ротації", "Rotation aiming method", "Sposób celowania rotacji");
        t("Способ переключения предметов", "Спосіб перемикання предметів", "Item switching method", "Sposób przełączania przedmiotów");
        t("Способ переноса тотема в левую руку", "Спосіб перенесення тотема в ліву руку", "How the totem moves to the off hand", "Sposób przenoszenia totemu do lewej ręki");
        t("Способ свапа", "Спосіб свапа", "Swap method", "Sposób zamiany");
        t("Способ свапа оружия", "Спосіб свапа зброї", "Weapon swap method", "Sposób zamiany broni");
        t("Способ свапа предметов", "Спосіб свапа предметів", "Item swap method", "Sposób zamiany przedmiotów");
        t("Ставить паутину только на цель киллауры", "Ставити павутину тільки на ціль кілаури", "Place the web only on the KillAura target", "Stawiaj pajęczynę tylko na celu KillAury");
        t("Ставка монет", "Ставка монет", "Coin bet", "Zakład monet");
    }

    private static void h10() {
        t("Стиль движения границы зоны", "Стиль руху межі зони", "Zone border motion style", "Styl ruchu granicy strefy");
        t("Стиль, размер и длительность", "Стиль, розмір і тривалість", "Style, size and duration", "Styl, rozmiar i czas");
        t("Стиль, цвет и параметры преломления", "Стиль, колір і параметри заломлення", "Style, color and refraction parameters", "Styl, kolor i parametry refrakcji");
        t("Суффикс в имени JAR для разблокировки", "Суфікс в імені JAR для розблокування", "JAR name suffix for unlocking", "Sufiks w nazwie JAR do odblokowania");
        t("Сущности для отображения скелета", "Сутності для відображення скелета", "Entities to draw the skeleton for", "Istoty do wyświetlania szkieletu");
        t("Сущности, которые будут отображаться", "Сутності, які будуть відображатися", "Entities that will be shown", "Istoty, które będą pokazane");
        t("Темп анимации шейдера", "Темп анімації шейдера", "Shader animation tempo", "Tempo animacji shadera");
        t("Какой эффект рисуется поверх брони", "Який ефект малюється поверх броні", "Which effect is drawn over the armor", "Jaki efekt rysuje się na zbroi");
        t("Насколько эффект перекрывает саму броню", "Наскільки ефект перекриває саму броню", "How much the effect covers the armor itself", "Jak bardzo efekt zakrywa samą zbroję");
        t("Свечение, которое добавляется поверх брони", "Світіння, яке додається поверх броні", "Glow added on top of the armor", "Poświata dodawana na wierzch zbroi");
        t("Подсветка граней и силуэта брони", "Підсвічування граней і силуету броні", "Highlight of armor edges and silhouette", "Podświetlenie krawędzi i sylwetki zbroi");
        t("Размер узора эффекта", "Розмір узору ефекту", "Effect pattern size", "Rozmiar wzoru efektu");
        t("Тики предсказания при перегоне", "Тіки передбачення при перегоні", "Prediction ticks during overshoot", "Ticki predykcji przy przesadzie");
        t("Тип", "Тип", "Type", "Typ");
        t("Тип звука при ударе", "Тип звуку при ударі", "Hit sound type", "Typ dźwięku ciosu");
        t("Тип клика", "Тип кліка", "Click type", "Typ kliku");
        t("Тип наведения", "Тип наведення", "Aim type", "Typ celowania");
        t("Тип нейросети для ротации", "Тип нейромережі для ротації", "Neural net type for rotation", "Typ sieci neuronowej dla rotacji");
        t("Тип оповещения о смене предметов в Aura", "Тип оповіщення про зміну предметів в Aura", "Item swap notification type in Aura", "Typ powiadomienia o zamianie w Aura");
        t("Тип оповещения о смене предметов в AutoSwap", "Тип оповіщення про зміну предметів в AutoSwap", "Item swap notification type in AutoSwap", "Typ powiadomienia o zamianie w AutoSwap");
        t("Тип оповещения о смене предметов в AutoTotem", "Тип оповіщення про зміну предметів в AutoTotem", "Item swap notification type in AutoTotem", "Typ powiadomienia o zamianie w AutoTotem");
        t("Тип оповещения о смене предметов в ClickPearl", "Тип оповіщення про зміну предметів в ClickPearl", "Item swap notification type in ClickPearl", "Typ powiadomienia o zamianie w ClickPearl");
        t("Тип оповещения о смене предметов в ElytraHelper", "Тип оповіщення про зміну предметів в ElytraHelper", "Item swap notification type in ElytraHelper", "Typ powiadomienia o zamianie w ElytraHelper");
        t("Тип партиклов", "Тип партиклів", "Particle type", "Typ cząstek");
        t("Тип смены предмета", "Тип зміни предмета", "Item switch type", "Typ zmiany przedmiotu");
        t("Тип стрейфа", "Тип стрейфу", "Strafe type", "Typ strafe");
        t("Тип частиц", "Тип частинок", "Particle type", "Typ cząstek");
        t("Типы TNT и дополнительные элементы", "Типи TNT і додаткові елементи", "TNT types and extra elements", "Typy TNT i dodatkowe elementy");
        t("Типы блоков, которые нельзя открыть случайно", "Типи блоків, які не можна відкрити випадково", "Block types that must not open by accident", "Typy bloków, których nie można otworzyć przypadkiem");
        t("Типы целей", "Типи цілей", "Target types", "Typy celów");
        t("Тихий сигнал, когда назвали твой ник", "Тихий сигнал, коли назвали твій нік", "A quiet cue when your name is mentioned", "Cichy sygnał, gdy wspomną twój nick");
        t("Толщина границы", "Товщина межі", "Border thickness", "Grubość granicy");
        t("Толщина линий", "Товщина ліній", "Line thickness", "Grubość linii");
        t("Тёмный контур для читаемости", "Темний контур для читабельності", "Dark outline for readability", "Ciemny obrys dla czytelności");
        t("Убрать стандартный прицел", "Прибрати стандартний приціл", "Remove the vanilla crosshair", "Usuń standardowy celownik");
        t("Угол поиска цели для Snap", "Кут пошуку цілі для Snap", "Target search angle for Snap", "Kąt szukania celu dla Snap");
        t("Удалять бота из мира", "Видаляти бота зі світу", "Remove the bot from the world", "Usuwaj bota ze świata");
        t("Уровень II требует светопыль и поддержку эффекта", "Рівень II вимагає світлопил і підтримку ефекту", "Level II needs glowstone dust and effect support", "Poziom II wymaga pyłu jasnokamienia i wsparcia efektu");
        t("Ускоряет только в режиме плавания (анимации)", "Прискорює тільки в режимі плавання (анімації)", "Speeds up only in swim mode (animations)", "Przyspiesza tylko w trybie pływania (animacje)");
        t("Ускоряться фейерверком при погоне за целью", "Прискорюватися феєрверком при погоні за ціллю", "Speed up with a firework while chasing the target", "Przyspieszaj fajerwerkiem w pogoni za celem");
        t("Условия для взятия тотема", "Умови для взяття тотема", "Conditions for taking a totem", "Warunki wzięcia totemu");
        t("Условия появления частиц", "Умови появи частинок", "Conditions for particle spawn", "Warunki pojawiania się cząstek");
        t("Учитывать absorption", "Враховувати absorption", "Count absorption", "Uwzględniaj absorption");
        t("Учитывать вектор полета убегающей цели", "Враховувати вектор польоту тікаючої цілі", "Account for the fleeing target's flight vector", "Uwzględniaj wektor lotu uciekającego celu");
        t("Фильтрует список целей по типу", "Фільтрує список цілей за типом", "Filters the target list by type", "Filtruje listę celów po typie");
        t("Фильтрует цели по типу", "Фільтрує цілі за типом", "Filters targets by type", "Filtruje cele po typie");
        t("Фон под ником или перекраска", "Фон під ніком або перефарбування", "Background under the name or a recolor", "Tło pod nickiem lub przemalowanie");
        t("Характер эффекта", "Характер ефекту", "Effect character", "Charakter efektu");
        t("Цвет TNT в начале отсчёта", "Колір TNT на початку відліку", "TNT color at countdown start", "Kolor TNT na początku odliczania");
        t("Цвет TNT перед взрывом", "Колір TNT перед вибухом", "TNT color before the explosion", "Kolor TNT przed wybuchem");
        t("Цвет внешних частиц", "Колір зовнішніх частинок", "Outer particle color", "Kolor zewnętrznych cząstek");
        t("Цвет дезориентации и радиусных предметов", "Колір дезорієнтації і радіусних предметів", "Color of disorient and radius items", "Kolor dezorientacji i przedmiotów promienia");
        t("Цвет декоративной шляпы", "Колір декоративного капелюха", "Decorative hat color", "Kolor dekoracyjnego kapelusza");
        t("Цвет для отображения бокса", "Колір для відображення бокса", "Box display color", "Kolor wyświetlania boxa");
    }

    private static void h11() {
        t("Цвет для отображения друзей", "Колір для відображення друзів", "Friend display color", "Kolor wyświetlania znajomych");
        t("Цвет заливки бокса", "Колір заливки бокса", "Box fill color", "Kolor wypełnienia boxa");
        t("Цвет зоны при попадании противника", "Колір зони при попаданні противника", "Zone color when an enemy enters", "Kolor strefy przy wejściu wroga");
        t("Цвет контуров", "Колір контурів", "Outline color", "Kolor obrysów");
        t("Цвет круга", "Колір кола", "Circle color", "Kolor koła");
        t("Цвет линий бокса", "Колір ліній бокса", "Box line color", "Kolor linii boxa");
        t("Цвет области установленной трапки", "Колір області встановленої трапки", "Color of the placed trap area", "Kolor obszaru postawionej pułapki");
        t("Цвет партиклов", "Колір партиклів", "Particle color", "Kolor cząstek");
        t("Цвет подсветки обсидиана", "Колір підсвітки обсидіану", "Obsidian highlight color", "Kolor podświetlenia obsydianu");
        t("Цвет предполагаемого места падения", "Колір передбачуваного місця падіння", "Color of the predicted landing spot", "Kolor przewidywanego miejsca upadku");
        t("Цвет скелета", "Колір скелета", "Skeleton color", "Kolor szkieletu");
        t("Цвет траектории рядом с объектом", "Колір траєкторії поруч з обʼєктом", "Trajectory color near the object", "Kolor trajektorii przy obiekcie");
        t("Цвет фона вашей строки", "Колір фону вашого рядка", "Background color of your line", "Kolor tła twojego wiersza");
        t("Цвет фона строк друзей", "Колір фону рядків друзів", "Background color of friend lines", "Kolor tła wierszy znajomych");
        t("Цвет цифр лечения", "Колір цифр лікування", "Heal number color", "Kolor cyfr leczenia");
        t("Цвет цифр урона", "Колір цифр шкоди", "Damage number color", "Kolor cyfr obrażeń");
        t("Цвет частиц", "Колір частинок", "Particle color", "Kolor cząstek");
        t("Цвет ядра вспышки", "Колір ядра спалаху", "Flash core color", "Kolor rdzenia błysku");
        t("Цвет, толщина и свечение внешней границы", "Колір, товщина і світіння зовнішньої межі", "Color, thickness and glow of the outer border", "Kolor, grubość i poświata zewnętrznej granicy");
        t("Цвета зон и состояния активации", "Кольори зон і стану активації", "Zone and activation state colors", "Kolory stref i stanu aktywacji");
        t("Цвета следа и подписи", "Кольори сліду і підпису", "Trail and label colors", "Kolory śladu i podpisu");
        t("Цвета эффекта", "Кольори ефекту", "Effect colors", "Kolory efektu");
        t("Цена за одну единицу или за весь лот", "Ціна за одну одиницю або за весь лот", "Price per unit or for the whole lot", "Cena za sztukę lub za całą ofertę");
        t("Части визуализации серверных предметов", "Частини візуалізації серверних предметів", "Parts of server item visuals", "Części wizualizacji przedmiotów serwerowych");
        t("Частицы падают вниз", "Частинки падають вниз", "Particles fall down", "Cząstki spadają w dół");
        t("Через сколько секунд бездействия выполнить действие", "Через скільки секунд бездіяльності виконати дію", "After how many idle seconds to act", "Po ilu sekundach bezczynności działać");
        t("Что рисовать в мире", "Що малювати у світі", "What to draw in the world", "Co rysować w świecie");
        t("Что фильтровать", "Що фільтрувати", "What to filter", "Co filtrować");
        t("Шейдер, который накладывается на броню", "Шейдер, який накладається на броню", "The shader applied to armor", "Shader nakładany na zbroję");
        t("Яркость свечения по контуру", "Яскравість світіння по контуру", "Glow brightness along the outline", "Jasność poświaty po obrysie");
    }

    private static void renderHints() {
        t("Выгода: дешевле рынка, Дешёвые: минимальная цена на странице",
                "Вигода: дешевше за ринок, Дешеві: мінімальна ціна на сторінці",
                "Discount: below market, Cheap: lowest price on page",
                "Okazja: poniżej rynku, Tanie: najniższa cena na stronie");
        t("По чему ранжировать найденные лоты", "За чим ранжувати знайдені лоти",
                "How to rank found lots", "Według czego szeregować znalezione oferty");
        t("Минимальная прибыль с лота (0 без ограничения)", "Мінімальний прибуток з лота (0 без обмеження)",
                "Minimum profit per lot (0 for no limit)", "Minimalny zysk z oferty (0 bez ograniczeń)");
        t("Сколько цен нужно накопить, чтобы считать выгоду", "Скільки цін треба накопичити, щоб рахувати вигоду",
                "How many prices to collect before estimating profit", "Ile cen zebrać, aby liczyć okazję");
        t("Насколько лот должен быть дешевле рынка", "Наскільки лот має бути дешевшим за ринок",
                "How much cheaper than market a lot should be", "O ile oferta musi być tańsza od rynku");
        t("Логика поиска выгодных лотов", "Логіка пошуку вигідних лотів",
                "Logic for finding profitable lots", "Logika wyszukiwania okazyjnych ofert");
        t("Игнорировать лоты дешевле (0 без ограничения)", "Ігнорувати лоти дешевші (0 без обмеження)",
                "Ignore lots cheaper than (0 for no limit)", "Ignoruj oferty tańsze niż (0 bez ograniczeń)");
        t("Игнорировать лоты дороже (0 без ограничения)", "Ігнорувати лоти дорожчі (0 без обмеження)",
                "Ignore lots more expensive than (0 for no limit)", "Ignoruj oferty droższe niż (0 bez ograniczeń)");
        t("Отсечение слишком дешёвых и слишком дорогих лотов", "Відсікання занадто дешевих і занадто дорогих лотів",
                "Cut off too cheap or too expensive lots", "Odcinanie zbyt tanich i zbyt drogich ofert");
        t("Какие лоты не считать выгодными", "Які лоти не вважати вигідними",
                "Which lots not to consider profitable", "Jakich ofert nie uznawać za opłacalne");
        t("Исключения из поиска", "Винятки з пошуку", "Search exclusions", "Wyjątki z wyszukiwania");
        t("Сколько слотов с ценой считать аукционом", "Скільки слотів з ціною вважати аукціоном",
                "Priced slots threshold to detect an auction", "Ile slotów z ceną traktować jako aukcję");
        t("Как долго помнить цены для сравнения", "Як довго памʼятати ціни для порівняння",
                "How long to keep prices in memory for comparison", "Jak długo pamiętać ceny do porównania");
        t("Показывать статистику распознавания поверх GUI", "Показувати статистику розпізнавання поверх GUI",
                "Show detection stats over GUI", "Pokaż statystyki rozpoznawania nad GUI");
        t("Автоопределение аукциона и память цен", "Автовизначення аукціону та памʼять цін",
                "Auction auto-detection and price memory", "Automatyczne wykrywanie aukcji i pamięć cen");
        t("Сколько предложений подсвечивать", "Скільки пропозицій підсвічувати",
                "How many offers to highlight", "Ile ofert podświetlać");
        t("Список лучших лотов рядом с окном", "Список кращих лотів поруч із вікном",
                "List of best lots next to the window", "Lista najlepszych ofert obok okna");
        t("С какой стороны от окна показывать панель", "З якого боку від вікна показувати панель",
                "Which side of the window to show the panel on", "Po której stronie okna pokazywać panel");
        t("Показывать позицию лота", "Показувати позицію лота",
                "Show lot rank", "Pokaż pozycję oferty");
        t("Показывать, насколько лот дешевле рынка", "Показувати, наскільки лот дешевший за ринок",
                "Show how much cheaper than market the lot is", "Pokaż o ile oferta jest tańsza od rynku");
        t("Показывать цену на слоте", "Показувати ціну на слоті",
                "Show price on slot", "Pokaż cenę na slocie");
        t("Анимировать рамку подсветки", "Анімувати рамку підсвітки",
                "Animate highlight border", "Animuj ramkę podświetlenia");
        t("Показывать уведомление, когда на странице есть очень выгодный лот",
                "Показувати сповіщення, коли на сторінці є дуже вигідний лот",
                "Notify when a highly profitable lot is found", "Pokaż powiadomienie, gdy na stronie jest bardzo okazyjna oferta");
        t("С какой выгоды сообщать о находке", "З якої вигоди повідомляти про знахідку",
                "Minimum profit percentage to notify", "Od jakiego zysku powiadamiać o znalezisku");
        t("Сообщения о лучших находках", "Повідомлення про найкращі знахідки",
                "Notifications for best finds", "Wiadomości o najlepszych znaleziskach");
        t("Кастомный плащ игрока", "Кастомний плащ гравця", "Custom player cape", "Własna peleryna gracza");
        t("Стиль отрисовки круга", "Стиль малювання кола", "Circle render style", "Styl rysowania okręgu");
        t("Скорость анимации кругов", "Швидкість анімації кіл", "Circle animation speed", "Szybkość animacji kręgów");
        t("Громкость приглушённых звуков в процентах (0 полностью заглушает). При изменении играет тестовый звук",
                "Гучність приглушених звуків у відсотках (0 повністю заглушає). При зміні грає тестовий звук",
                "Muted sound volume in percent (0 is completely silent). Plays test sound on change",
                "Głośność wyciszonych dźwięków w procentach (0 wycisza całkowicie). Przy zmianie odtwarza dźwięk testowy");
        t("Вращать только при виде от 3-го лица", "Обертати тільки при вигляді від 3-ї особи",
                "Rotate only in third person view", "Obracaj tylko z widoku 3 osoby");
        t("Вращать модель в окне инвентаря", "Обертати модель у вікні інвентаря",
                "Rotate model in inventory screen", "Obracaj model w oknie ekwipunku");
        t("Покачивание по вертикали", "Погойдування по вертикалі", "Vertical sway", "Kołysanie w pionie");
        t("Частота покачивания", "Частота погойдування", "Sway frequency", "Częstotliwość kołysania");
        t("Максимальный угол наклона", "Максимальний кут нахилу", "Maximum tilt angle", "Maksymalny kąt nachylenia");
        t("Показывать имя клиента", "Показувати імʼя клієнта", "Show client name", "Pokaż nazwę klienta");
        t("Строка с координатами другого измерения", "Рядок із координатами іншого виміру",
                "Opposite dimension coordinates line", "Linia ze współrzędnymi innego wymiaru");
        t("Сторона света и угол взгляда", "Сторона світу та кут погляду",
                "Cardinal direction and yaw angle", "Strona świata i kąt patrzenia");
        t("Название биома под игроком", "Назва біому під гравцем",
                "Biome name below the player", "Nazwa biomu pod graczem");
        t("Ползунки громкости при наведении на плеер", "Повзунки гучності при наведенні на плеєр",
                "Volume sliders on player hover", "Suwaki głośności po najechaniu na odtwarzacz");
        t("Расстояние до друга в списке", "Відстань до друга в списку",
                "Distance to friend in the list", "Odległość do znajomego na liście");
        t("Стиль анимации исчезновения", "Стиль анімації зникнення",
                "Disappearance animation style", "Styl animacji znikania");
        t("Цвет эффекта", "Колір ефекту", "Effect color", "Kolor efektu");
        t("Дополнительный оттенок", "Додатковий відтінок", "Secondary accent color", "Dodatkowy odcień");
        t("Время анимации эффекта", "Час анімації ефекту", "Effect animation duration", "Czas trwania animacji efektu");
        t("Воспроизводить звук при убийстве", "Відтворювати звук при вбивстві",
                "Play sound on kill", "Odtwarzaj dźwięk przy zabójstwie");
        t("Скрывать стандартную модель смерти Minecraft", "Приховувати стандартну модель смерті Minecraft",
                "Hide default Minecraft death model", "Ukryj domyślny model śmierci Minecraft");
        t("Кого анимировать при убийстве", "Кого анімувати при вбивстві",
                "Whom to animate on kill", "Kogo animować przy zabójstwie");
        t("Проиграть эффект перед собой", "Програти ефект перед собою",
                "Play effect in front of you", "Odtwórz efekt przed sobą");
        t("Параметры анимации исчезновения", "Параметри анімації зникнення",
                "Disappearance animation parameters", "Parametry animacji znikania");
        t("Цвета, звук и предпросмотр", "Кольори, звук і попередній перегляд",
                "Colors, sound and preview", "Kolory, dźwięk i podgląd");
    }
}
