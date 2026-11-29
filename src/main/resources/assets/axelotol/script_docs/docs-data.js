window.AXELOTOL_DOCS = {
  apiGroups: [
    { id: "all", label: "Все" },
    { id: "player", label: "Игрок и Бой" },
    { id: "render", label: "Рендер и HUD" },
    { id: "world", label: "Мир и Движение" },
    { id: "system", label: "Система и Сеть" },
    { id: "util", label: "Утилиты" }
  ],

  apis: [
    {
      id: "globals",
      name: "globals",
      group: "system",
      desc: "Глобальные функции, таймеры, подписки на события и консоль — доступны без префикса в любом скрипте.",
      example: "console.log('Игрок:', me.name(), 'HP:', me.health());\nonce('worldLoad', function () { notify('Мир загружен'); });\nvar id = setInterval(function () { chat('тик'); }, 5000);",
      methods: [
        { sig: "chat(text)", ret: "void", desc: "Выводит локальное сообщение в чат клиента (видите только вы)." },
        { sig: "notify(text)", ret: "void", desc: "Показывает всплывающее уведомление HUD клиента." },
        { sig: "print(text)", ret: "void", desc: "Пишет строку в журнал и консоль скриптов." },
        { sig: "cmd(command)", ret: "void", desc: "Выполняет клиентскую команду без точки (например cmd('toggle Sprint'))." },
        { sig: "say(text)", ret: "void", desc: "Отправляет сообщение или /команду на сервер." },
        { sig: "on(event, fn)", ret: "boolean", desc: "Подписывается на событие по ключу ('tick', 'render2d', ...)." },
        { sig: "once(event, fn)", ret: "boolean", desc: "Одноразовая подписка — обработчик автоматически снимается после первого срабатывания." },
        { sig: "off(event, fn?)", ret: "boolean", desc: "Удаляет конкретный обработчик или все обработчики события." },
        { sig: "setTimeout(fn, ms) / setImmediate(fn)", ret: "number", desc: "Отложенный вызов через ms миллисекунд или на следующий тик. Возвращает id." },
        { sig: "setInterval(fn, ms)", ret: "number", desc: "Периодический вызов каждые ms миллисекунд." },
        { sig: "clearTimeout(id) / clearInterval(id)", ret: "boolean", desc: "Отменяет таймер по id." },
        { sig: "clearAllTimers()", ret: "void", desc: "Отменяет все активные таймеры текущего скрипта." },
        { sig: "require(path)", ret: "any", desc: "Подключает JS-модуль из scripts/, scripts/lib/ или относительного пути с кэшированием module.exports." },
        { sig: "console.log / info / warn / error / table(...args)", ret: "void", desc: "Форматирует аргументы или таблицу полей объекта и выводит в консоль скриптов." },
        { sig: "console.time(label) / console.timeEnd(label)", ret: "number", desc: "Замеряет время выполнения участка кода в миллисекундах." },
        { sig: "Java.type(className) / Java.from(collection)", ret: "any | any[]", desc: "Прямой доступ к любому классу Java/Minecraft/Axelotol и конвертация Java-коллекций в JS-массив." },
        { sig: "cfg.<key>", ret: "any", desc: "Двусторонний реактивный объект настроек из script.settings (чтение и запись меняют ClickGUI)." }
      ]
    },
    {
      id: "me",
      name: "me",
      group: "player",
      desc: "Безопасная обёртка над локальным игроком. Работает одинаково в dev-среде и в защищённом релизном билде, в отличие от сырых методов player.*",
      example: "if (me.present() && me.totalHealth() < 8 && me.totems() > 0) {\n    notify('Низкое HP: ' + me.totalHealth().toFixed(1));\n}",
      methods: [
        { sig: "me.present()", ret: "boolean", desc: "Проверяет, что игрок и мир загружены (mc.player != null && mc.world != null)." },
        { sig: "me.name() / me.uuid()", ret: "string", desc: "Никнейм и UUID локального игрока." },
        { sig: "me.x() / me.y() / me.z()", ret: "number", desc: "Текущие мировые координаты игрока." },
        { sig: "me.pos() / me.eyes() / me.velocity()", ret: "ScriptVec", desc: "Позиция ног, позиция глаз и вектор скорости." },
        { sig: "me.yaw() / me.pitch()", ret: "number", desc: "Текущие углы поворота камеры игрока." },
        { sig: "me.health() / me.maxHealth() / me.absorption() / me.totalHealth()", ret: "number", desc: "Здоровье, максимум HP, золотые сердца и суммарное HP." },
        { sig: "me.hunger() / me.saturation() / me.armor()", ret: "number", desc: "Сытость, насыщение и показатель брони." },
        { sig: "me.level() / me.xp() / me.air()", ret: "number", desc: "Уровень опыта, прогресс шкалы (0..1) и запас кислорода." },
        { sig: "me.hurtTime() / me.age() / me.fallDistance() / me.speed()", ret: "number", desc: "Тики получения урона, возраст в тиках, дистанция падения и скорость (бл/с)." },
        { sig: "me.onGround() / me.inWater() / me.inLava()", ret: "boolean", desc: "Физическое состояние игрока относительно опоры и жидкостей." },
        { sig: "me.sprinting() / me.sneaking() / me.swimming() / me.gliding()", ret: "boolean", desc: "Бег, приседание, плавание и полёт на элитрах." },
        { sig: "me.usingItem() / me.useTicks()", ret: "boolean | number", desc: "Использует ли игрок предмет (еда, лук, щит) и сколько тиков." },
        { sig: "me.cooldown() / me.canCrit()", ret: "number | boolean", desc: "Заряд удара 0..1 и готовность к критическому удару." },
        { sig: "me.held() / me.offhand() / me.slot() / me.totems()", ret: "string | number", desc: "ID предмета в основной/левой руке, индекс слота (0..8) и число тотемов." },
        { sig: "me.effects() / me.hasEffect(id) / me.effectAmp(id)", ret: "string[] | boolean | number", desc: "Активные статус-эффекты и уровень усиления (-1 если нет)." },
        { sig: "me.lookingAt() / me.lookingBlock()", ret: "Entity | ScriptVec", desc: "Сущность или координаты блока под прицелом." }
      ]
    },
    {
      id: "combat",
      name: "combat",
      group: "player",
      desc: "Боевой API с прямой интеграцией в KillAura, AntiBot, список друзей и трекер CPS.",
      example: "var t = combat.target();\nif (t && combat.canCrit()) {\n    gfx.esp(t, color.hex('#E8E8ED'), 1.5, true, false);\n}",
      methods: [
        { sig: "combat.target() / combat.auraTarget()", ret: "LivingEntity | null", desc: "Текущая живая цель KillAura (или null)." },
        { sig: "combat.crosshair()", ret: "Entity | null", desc: "Сущность прямо под прицелом." },
        { sig: "combat.inCombat() / combat.attacking()", ret: "boolean", desc: "Идёт ли бой (есть цель или hurtTime > 0) и атакует ли KillAura." },
        { sig: "combat.reach() / combat.cooldown() / combat.canCrit()", ret: "number | boolean", desc: "Дальность KillAura, заряд удара и проверка критического окна." },
        { sig: "combat.hurtTime() / combat.targetHurtTime()", ret: "number", desc: "HurtTime игрока и текущей цели." },
        { sig: "combat.targetName() / combat.targetHealth() / combat.targetDistance()", ret: "string | number", desc: "Имя, суммарное HP и дистанция до текущей цели." },
        { sig: "combat.isBot(entity) / combat.isFriend(entity) / combat.isEnemy(entity)", ret: "boolean", desc: "Проверки через AntiBot и FriendUtils." },
        { sig: "combat.enemies(range) / combat.nearest(range)", ret: "PlayerEntity[] | PlayerEntity", desc: "Враги в радиусе (без друзей и ботов), отсортированные по дистанции." },
        { sig: "combat.totems()", ret: "number", desc: "Общее количество тотемов в инвентаре и руках." },
        { sig: "combat.attack(entity) / combat.attackSafe(entity, swing) / combat.swing()", ret: "void", desc: "Атака сущности с автоматическим учётом в CPS." },
        { sig: "combat.cps() / combat.recordClick()", ret: "number | void", desc: "Текущий CPS за последнюю секунду и ручная регистрация клика." }
      ]
    },
    {
      id: "color",
      name: "color",
      group: "render",
      desc: "Удобная работа с ARGB-цветами: HEX, RGB, HSV, градиенты, прозрачность и цвета активной темы.",
      example: "var c1 = color.hex('#C7C7CF');\nvar c2 = color.opacity(c1, 0.45);\nvar mix = color.lerp(c1, color.rgb(255, 255, 255), 0.3);",
      methods: [
        { sig: "color.rgb(r, g, b) / color.rgba(r, g, b, a) / color.argb(a, r, g, b)", ret: "int", desc: "Собирает ARGB-цвет из каналов 0..255." },
        { sig: "color.hex(str) / color.toHex(intColor)", ret: "int | string", desc: "Парсит '#RGB', '#RRGGBB', '#AARRGGBB' и форматирует обратно в '#AARRGGBB'." },
        { sig: "color.hsv(h, s, v) / color.hsva(h, s, v, a)", ret: "int", desc: "Конвертирует HSV (0..1) в ARGB." },
        { sig: "color.rainbow(periodMs, offset)", ret: "int", desc: "Плавный перелив по времени со сдвигом." },
        { sig: "color.lerp(from, to, t)", ret: "int", desc: "Линейная интерполяция двух цветов по коэффициенту 0..1." },
        { sig: "color.alpha(c, alpha255) / color.opacity(c, factor01)", ret: "int", desc: "Меняет альфа-канал абсолютно (0..255) или множителем (0..1)." },
        { sig: "color.brighten(c, factor) / color.darken(c, factor)", ret: "int", desc: "Осветляет или затемняет цвет." },
        { sig: "color.red(c) / color.green(c) / color.blue(c) / color.alphaOf(c)", ret: "int", desc: "Извлекает отдельные каналы 0..255." },
        { sig: "color.themeAccent(alpha) / color.themeText(alpha)", ret: "int", desc: "Акцентный и текстовый цвет текущей темы клиента." }
      ]
    },
    {
      id: "commands",
      name: "commands",
      group: "system",
      desc: "Регистрация собственных чат-команд с префиксом клиента (например .kit, .pos). Автоматически выгружаются при удалении/перезагрузке скрипта.",
      example: "commands.register('pos', 'Показать координаты', function (args, raw) {\n    chat('XYZ: ' + Math.floor(me.x()) + ' ' + Math.floor(me.y()) + ' ' + Math.floor(me.z()));\n});",
      methods: [
        { sig: "commands.register(name, desc?, fn)", ret: "boolean", desc: "Регистрирует команду .<name>. Обработчик получает (args: string[], raw: string). Срабатывает когда модуль скрипта включён." },
        { sig: "commands.unregister(name)", ret: "boolean", desc: "Удаляет команду, зарегистрированную этим скриптом." },
        { sig: "commands.unregisterAll()", ret: "number", desc: "Удаляет все команды текущего скрипта." },
        { sig: "commands.exists(name)", ret: "boolean", desc: "Проверяет, занято ли имя команды." },
        { sig: "commands.list()", ret: "Array<{name,description,owner}>", desc: "Возвращает список всех скриптовых команд." }
      ]
    },
    {
      id: "worlds",
      name: "worlds",
      group: "world",
      desc: "Безопасная обёртка над текущим миром: рейкаст блоков и сущностей, проверка прямой видимости, поиск блоков и границы мира без зависимости от обфускации.",
      example: "var hit = worlds.raycastBlock(6, false);\nif (hit) chats.info('Блок: ' + hit.id + ' (' + hit.x + ', ' + hit.y + ', ' + hit.z + ')');",
      methods: [
        { sig: "worlds.present() / worlds.dimension()", ret: "boolean | string", desc: "Проверка загрузки мира и ID текущего измерения." },
        { sig: "worlds.entityCount() / worlds.playerCount()", ret: "number", desc: "Количество загруженных сущностей и игроков в мире." },
        { sig: "worlds.players() / worlds.entities()", ret: "string[] | Entity[]", desc: "Список ников игроков и список сущностей в мире." },
        { sig: "worlds.spawnPos() / worlds.borderCenter() / worlds.borderSize()", ret: "ScriptVec | number", desc: "Точка спавна, центр и размер границы мира." },
        { sig: "worlds.seaLevel() / worlds.heightAt(x, z) / worlds.isChunkLoaded(x, z)", ret: "number | boolean", desc: "Уровень моря, высота поверхности и проверка загруженности чанка." },
        { sig: "worlds.raycastBlock(maxDist, fluids)", ret: "{x,y,z,side,id} | null", desc: "Луч из глаз игрока до ближайшего блока (с учётом или без жидкостей)." },
        { sig: "worlds.raycastEntity(maxDist)", ret: "Entity | null", desc: "Поиск ближайшей сущности на линии взгляда игрока." },
        { sig: "worlds.canSeePoint(x, y, z)", ret: "boolean", desc: "Проверяет, не перекрыт ли прямой обзор из глаз до точки." },
        { sig: "worlds.findBlocks(ids, radius, limit)", ret: "ScriptVec[]", desc: "Ищет блоки с указанными ID (или подстроками) вокруг игрока." },
        { sig: "worlds.difficulty() / worlds.timeOfDay() / worlds.weather() / worlds.moonPhase()", ret: "string | number", desc: "Сложность, время суток (0..24000), погода ('clear'|'rain'|'thunder') и фаза луны." }
      ]
    },
    {
      id: "chats",
      name: "chats",
      group: "system",
      desc: "Форматированный вывод в локальный чат в стиле Axelotol, таблицы ключ-значение, цветовые коды и работа с буфером обмена.",
      example: "chats.header('Статистика');\nchats.row('HP', me.totalHealth().toFixed(1));\nchats.ok('Скрипт готов');",
      methods: [
        { sig: "chats.info(msg) / ok(msg) / warn(msg) / error(msg) / hint(msg)", ret: "void", desc: "Цветные локальные сообщения с префиксом Axelotol." },
        { sig: "chats.raw(msg)", ret: "void", desc: "Печатает строку с поддержкой кодов & (&a, &f, &l и др.)." },
        { sig: "chats.header(title) / chats.row(key, value)", ret: "void", desc: "Заголовок секции и аккуратная строка ключ-значение." },
        { sig: "chats.say(msg) / chats.command(cmd) / chats.clear()", ret: "void", desc: "Отправка сообщения или /команды на сервер и очистка локального чата." },
        { sig: "chats.strip(text) / chats.colorize(text)", ret: "string", desc: "Удаление §-форматирования и конвертация & в §." },
        { sig: "chats.copy(text) / chats.clipboard()", ret: "void | string", desc: "Копирование строки в буфер обмена и чтение буфера." }
      ]
    },
    {
      id: "r3d",
      name: "r3d",
      group: "render",
      desc: "Удобный 3D-рендер в мировых координатах (вызывать из onRender3d): боксы, пути, кольца, сферы, лучи, трассеры и 3D-метки.",
      example: "var t = combat.target();\nif (t) {\n    r3d.entity(t, color.hex('#E8E8ED'), 1.5, true);\n    r3d.tag(combat.targetName(), t, 0.35, 1.0, -1);\n}",
      methods: [
        { sig: "r3d.box(x, y, z, w, h, d, color, lineWidth, fill)", ret: "void", desc: "Рисует 3D-бокс с опциональной полупрозрачной заливкой." },
        { sig: "r3d.block(x, y, z, color, fill)", ret: "void", desc: "Подсвечивает конкретный блок по целочисленным координатам." },
        { sig: "r3d.entity(entity, color, lineWidth, fill)", ret: "void", desc: "Рисует интерполированный ESP-бокс вокруг сущности." },
        { sig: "r3d.line(x1, y1, z1, x2, y2, z2, color, width)", ret: "void", desc: "3D-отрезок между двумя точками мира." },
        { sig: "r3d.path(points, color, width)", ret: "void", desc: "Соединяет массив точек ({x,y,z} или ScriptVec) ломаной линией." },
        { sig: "r3d.circle(x, y, z, radius, segments, color) / r3d.ring(...)", ret: "void", desc: "Горизонтальная окружность или двойное кольцо в мире." },
        { sig: "r3d.sphere(x, y, z, radius, color) / r3d.beam(x, y, z, height, color)", ret: "void", desc: "Каркасная 3D-сфера и вертикальный маяк-луч." },
        { sig: "r3d.tracer(entity, color, width) / r3d.tracerTo(x, y, z, color, width)", ret: "void", desc: "Линия от взгляда камеры к сущности или точке." },
        { sig: "r3d.label(text, x, y, z, size, color) / r3d.tag(text, entity, yOff, size, color)", ret: "void", desc: "3D-текст в точке мира или над головой сущности." },
        { sig: "r3d.cameraPos() / cameraYaw() / cameraPitch() / distanceFromCamera(x, y, z)", ret: "ScriptVec | number", desc: "Позиция и углы активной камеры, дистанция от камеры." }
      ]
    },
    {
      id: "tasks",
      name: "tasks",
      group: "util",
      desc: "Планировщик, синхронизированный с игровыми тиками (20/сек), условия waitUntil, кулдауны, throttle и debounce. Автоматически очищается при выключении скрипта.",
      example: "tasks.everyTicks(20, function () {\n    if (me.present() && me.health() < 10) chats.warn('Мало HP!');\n});\ntasks.waitUntil(function () { return me.onGround(); }, function () { notify('Приземлился'); }, 100);",
      methods: [
        { sig: "tasks.inTicks(ticks, fn)", ret: "number", desc: "Запускает fn ровно через N игровых тиков. Возвращает id." },
        { sig: "tasks.everyTicks(ticks, fn)", ret: "number", desc: "Повторяет fn каждые N игровых тиков." },
        { sig: "tasks.waitUntil(condFn, thenFn, timeoutTicks?)", ret: "number", desc: "Ждёт, пока condFn() вернёт true, затем вызывает thenFn() (или снимается по таймауту)." },
        { sig: "tasks.cooldown(key, millis) / tasks.remaining(key)", ret: "boolean | number", desc: "Проверяет и запускает именованный кулдаун; остаток времени в мс." },
        { sig: "tasks.throttle(key, millis, fn)", ret: "boolean", desc: "Выполняет fn не чаще одного раза в millis мс." },
        { sig: "tasks.debounce(key, millis, fn)", ret: "void", desc: "Откладывает вызов fn, сбрасывая таймер при повторных вызовах." },
        { sig: "tasks.cancel(id) / tasks.activeCount() / tasks.clear()", ret: "boolean | number | void", desc: "Отмена задачи по id, число активных задач и полная очистка." }
      ]
    },
    {
      id: "net",
      name: "net",
      group: "system",
      desc: "Сетевой статус сервера (IP, порт, пинг, TPS, таб-лист) и асинхронные JSON-запросы / Discord-вебхуки без блокировки игрового потока.",
      example: "if (net.hasPlayer('Admin')) chats.warn('Онлайн на ' + net.ip());\nnet.getJson('https://api.github.com/zen', function (code, data) { console.log(code, data); });",
      methods: [
        { sig: "net.server() / net.ip() / net.port()", ret: "string | number", desc: "Полный адрес сервера, хост и порт." },
        { sig: "net.ping() / net.tps() / net.online()", ret: "number", desc: "Пинг игрока, TPS сервера и количество игроков онлайн." },
        { sig: "net.tabNames() / net.hasPlayer(name)", ret: "string[] | boolean", desc: "Все ники из Tab-листа и проверка присутствия игрока (без учёта регистра)." },
        { sig: "net.getJson(url, cb) / net.postJson(url, payload, cb)", ret: "void", desc: "Асинхронные GET/POST запросы с авто-парсингом JSON: cb(status, data)." },
        { sig: "net.webhook(url, content, cb?)", ret: "void", desc: "Быстрая отправка текстового сообщения на Discord Webhook." }
      ]
    },
    {
      id: "macros",
      name: "macros",
      group: "world",
      desc: "Горячие клавиши и режимы удержания (hold) с автоматической защитой от срабатывания при открытом чате/GUI и авто-очисткой при выключении.",
      example: "macros.bind('R', function () { chats.command('home'); });\nmacros.hold('V', function () { notify('Зажато V'); }, function () { notify('Отпущено V'); });",
      methods: [
        { sig: "macros.bind(keyName, fn)", ret: "boolean", desc: "Привязывает действие к нажатию клавиши ('R', 'F6', 'LALT', 'SPACE' и др.)." },
        { sig: "macros.hold(keyName, onDown, onUp)", ret: "boolean", desc: "Раздельные колбэки на нажатие и отпускание клавиши." },
        { sig: "macros.unbind(keyName) / macros.boundKeys() / macros.clear()", ret: "boolean | string[] | void", desc: "Удаление бинда, список активных клавиш и полная очистка." },
        { sig: "macros.clipboardGet() / macros.clipboardSet(text)", ret: "string | void", desc: "Чтение и запись системного буфера обмена." }
      ]
    },
    {
      id: "ways",
      name: "ways",
      group: "world",
      desc: "Прямая интеграция со встроенной системой меток (Waypoints) клиента: добавление, поиск, привязка к серверу и дистанция.",
      example: "ways.addHere('Base');\nvar near = ways.nearest();\nif (near) chats.info('Ближайшая метка: ' + near.name + ' (' + Math.round(near.dist) + 'm)');",
      methods: [
        { sig: "ways.all() / ways.forServer() / ways.names()", ret: "Array | string[]", desc: "Все сохранённые метки клиента или только для текущего сервера." },
        { sig: "ways.exists(name) / ways.get(name) / ways.count()", ret: "boolean | Object | number", desc: "Проверка существования и данные метки {name, x, y, z, server, dist}." },
        { sig: "ways.add(name, x, y, z) / ways.addHere(name)", ret: "boolean", desc: "Создаёт или обновляет метку и сразу сохраняет в WayConfig." },
        { sig: "ways.remove(name) / ways.clear()", ret: "boolean | void", desc: "Удаление одной метки или очистка списка." },
        { sig: "ways.nearest() / ways.distance(name)", ret: "Object | number", desc: "Ближайшая метка на сервере и точное расстояние до метки." }
      ]
    },
    {
      id: "container",
      name: "container",
      group: "player",
      desc: "Полный инспектор сундуков, аукционов, шалкеров и брони: чтение имён, лора, чар, прочности и клики по слотам.",
      example: "var best = container.findByEnchant('protection', 4);\nfor (var i = 0; i < best.length; i++) container.quickMove(best[i].slot);",
      methods: [
        { sig: "container.open() / title() / syncId() / size() / containerSize()", ret: "boolean | string | number", desc: "Статус открытого контейнера, заголовок окна и число слотов." },
        { sig: "container.slot(index) / items() / containerItems() / cursor()", ret: "ItemInfo | ItemInfo[]", desc: "Полная карточка предмета: slot, id, name, count, durability, enchanted, enchants, lore." },
        { sig: "container.find(query) / findAll(query)", ret: "number | ItemInfo[]", desc: "Поиск предмета по ID, отображаемому имени или строкам лора." },
        { sig: "container.findByEnchant(enchant, minLevel)", ret: "ItemInfo[]", desc: "Поиск всех предметов с указанным чаром не ниже minLevel." },
        { sig: "container.click(slot, btn, action) / quickMove(slot) / swap(slot, hb) / drop(slot, whole) / close()", ret: "boolean | void", desc: "Клики, shift-перенос, своп в хотбар, выброс и закрытие контейнера." },
        { sig: "container.itemInfo(invSlot) / container.armorInfo()", ret: "ItemInfo | ItemInfo[]", desc: "Подробная инспекция любого слота инвентаря и всех 4 слотов брони." }
      ]
    },
    {
      id: "predict",
      name: "predict",
      group: "world",
      desc: "Интеграция с физическим симулятором игрока и баллистикой эндер-пёрлов (PlayerSimulation и PearlAim).",
      example: "if (predict.willFall(20, 4.0)) alerts.warnUnique('fall', 'Впереди опасное падение!', 1500);\nvar shot = predict.pearlAt(combat.target());",
      methods: [
        { sig: "predict.player(ticks)", ret: "Object | null", desc: "Симулирует движение локального игрока на N тиков вперёд (x, y, z, vx, vy, vz, onGround, fallDistance)." },
        { sig: "predict.path(ticks)", ret: "ScriptVec[]", desc: "Массив предсказанных 3D-точек траектории игрока тик за тиком." },
        { sig: "predict.willFall(ticks, minFall)", ret: "boolean", desc: "Проверяет, накопится ли дистанция падения >= minFall за ближайшие тики." },
        { sig: "predict.entity(entity, ticks)", ret: "ScriptVec", desc: "Экстраполяция позиции любой сущности с учётом гравитации и сопротивления." },
        { sig: "predict.pearlTo(x, y, z) / predict.pearlAt(entity)", ret: "{yaw,pitch,ticks,error,vx,vy,vz} | null", desc: "Точный расчёт углов броска эндер-пёрла в точку или в движущуюся цель." },
        { sig: "predict.projectile(x, y, z, vx, vy, vz, gravity, drag, maxTicks)", ret: "ScriptVec[]", desc: "Симуляция траектории любого снаряда (лук, пёрл, зелье, снежок)." }
      ]
    },
    {
      id: "scoreboard",
      name: "scoreboard",
      group: "system",
      desc: "Чтение серверного скорборда (боковой панели), боссбаров, команд/префиксов игроков и заголовка/подвала Tab.",
      example: "var bal = scoreboard.numberAfter('Баланс');\nvar bars = scoreboard.bossBars();",
      methods: [
        { sig: "scoreboard.title() / lines() / rawLines()", ret: "string | string[]", desc: "Заголовок и упорядоченные строки боковой панели скорборда." },
        { sig: "scoreboard.findLine(contains) / numberAfter(prefix)", ret: "string | number", desc: "Поиск строки по подстроке и извлечение числа после префикса (баланс, КТ, онлайн)." },
        { sig: "scoreboard.teamOf(name) / prefixOf(name) / suffixOf(name)", ret: "string", desc: "Команда, префикс и суффикс игрока на сервере." },
        { sig: "scoreboard.bossBars()", ret: "Array<{name,rawName,percent,color}>", desc: "Все активные боссбары на экране с процентом заполнения и цветом." },
        { sig: "scoreboard.tabHeader() / tabFooter()", ret: "string", desc: "Текст верхней и нижней части Tab-листа." }
      ]
    },
    {
      id: "alerts",
      name: "alerts",
      group: "system",
      desc: "Интеграция с центром уведомлений Axelotol, базой друзей/персонала, детектором ваниша и плейсхолдерами клиента.",
      example: "alerts.ok('Готово', 2500);\nvar vanished = alerts.vanishedStaff();\nvar msg = alerts.expand('Я на {xyz}, HP {hp}');",
      methods: [
        { sig: "alerts.info / ok / warn / error(text, ms?)", ret: "void", desc: "Уведомления в NotificationCenter с выбором типа и длительности." },
        { sig: "alerts.warnUnique(id, text, ms) / alerts.clear()", ret: "void", desc: "Обновляемое уведомление без дубликатов по id и очистка стека." },
        { sig: "alerts.totem(victim, count) / ownTotem(left) / kill(victim)", ret: "void", desc: "Фирменные PvP-алерты срабатывания тотемов и убийств." },
        { sig: "alerts.friends() / isFriend / addFriend / removeFriend(name)", ret: "string[] | boolean | void", desc: "Управление списком друзей клиента с автосохранением." },
        { sig: "alerts.staff() / isStaff / addStaff / removeStaff(name) / vanishedStaff()", ret: "string[] | boolean | void", desc: "Доступ к списку персонала и детектору ваниша (VanishDetector)." },
        { sig: "alerts.normalizeFont(text) / alerts.expand(text)", ret: "string", desc: "Нормализация декоративных шрифтов (ᴍᴏᴅᴇʀ -> moder) и раскрытие {xyz}/{near}/{hp}." }
      ]
    },
    {
      id: "engine",
      name: "engine",
      group: "system",
      desc: "Мета-управление клиентским движком: таймер тиков, управление другими скриптами, eval в области скрипта и телеметрия JVM.",
      example: "engine.setTimer(1.25);\nvar list = engine.scripts();\nchats.info('RAM: ' + engine.memoryUsedMb() + '/' + engine.memoryMaxMb() + ' MB');",
      methods: [
        { sig: "engine.timer() / setTimer(factor) / resetTimer()", ret: "number | void", desc: "Чтение и изменение множителя скорости игрового таймера (0.05..20)." },
        { sig: "engine.scripts() / isLoaded(name)", ret: "Array | boolean", desc: "Список всех загруженных скриптов с CPU, статусом, ошибками и обработчиками." },
        { sig: "engine.enableScript / disableScript / toggleScript / reloadScript(name) / reloadAll()", ret: "boolean | void", desc: "Программное включение, выключение и hot-reload других скриптов." },
        { sig: "engine.eval(code) / engine.evalIn(scriptName, code)", ret: "string", desc: "Выполнение JS глобально или внутри области видимости конкретного скрипта." },
        { sig: "engine.memoryUsedMb() / memoryMaxMb() / fps() / uptimeMs() / threads() / platform()", ret: "number | string", desc: "Телеметрия памяти JVM, потоков, FPS и платформы." },
        { sig: "engine.javaClass(className)", ret: "Class | null", desc: "Получение Java Class по полному имени." }
      ]
    },
    {
      id: "module",
      name: "module",
      group: "system",
      desc: "Контроль самого скрипт-модуля: создание настроек в ClickGUI, подписка на события, JSON и состояние.",
      example: "var range = module.addSlider('Дистанция', 4.5, 1.0, 12.0);\nvar active = module.addBoolean('Подсветка', true);",
      methods: [
        { sig: "module.getName() / getDescription() / getAuthor() / getVersion()", ret: "string", desc: "Метаданные из манифеста script." },
        { sig: "module.isState() / module.setState(bool)", ret: "boolean | void", desc: "Включение или выключение модуля скрипта." },
        { sig: "module.addBoolean(name, def)", ret: "BooleanSetting", desc: "Переключатель (чтение: .isValue())." },
        { sig: "module.addSlider(name, def, min, max)", ret: "SliderSettings", desc: "Ползунок с плавающей точкой (.getValue())." },
        { sig: "module.addIntSlider(name, def, min, max)", ret: "SliderSettings", desc: "Целочисленный ползунок (.getValue())." },
        { sig: "module.addSelect(name, def, options[])", ret: "SelectSetting", desc: "Выбор одного режима (.getSelected(), .isSelected(v))." },
        { sig: "module.addMultiSelect(name, options[])", ret: "MultiSelectSetting", desc: "Множественный выбор (.isSelected(v))." },
        { sig: "module.addText(name, def)", ret: "TextSetting", desc: "Текстовое поле (.getText())." },
        { sig: "module.addColor(name, argb)", ret: "ColorSetting", desc: "Палитра цвета (.getColor())." },
        { sig: "module.addBind(name, keyCode)", ret: "BindSetting", desc: "Клавиша привязки (.getKey())." },
        { sig: "module.addButton(name, label, fn)", ret: "ButtonSetting", desc: "Кнопка действия в ClickGUI." },
        { sig: "module.addGroup(name, def)", ret: "GroupSetting", desc: "Сворачиваемая группа настроек." },
        { sig: "module.parseJson(str) / module.stringifyJson(val)", ret: "any | string", desc: "Безопасный JSON.parse / JSON.stringify." }
      ]
    },
    {
      id: "client",
      name: "client",
      group: "system",
      desc: "Управление модулями клиента, друзьями, уведомлениями, командами и параметрами окна.",
      example: "if (client.inGame() && !client.isEnabled('Sprint')) {\n    client.enable('Sprint');\n}",
      methods: [
        { sig: "client.name() / client.version() / client.prefix()", ret: "string", desc: "Название, версия клиента и текущий префикс команд." },
        { sig: "client.inGame() / client.fps() / client.time()", ret: "boolean | number", desc: "Статус игры, FPS и текущее время (мс)." },
        { sig: "client.screenWidth() / screenHeight() / mouseX() / mouseY()", ret: "number", desc: "Масштабированные размеры экрана и позиция курсора." },
        { sig: "client.serverAddress() / client.username()", ret: "string", desc: "Адрес текущего сервера и имя аккаунта." },
        { sig: "client.moduleNames() / client.module(name)", ret: "string[] | Module", desc: "Список всех модулей клиента и доступ к модулю по имени." },
        { sig: "client.isEnabled(name) / enable(name) / disable(name) / toggle(name)", ret: "boolean", desc: "Чтение и переключение состояния любого модуля." },
        { sig: "client.notify(msg) / client.notifyError(msg)", ret: "void", desc: "Обычное или аварийное уведомление клиента." },
        { sig: "client.command(cmd) / client.say(msg)", ret: "void", desc: "Запуск клиентской команды или отправка сообщения в чат сервера." },
        { sig: "client.isFriend(name) / addFriend(name) / removeFriend(name) / isStaff(name)", ret: "boolean | void", desc: "Управление списком друзей и проверка персонала." }
      ]
    },
    {
      id: "gfx",
      name: "gfx",
      group: "render",
      desc: "Высокоуровневая 2D/3D графика на базе VulkanMod-конвейеров Axelotol: карточки, стекло, графики, иконки, 3D ESP и трассеры.",
      example: "gfx.glass(14, 14, 160, 46, 8, 220);\ngfx.bold('Axelotol Telemetry', 24, 22, 6.5, theme.text(255));\ngfx.bar(24, 44, 140, 4, me.health() / me.maxHealth(), 230);",
      methods: [
        { sig: "gfx.rect / round / outline / hairline(x, y, w, h, ...)", ret: "void", desc: "Прямоугольники, скруглённые плашки и тонкие рамки." },
        { sig: "gfx.card / plate / inset / glass(x, y, w, h, r, alpha)", ret: "void", desc: "Готовые поверхности в едином стиле интерфейса Axelotol." },
        { sig: "gfx.gradient / shadow / softShadow / glow / blur(...)", ret: "void", desc: "Градиенты, мягкие тени, свечение и размытие фона." },
        { sig: "gfx.chip / keycap / divider / dot / bar / meter(...)", ret: "void", desc: "Чипы, клавиши, разделители и прогресс-бары." },
        { sig: "gfx.arc / ring / line / poly(points, thick, color)", ret: "void", desc: "Дуги, кольца, линии и ломаные." },
        { sig: "gfx.text / textCenter / textRight / bold / title / code(...)", ret: "void", desc: "Отрисовка MSDF-шрифтами с авто-метриками." },
        { sig: "gfx.width(text, size) / height(size) / clip(...) / wrap(...)", ret: "number | string | string[]", desc: "Измерение, обрезка и перенос текста." },
        { sig: "gfx.icon / iconCentered / iconSpinning / icons()", ret: "void | string[]", desc: "Встроенные векторные иконки клиента." },
        { sig: "gfx.box3 / blockBox / entityBox / esp(entity, color, thick, line, fill)", ret: "void", desc: "3D-боксы в мире (вызывать в onRender3d)." },
        { sig: "gfx.line3 / circle3 / text3 / tracer(entity, color, thick)", ret: "void", desc: "3D-линии, окружности, надписи в мире и трассеры." },
        { sig: "gfx.series(name, val) / graph(name, x, y, w, h, color)", ret: "void", desc: "Живые графики (спарклайны) прямо на HUD." }
      ]
    },
    {
      id: "hud",
      name: "hud",
      group: "render",
      desc: "Регистрация перетаскиваемых HUD-виджетов с якорями, масштабом и авто-очисткой при выключении скрипта.",
      example: "hud.widget('SpeedCard', 16, 80, 130, 34, function (w, ctx, alpha) {\n    gfx.card(w.getX(), w.getY(), w.getWidth(), w.getHeight(), 8, alpha);\n    gfx.bold(me.speed().toFixed(1) + ' b/s', w.getX() + 10, w.getY() + 11, 6, theme.text(alpha));\n});",
      methods: [
        { sig: "hud.widget(name, x, y, w, h, drawFn)", ret: "ScriptWidget", desc: "Создаёт или обновляет перетаскиваемый виджет HUD." },
        { sig: "hud.remove(name) / hud.removeAll()", ret: "boolean | number", desc: "Удаляет один или все виджеты этого скрипта." },
        { sig: "hud.exists(name) / hud.list() / hud.get(name)", ret: "boolean | string[] | ScriptWidget", desc: "Поиск и список виджетов." },
        { sig: "hud.move(name, x, y) / hud.resize(name, w, h)", ret: "boolean", desc: "Меняет координаты и размер виджета." },
        { sig: "hud.enable(name, bool) / hud.enabled(name)", ret: "boolean", desc: "Показать или скрыть виджет." },
        { sig: "hud.scale(name, val) / hud.opacity(name, val)", ret: "boolean", desc: "Настройка масштаба и прозрачности." },
        { sig: "hud.anchor(name, corner, ox, oy)", ret: "boolean", desc: "Привязка к углу экрана ('TOP_LEFT', 'BOTTOM_RIGHT' и др.)." }
      ]
    },
    {
      id: "shader",
      name: "shader",
      group: "render",
      desc: "Компиляция собственных GLSL-шейдеров, передача uniform-переменных и встроенные пост-эффекты (Kawase, Glass, Bloom). Автоматически освобождает GPU-ресурсы при выгрузке.",
      example: "var fx = shader.compile(fragSource, '');\nshader.uniform(fx, 'uPower', 0.8);\nshader.draw(fx, 20, 20, 200, 120, 10);",
      methods: [
        { sig: "shader.compile(fragmentSrc, vertexSrc?)", ret: "Glsl", desc: "Компилирует GLSL-шейдер из строки. Проверяйте glsl.ok()." },
        { sig: "shader.fromFile(fragPath, vertPath?)", ret: "Glsl", desc: "Загружает шейдер из файла (относительно Axelotol/scripts/ или по абсолютному пути)." },
        { sig: "shader.uniform(glsl, name, value)", ret: "void", desc: "Передаёт float, int, vec2/3/4 в uniform-переменную." },
        { sig: "shader.draw(glsl, x, y, w, h, radius)", ret: "void", desc: "Отрисовывает шейдер в прямоугольнике с опциональной рамкой." },
        { sig: "shader.fullscreen(glsl)", ret: "void", desc: "Отрисовывает шейдер на весь экран." },
        { sig: "shader.kawase / glass / bloom(x, y, w, h, radius)", ret: "void", desc: "Встроенные GPU-эффекты размытия, стекла и свечения." },
        { sig: "shader.chroma(amount) / shader.distort(amount)", ret: "void", desc: "Полноэкранные эффекты хроматической аберрации и искажения." },
        { sig: "shader.closeAll()", ret: "void", desc: "Освобождает все скомпилированные шейдеры скрипта." }
      ]
    },
    {
      id: "theme",
      name: "theme",
      group: "render",
      desc: "Палитра активной темы клиента: ваш HUD-скрипт автоматически подстраивается под выбранную пользователем тему.",
      example: "gfx.round(10, 10, 140, 28, 6, theme.raised(220));\ngfx.text('Status OK', 18, 19, 6, theme.good(255));",
      methods: [
        { sig: "theme.accent(a) / accentSoft(a) / accentDeep(a) / accentLift(a)", ret: "int", desc: "Акцентные цвета темы с нужной альфой 0..255." },
        { sig: "theme.text(a) / textDim(a) / textFaint(a) / textGhost(a)", ret: "int", desc: "Иерархия цветов текста." },
        { sig: "theme.base(a) / bg(a) / raised(a) / inset(a)", ret: "int", desc: "Поверхности и фоны карточек." },
        { sig: "theme.line(a) / lineSoft(a) / sheen(a) / shade(a)", ret: "int", desc: "Границы, блики и тени." },
        { sig: "theme.good(a) / warn(a) / bad(a) / state(ok, a) / gauge(ratio, a)", ret: "int", desc: "Семантические цвета статусов и шкал." },
        { sig: "theme.light() / theme.size(v) / theme.unit()", ret: "boolean | number", desc: "Признак светлой темы и базовые UI-единицы." }
      ]
    },
    {
      id: "anim",
      name: "anim",
      group: "render",
      desc: "Плавные анимации, пружины (spring), секундомеры, печатная машинка и вспышки без ручной возни с deltaTime.",
      example: "var alpha = anim.fade('panel', combat.inCombat(), 10);\nvar hp = anim.to('hp', me.health(), 12);",
      methods: [
        { sig: "anim.to(name, target, rate)", ret: "number", desc: "Экспоненциальное сглаживание числа к цели." },
        { sig: "anim.fade(name, visible, rate)", ret: "number", desc: "Плавное появление/исчезновение 0..1." },
        { sig: "anim.count(name, target, perSec)", ret: "number", desc: "Линейный счётчик с заданной скоростью." },
        { sig: "anim.spring(initial, stiffness)", ret: "ScriptSpring", desc: "Физическая пружина (.to(), .get(), .snap(), .idle())." },
        { sig: "anim.watch()", ret: "ScriptStopwatch", desc: "Секундомер (.elapsed(), .passed(ms), .reset(), .cycle(ms))." },
        { sig: "anim.type(name, text, charsPerSec)", ret: "string", desc: "Эффект постепенного набора текста." },
        { sig: "anim.mark(name) / since(name) / flash(name, durationMs)", ret: "void | number", desc: "Временные метки и затухающие вспышки 1..0." },
        { sig: "anim.blink(ms) / cycle(ms, steps) / pulse(ms) / sweep(ms)", ret: "boolean | number", desc: "Периодические циклы и пульсации." }
      ]
    },
    {
      id: "screen",
      name: "screen",
      group: "render",
      desc: "Проекция 3D-координат в 2D экранные, проверка фрустума, scissor-обрезка и ховер-проверки.",
      example: "var p = screen.project(0, 80, 0);\nif (p && screen.inFront(0, 80, 0)) gfx.text('Spawn', p.x, p.y, 6, -1);",
      methods: [
        { sig: "screen.width() / height() / centerX() / centerY() / scale()", ret: "number", desc: "Размеры и масштаб GUI." },
        { sig: "screen.mouseX() / mouseY() / hovered(x, y, w, h)", ret: "number | boolean", desc: "Курсор и попадание в прямоугольник." },
        { sig: "screen.open() / isGui() / isChat() / isInventory() / close()", ret: "string | boolean | void", desc: "Текущий открытый экран и его закрытие." },
        { sig: "screen.project(x, y, z) / inFront(x, y, z) / inFrustum(x, y, z, r)", ret: "ScriptVec | boolean", desc: "Проекция точки из 3D в 2D и видимость в камере." },
        { sig: "screen.box(entity)", ret: "number[] | null", desc: "Экранный 2D bounding-box сущности [minX, minY, maxX, maxY]." },
        { sig: "screen.clip(x, y, w, h) / screen.clipEnd()", ret: "void", desc: "Ограничивает область 2D-отрисовки (scissor)." }
      ]
    },
    {
      id: "entity",
      name: "entity",
      group: "player",
      desc: "Поиск сущностей, чтение их параметров, экипировки, эффектов и расчёт урона кристаллом.",
      example: "var list = entity.players(24);\nvar near = entity.closest(list);\nif (near) chat(entity.name(near) + ' — ' + entity.health(near) + ' HP');",
      methods: [
        { sig: "entity.all / players / hostiles / animals / items / living(radius)", ret: "Entity[]", desc: "Выборка сущностей нужного типа в радиусе." },
        { sig: "entity.ofType(typeId, radius) / byName(name) / byId(id)", ret: "Entity[] | Entity", desc: "Поиск по ID типа, нику игрока или entity ID." },
        { sig: "entity.closest(list) / entity.weakest(list)", ret: "Entity | null", desc: "Выбирает ближайшую или самую слабую цель из массива." },
        { sig: "entity.name / type / id / dist / flatDist(e)", ret: "string | number", desc: "Базовая информация и дистанции." },
        { sig: "entity.pos / eyes / velocity / speed / yaw / pitch(e)", ret: "ScriptVec | number", desc: "Положение и движение сущности." },
        { sig: "entity.health / maxHealth / absorption / armor / alive(e)", ret: "number | boolean", desc: "Боевые характеристики сущности." },
        { sig: "entity.held / offhand / gear(e, slot) / effect(e, id) / effects(e)", ret: "string | number | string[]", desc: "Предметы в руках, броня и эффекты." },
        { sig: "entity.visible(e) / friend(e) / staff(e) / isPlayer(e) / isSelf(e)", ret: "boolean", desc: "Видимость и принадлежность сущности." },
        { sig: "entity.crystalDamage(x, y, z, e) / exposure(x, y, z, e)", ret: "number", desc: "Расчёт взрывного урона кристалла по цели." }
      ]
    },
    {
      id: "inv",
      name: "inv",
      group: "player",
      desc: "Полный контроль инвентаря, хотбара, прочности предметов, свапов и слотов брони.",
      example: "var slot = inv.findHotbar('ender_pearl');\nif (slot >= 0) { inv.saveSlot(); inv.select(slot); interact.use(); inv.restoreSlot(); }",
      methods: [
        { sig: "inv.find(id) / findHotbar(id) / findInventory(id) / has(id) / total(id)", ret: "number | boolean", desc: "Поиск слота и подсчёт предметов по ID." },
        { sig: "inv.id(slot) / label(slot) / count(slot) / empty(slot) / enchanted(slot)", ret: "string | number | boolean", desc: "Метаданные конкретного слота." },
        { sig: "inv.durability(slot) / damage(slot) / maxDamage(slot)", ret: "number", desc: "Прочность (0..1) и износ инструмента/брони." },
        { sig: "inv.held() / offhand() / armor(slot) / selected() / firstEmpty()", ret: "string | number", desc: "Текущая экипировка и свободные слоты." },
        { sig: "inv.select(hotbar) / selectSilent(hotbar) / saveSlot() / restoreSlot()", ret: "void", desc: "Переключение слота хотбара с возможностью отката." },
        { sig: "inv.swap(from, to) / hotbar(invSlot, hotSlot) / toOffhand(slot)", ret: "void", desc: "Перемещение и обмен предметов между слотами." },
        { sig: "inv.click(slot, btn, type) / drop(slot, whole) / close()", ret: "void", desc: "Клики в окне контейнера, выброс и закрытие." },
        { sig: "inv.eating() / elytra() / hasElytra() / rotate(id)", ret: "boolean | number", desc: "Хелперы для еды, элитр и ротации расходников." }
      ]
    },
    {
      id: "rotation",
      name: "rotation",
      group: "player",
      desc: "Углы поворота, серверная ротация, GCD-сетка (обход античитов), шаговое доведение и проверка FOV.",
      example: "var t = combat.nearest(6);\nif (t) rotation.silent(util.yawTo(t), util.pitchTo(t));",
      methods: [
        { sig: "rotation.yaw() / pitch() / serverYaw() / serverPitch() / outgoingYaw() / outgoingPitch()", ret: "number", desc: "Клиентские, серверные и исходящие углы." },
        { sig: "rotation.gcd() / rotation.sens() / rotation.onGrid(yaw, pitch)", ret: "number | boolean", desc: "Шаг чувствительности мыши и проверка выравнивания по GCD." },
        { sig: "rotation.look(yaw, pitch) / rotation.silent(yaw, pitch)", ret: "void", desc: "Видимый поворот камеры или тихая серверная ротация." },
        { sig: "rotation.at(entity) / atPoint(x, y, z) / atBlock(x, y, z)", ret: "void", desc: "Наведение на сущность, точку или центр блока." },
        { sig: "rotation.yawTo(x, y, z) / pitchTo(x, y, z) / diff(a, b) / step(a, b, max)", ret: "number", desc: "Расчёт углов и плавный шаг с ограничением скорости." },
        { sig: "rotation.facing(entity, fovDeg) / vector(yaw, pitch) / snapped(yaw, pitch)", ret: "boolean | ScriptVec", desc: "Проверка угла обзора и привязка угла к GCD-сетке." }
      ]
    },
    {
      id: "interact",
      name: "interact",
      group: "player",
      desc: "Взаимодействие с миром и сущностями: удары, установка и копание блоков, использование предметов.",
      example: "if (interact.inReach(x, y, z)) interact.placeHeld(x, y, z);",
      methods: [
        { sig: "interact.attack(e) / attackSafe(e, swing) / attackTarget()", ret: "void", desc: "Атака сущности или цели под прицелом." },
        { sig: "interact.use() / useOffhand() / useEntity(e) / swing() / swingOffhand()", ret: "void", desc: "ПКМ, взмах рукой и взаимодействие с сущностью." },
        { sig: "interact.place(x, y, z, face, hotbar, silent, swing) / placeHeld(x, y, z)", ret: "void", desc: "Установка блока на указанную грань." },
        { sig: "interact.mine(x, y, z, face) / stopMining()", ret: "boolean | void", desc: "Копание блока и отмена копания." },
        { sig: "interact.busy() / inReach(x, y, z) / aimedAt(x, y, z) / aimedAtEntity(e)", ret: "boolean", desc: "Проверки досягаемости и наведения." },
        { sig: "interact.slot(hotbar?) / slotSilent(hotbar) / sprint(v) / sneak(v) / elytra()", ret: "number | void", desc: "Управление слотом, спринтом, шифтом и раскрытием элитр." }
      ]
    },
    {
      id: "block",
      name: "block",
      group: "world",
      desc: "Чтение блоков, поиск руд/сундуков в радиусе, освещённость, биомы и рейкаст.",
      example: "var chests = block.find('chest', 24);\nchat('Найдено сундуков: ' + chests.length);",
      methods: [
        { sig: "block.id(x, y, z) / name(x, y, z) / is(x, y, z, blockId)", ret: "string | boolean", desc: "Идентификатор, отображаемое имя и сравнение блока." },
        { sig: "block.isAir / isSolid / isPassable / isLiquid / isReplaceable(x, y, z)", ret: "boolean", desc: "Физические свойства блока." },
        { sig: "block.hardness / light / skyLight / biome(x, y, z) / top(x, z)", ret: "number | string", desc: "Твёрдость, свет, биом и верхний блок столбца." },
        { sig: "block.pos() / below() / inside() / canStand(x, y, z)", ret: "ScriptVec | string | boolean", desc: "Блоки вокруг игрока и проверка безопасности опоры." },
        { sig: "block.find(id, radius) / nearest(id, radius) / count(id, radius)", ret: "ScriptVec[] | ScriptVec | number", desc: "Поиск и подсчёт блоков в сфере вокруг игрока." },
        { sig: "block.target() / targetSide() / raycast(dist) / inReach(x, y, z)", ret: "ScriptVec | string | boolean", desc: "Блок под прицелом и луч видимости." },
        { sig: "block.place() / placeAt(x, y, z, side, hotbar) / destroy(x, y, z)", ret: "boolean | void", desc: "Установка и разрушение блока." }
      ]
    },
    {
      id: "move",
      name: "move",
      group: "world",
      desc: "Скорость, импульс, вектор направления движения, стрейфы и состояние клавиш WASD.",
      example: "if (move.moving() && move.onGround()) {\n    var dir = move.direction(0.28);\n}",
      methods: [
        { sig: "move.speed() / perTick() / velocity()", ret: "number | ScriptVec", desc: "Горизонтальная скорость (бл/с, бл/тик) и 3D-вектор скорости." },
        { sig: "move.setVelocity(x, y, z) / push(x, y, z) / stop() / boost(bpt)", ret: "void", desc: "Изменение импульса и остановка движения." },
        { sig: "move.direction(bpt) / strafe(fwd, side, bpt) / moveYaw()", ret: "ScriptVec | number", desc: "Расчёт вектора стрейфа и угла движения." },
        { sig: "move.moving() / onGround() / inWater() / inLava() / flying() / elytra()", ret: "boolean", desc: "Состояние перемещения игрока." },
        { sig: "move.groundDistance() / fallDistance() / jump()", ret: "number | void", desc: "Высота до земли, падение и прыжок." },
        { sig: "move.w() / a() / s() / d() / input() / pressed(key) / press(key, down)", ret: "boolean | ScriptVec | void", desc: "Чтение и программное нажатие клавиш движения." }
      ]
    },
    {
      id: "env",
      name: "env",
      group: "world",
      desc: "Информация о сервере, TPS, пинге, игроках в табе, времени суток, погоде и измерении.",
      example: "chat('TPS: ' + env.tps().toFixed(1) + ' | Ping: ' + env.ping() + 'ms | Online: ' + env.online());",
      methods: [
        { sig: "env.tps() / tickMs() / tickRatio() / lagging() / tpsFresh()", ret: "number | boolean", desc: "Живой мониторинг TPS сервера и фризов." },
        { sig: "env.ping(playerName?) / online() / names()", ret: "number | string[]", desc: "Пинг и список игроков в Tab." },
        { sig: "env.server() / singleplayer() / dimension() / nether() / end()", ret: "string | boolean", desc: "Сервер и текущее измерение." },
        { sig: "env.time() / ticks() / day() / hour() / night() / moon()", ret: "number | boolean", desc: "Игровое время, день и фаза луны." },
        { sig: "env.raining() / thundering() / difficulty() / bottom() / topY()", ret: "boolean | string | number", desc: "Погода, сложность и границы мира по высоте." }
      ]
    },
    {
      id: "packets",
      name: "packets",
      group: "system",
      desc: "Перехват, отмена, подмена, чтение полей и отправка сетевых пакетов Minecraft (C2S/S2C).",
      example: "on('packet', function (e) {\n    if (packets.isSend(e) && packets.is(e, 'Swing')) packets.cancel(e);\n});",
      methods: [
        { sig: "packets.isSend(e) / isReceive(e) / cancel(e) / cancelled(e)", ret: "boolean | void", desc: "Направление и отмена пакетного события." },
        { sig: "packets.name(pkt) / is(pkt, match) / raw(e) / replace(e, pkt)", ret: "string | boolean | any", desc: "Имя класса пакета, сопоставление и подмена." },
        { sig: "packets.send(pkt) / sendSilent(pkt)", ret: "void", desc: "Отправка пакета (обычная или в обход обработчиков)." },
        { sig: "packets.field(pkt, name) / fields(pkt)", ret: "any | string[]", desc: "Инспекция полей пакета через рефлексию." },
        { sig: "packets.move / moveFull / look / ground / slot / swing / useItem / command / action / closeScreen(...)", ret: "Packet", desc: "Фабрики готовых C2S-пакетов без ручного импорта классов." }
      ]
    },
    {
      id: "storage",
      name: "storage",
      group: "system",
      desc: "Автоматическое JSON-хранилище в Axelotol/scripts/storage/<script>.json с сохранением при выключении.",
      example: "var kills = storage.inc('kills', 1);\nstorage.save();",
      methods: [
        { sig: "storage.set(k, val) / has(k) / remove(k) / clear() / keys() / size()", ret: "any", desc: "Запись, проверка и удаление ключей." },
        { sig: "storage.getString / getNumber / getInt / getBoolean(k, fallback)", ret: "string | number | boolean", desc: "Типизированное чтение со значением по умолчанию." },
        { sig: "storage.inc(k, delta) / toggle(k)", ret: "number | boolean", desc: "Атомарное увеличение счётчика и инверсия флага." },
        { sig: "storage.getList(k) / setList(k, arr) / push(k, val)", ret: "string[] | void | number", desc: "Работа со списками строк." },
        { sig: "storage.save() / reload() / toJson() / fromJson(json)", ret: "boolean | void | string", desc: "Синхронизация с диском и сериализация." }
      ]
    },
    {
      id: "files",
      name: "files",
      group: "system",
      desc: "Файловая система внутри Axelotol/scripts/data/ с поддержкой вложенных папок, бинарного Base64, копирования и доступа к скриптам.",
      example: "files.mkdir('logs');\nfiles.saveJson('logs/session.json', { kills: 4, server: net.ip() });",
      methods: [
        { sig: "files.dir() / axelotolDir() / path(name) / exists(name) / mkdir(dir)", ret: "string | boolean", desc: "Рабочие каталоги, проверка существования и создание вложенных папок." },
        { sig: "files.list(subDir?)", ret: "string[]", desc: "Список файлов и подпапок (папки оканчиваются на '/')." },
        { sig: "files.read(name) / lines(name) / write(name, text) / append(name, text)", ret: "string | string[] | boolean", desc: "Чтение и запись UTF-8 файлов по относительному пути (поддерживает подпапки)." },
        { sig: "files.copy(src, dst) / move(src, dst) / delete(name)", ret: "boolean", desc: "Копирование, перенос и удаление файлов." },
        { sig: "files.readBase64(name) / writeBase64(name, b64)", ret: "string | boolean", desc: "Чтение и запись произвольных бинарных файлов в Base64." },
        { sig: "files.readScript(relPath) / writeScript(relPath, text)", ret: "string | boolean", desc: "Чтение и запись файлов внутри каталога Axelotol/scripts/." },
        { sig: "files.json(name) / saveJson(name, value) / size(name) / modified(name)", ret: "any | boolean | number", desc: "JSON-сериализация, размер и время изменения." }
      ]
    },
    {
      id: "http",
      name: "http",
      group: "system",
      desc: "HTTP-клиент (GET/POST/PUT/PATCH/DELETE/HEAD, синхронный и асинхронный режимы, Bearer/Basic auth, скачивание файлов, таймаут до 300с).",
      example: "http.bearer(token).timeout(15).get('https://api.example.com/status', function (code, body) {\n    if (code === 200) console.log(body);\n});",
      methods: [
        { sig: "http.get / delete / head(url, cb)", ret: "void", desc: "Асинхронные запросы без тела. Колбэк вызывается в главном потоке: (status, body)." },
        { sig: "http.post / put / patch(url, body, cb)", ret: "void", desc: "Асинхронная отправка JSON/текста на сервер." },
        { sig: "http.getSync(url) / postSync(url, body)", ret: "string", desc: "Синхронные запросы (использовать осторожно вне рендера)." },
        { sig: "http.request(method, url, body, cb) / download(url, fileName, cb)", ret: "void", desc: "Произвольный HTTP-метод или сохранение файла в scripts/data/." },
        { sig: "http.header(k, v) / clearHeaders() / bearer(tok) / basicAuth(u, p) / timeout(sec)", ret: "ScriptHttpApi", desc: "Заголовки, авторизация и таймаут до 300 секунд." },
        { sig: "http.encode(text) / query(url, key, value)", ret: "string", desc: "URL-кодирование и сборка query-параметров." }
      ]
    },
    {
      id: "config",
      name: "config",
      group: "system",
      desc: "Чтение и изменение настроек любых встроенных модулей клиента и управление профилями.",
      example: "config.set('KillAura', 'Дистанция удара', 3.1);\nconfig.loadProfile('pvp');",
      methods: [
        { sig: "config.modules() / enabled(mod) / category(mod)", ret: "string[] | boolean | string", desc: "Инспекция модулей клиента." },
        { sig: "config.bind(mod) / setBind(mod, key)", ret: "number | boolean", desc: "Чтение и смена бинда модуля." },
        { sig: "config.settings(mod) / has(mod, s) / type(mod, s) / options(mod, s)", ret: "string[] | boolean | string", desc: "Структура настроек модуля." },
        { sig: "config.get(mod, s) / set(mod, s, val) / toggle(mod, s) / pick(mod, s, opt)", ret: "any | boolean", desc: "Чтение и изменение значений." },
        { sig: "config.save() / profile() / profiles() / saveProfile(n) / loadProfile(n)", ret: "void | string | string[] | boolean", desc: "Сохранение и переключение конфиг-профилей." }
      ]
    },
    {
      id: "bus",
      name: "bus",
      group: "system",
      desc: "Межскриптовая шина событий и общее состояние — позволяет нескольким скриптам обмениваться данными.",
      example: "bus.on('target:found', function (name) { notify('Цель: ' + name); });\nbus.emit('target:found', combat.targetName());",
      methods: [
        { sig: "bus.on(topic, fn) / bus.off(topic?)", ret: "void", desc: "Подписка и отписка от топика (автоочистка при unload)." },
        { sig: "bus.emit(topic, payload?)", ret: "number", desc: "Отправляет событие всем активным подписчикам." },
        { sig: "bus.set(k, v) / get(k) / has(k) / keys() / clear() / topics()", ret: "any", desc: "Общее key-value хранилище в памяти между скриптами." }
      ]
    },
    {
      id: "party",
      name: "party",
      group: "system",
      desc: "Доступ к системе Axelotol Party: участники, их HP/тотемы/координаты, цели, пинги и пати-чат.",
      example: "if (party.present()) party.ping('enemy', me.x(), me.y(), me.z(), 'Здесь враг');",
      methods: [
        { sig: "party.present() / name() / pin() / target() / protects(player)", ret: "boolean | string", desc: "Статус пати, выбранная цель и защита союзников." },
        { sig: "party.members() / member(player) / pings()", ret: "Array | Object", desc: "Список участников и активных 3D-пингов." },
        { sig: "party.share(player) / ping(kind, x, y, z, label?) / chat(text)", ret: "void", desc: "Выделение цели, отправка пинга ('point'|'loot'|'danger'|'enemy') и чат пати." }
      ]
    },
    {
      id: "keys",
      name: "keys",
      group: "util",
      desc: "Проверка состояния клавиш клавиатуры, кнопок мыши, модификаторов и обработка KeyEvent.",
      example: "if (keys.isPressed('R') && !keys.typing()) chat('Нажата R');",
      methods: [
        { sig: "keys.code(name) / name(code) / names()", ret: "number | string | string[]", desc: "Конвертация между GLFW-кодами и именами клавиш." },
        { sig: "keys.isPressed(key) / mouse(btn) / shift() / ctrl() / alt()", ret: "boolean", desc: "Текущее удержание клавиш и модификаторов." },
        { sig: "keys.typing() / bound(name) / bindCode(name)", ret: "boolean | number", desc: "Открыто ли поле ввода и проверка биндов Minecraft." },
        { sig: "keys.event(e) / down(e, name) / released(e, name)", ret: "number | boolean", desc: "Удобный разбор аргумента события onKey." }
      ]
    },
    {
      id: "sound",
      name: "sound",
      group: "util",
      desc: "Проигрывание встроенных UI-звуков клиента и любых звуковых событий Minecraft.",
      example: "sound.ping();\nsound.play('minecraft:entity.experience_orb.pickup', 0.8, 1.2);",
      methods: [
        { sig: "sound.play(id, volume?, pitch?)", ret: "void", desc: "Проигрывает звук по ID (например 'axelotol:notice' или 'minecraft:ui.button.click')." },
        { sig: "sound.playAt(id, x, y, z, volume, pitch)", ret: "void", desc: "Позиционный 3D-звук в мире." },
        { sig: "sound.click() / on() / off() / ping()", ret: "void", desc: "Быстрые встроенные звуковые сигналы клиента." },
        { sig: "sound.volume() / names()", ret: "number | string[]", desc: "Текущая громкость и список звуков." }
      ]
    },
    {
      id: "math",
      name: "math",
      group: "util",
      desc: "Игровая математика: интерполяции, изинги, углы, векторы, шум Перлина и статистика массивов.",
      example: "var v = math.vec(1, 0, 2).norm().mul(3.5);\nvar e = math.ease('outCubic', 0.65);",
      methods: [
        { sig: "math.clamp / lerp / map / smooth / approach / damp / ease(name, t)", ret: "number", desc: "Ограничение, перенос диапазона, сглаживание и 20+ кривых easing." },
        { sig: "math.wrap(deg) / angleDiff(a, b) / rad(deg) / deg(rad)", ret: "number", desc: "Нормализация углов (-180..180) и радианы." },
        { sig: "math.dist / flatDist / vec(x, y, z) / fromAngle(yaw, pitch, len)", ret: "number | ScriptVec", desc: "Расстояния и 3D-векторы." },
        { sig: "math.rand / randInt / chance(p) / gauss(mean, dev) / noise / fbm", ret: "number | boolean", desc: "Случайные числа, распределение Гаусса и фрактальный шум." },
        { sig: "math.sum / avg / min / max / median / stdev(array)", ret: "number", desc: "Статистика по JS-массивам чисел." }
      ]
    },
    {
      id: "util",
      name: "util",
      group: "util",
      desc: "Форматирование чисел, времени, строк, Base64, а также быстрые шорткаты игроков и углов.",
      example: "var t = util.duration(125000);\nvar n = util.compact(14500);",
      methods: [
        { sig: "util.format(v, digits) / commas(v) / compact(v) / round(v, d)", ret: "string | number", desc: "Красивое форматирование чисел (14.5k, 1,234)." },
        { sig: "util.clock() / date(pat) / duration(ms) / formatTime(ms) / now() / nanos()", ret: "string | number", desc: "Время, даты и длительности." },
        { sig: "util.strip(s) / truncate(s, max) / base64(s) / unbase64(s) / uuid()", ret: "string", desc: "Очистка цветовых кодов, обрезка, Base64 и UUID." },
        { sig: "util.players() / nearestPlayer(max) / yawTo(e) / pitchTo(e) / distanceTo(e)", ret: "any", desc: "Быстрые игровые хелперы." }
      ]
    },
    {
      id: "seq",
      name: "seq",
      group: "util",
      desc: "Декларативные цепочки асинхронных шагов с задержками и повторами без вложенных setTimeout.",
      example: "seq.create().then(function(){ chat('3'); }).delay(500).then(function(){ chat('2'); }).delay(500).then(function(){ chat('1'); }).run();",
      methods: [
        { sig: "seq.create()", ret: "ScriptSeq", desc: "Создаёт новую последовательность действий." },
        { sig: "s.delay(ms) / s.then(fn) / s.repeat(times)", ret: "ScriptSeq", desc: "Добавляет паузу, шаг или цикл." },
        { sig: "s.run() / s.stop() / s.duration()", ret: "ScriptSeq | void | number", desc: "Запуск, остановка и общая длительность цепочки." }
      ]
    },
    {
      id: "debug",
      name: "debug",
      group: "util",
      desc: "Вотчеры переменных, микробенчмарки, инспекция объектов и статистика памяти/ошибок.",
      example: "debug.watch('Speed', me.speed().toFixed(2));\nvar ms = debug.measure(function () { block.find('chest', 8); }, 20);",
      methods: [
        { sig: "debug.watch(name, val) / unwatch(name) / watches() / clear()", ret: "any", desc: "Отслеживание живых значений в реальном времени." },
        { sig: "debug.time(label) / timeEnd(label) / measure(fn, repeats)", ret: "void | number", desc: "Профилирование и бенчмарк функций." },
        { sig: "debug.type(v) / keys(v) / dump(v) / check(cond, msg)", ret: "string | string[] | boolean", desc: "Дамп объектов и ассерты." },
        { sig: "debug.console(limit) / timings() / memory() / errors()", ret: "any", desc: "Лог консоли, тайминги, занятая RAM и счётчик ошибок." }
      ]
    },
    {
      id: "vec",
      name: "ScriptVec",
      group: "util",
      desc: "Иммутабельный 3D-вектор, возвращаемый из me.pos(), entity.pos(), block.find() и math.vec(x, y, z).",
      example: "var a = me.pos();\nvar b = math.vec(0, 64, 0);\nvar dir = b.minus(a).norm();",
      methods: [
        { sig: "v.x / v.y / v.z", ret: "number", desc: "Публичные координаты вектора." },
        { sig: "v.add(dx, dy, dz) / plus(o) / minus(o) / mul(k) / withY(y) / floor()", ret: "ScriptVec", desc: "Векторная арифметика." },
        { sig: "v.length() / flat() / norm() / dot(o) / cross(o) / dist(o)", ret: "number | ScriptVec", desc: "Длина, нормализация, скалярное/векторное произведение." },
        { sig: "v.lerp(other, t) / rotateY(deg) / yaw() / pitch()", ret: "ScriptVec | number", desc: "Интерполяция, поворот вокруг Y и углы направления." }
      ]
    }
  ],

  events: [
    { key: "tick", cb: "onTick", cat: "Игровой цикл", cancel: false, desc: "Вызывается каждый игровой тик (20 раз/сек)." },
    { key: "render2d", cb: "onRender2d", cat: "Рендер", cancel: false, desc: "Отрисовка 2D HUD, графиков и шейдеров на экране." },
    { key: "render3d", cb: "onRender3d", cat: "Рендер", cancel: false, desc: "Отрисовка в 3D-мире (боксы, линии, круги, трассеры)." },
    { key: "camera", cb: "onCamera", cat: "Рендер", cancel: false, isNew: true, desc: "Обновление позиции и углов камеры." },
    { key: "fov", cb: "onFov", cat: "Рендер", cancel: false, isNew: true, desc: "Расчёт поля зрения (FOV) текущего кадра." },
    { key: "attack", cb: "onAttack", cat: "Бой", cancel: true, desc: "Игрок атакует сущность." },
    { key: "interact", cb: "onInteract", cat: "Бой", cancel: true, desc: "Взаимодействие с сущностью (ПКМ)." },
    { key: "rotation", cb: "onRotation", cat: "Бой", cancel: false, desc: "Обновление клиентской и серверной ротации." },
    { key: "move", cb: "onMove", cat: "Движение", cancel: true, desc: "Обработка перемещения игрока." },
    { key: "jump", cb: "onJump", cat: "Движение", cancel: true, desc: "Прыжок игрока." },
    { key: "input", cb: "onInput", cat: "Движение", cancel: false, isNew: true, desc: "Ввод движения (WASD, прыжок, приседание)." },
    { key: "key", cb: "onKey", cat: "Ввод", cancel: false, desc: "Нажатие или отпускание клавиши клавиатуры." },
    { key: "packet", cb: "onPacket", cat: "Сеть", cancel: true, desc: "Отправка (C2S) или получение (S2C) сетевого пакета." },
    { key: "chatSend", cb: "onChatSend", cat: "Чат", cancel: true, desc: "Игрок отправляет сообщение в чат." },
    { key: "chatReceive", cb: "onChatReceive", cat: "Чат", cancel: true, desc: "Клиент получил сообщение из чата." },
    { key: "entitySpawn", cb: "onEntitySpawn", cat: "Мир", cancel: false, desc: "В мире появилась новая сущность." },
    { key: "blockBreak", cb: "onBlockBreak", cat: "Мир", cancel: true, isNew: true, desc: "Игрок ломает блок." },
    { key: "sound", cb: "onSound", cat: "Мир", cancel: true, desc: "Воспроизведение звука в клиенте." },
    { key: "slotClick", cb: "onSlotClick", cat: "Инвентарь", cancel: true, desc: "Клик по слоту инвентаря или сундука." },
    { key: "useItem", cb: "onUseItem", cat: "Инвентарь", cancel: true, desc: "Использование предмета (еда, жемчуг, щит)." },
    { key: "hotbarUpdate", cb: "onHotbarUpdate", cat: "Инвентарь", cancel: false, isNew: true, desc: "Смена активного слота хотбара." },
    { key: "screen", cb: "onScreen", cat: "Интерфейс", cancel: true, desc: "Открытие или смена GUI-экрана." },
    { key: "screenClose", cb: "onScreenClose", cat: "Интерфейс", cancel: false, isNew: true, desc: "Закрытие GUI-экрана." },
    { key: "death", cb: "onDeath", cat: "Состояние", cancel: false, desc: "Открылся экран смерти." },
    { key: "worldLoad", cb: "onWorldLoad", cat: "Мир", cancel: false, desc: "Загрузка мира или подключение к серверу." },
    { key: "worldChange", cb: "onWorldChange", cat: "Мир", cancel: false, desc: "Смена мира или измерения." },
    { key: "gameLeft", cb: "onGameLeft", cat: "Мир", cancel: false, desc: "Отключение от сервера или выход из мира." },
    { key: "moduleToggle", cb: "onModuleToggle", cat: "Клиент", cancel: false, desc: "Включение или выключение любого модуля Axelotol." },
    { key: "travel", cb: "onTravel", cat: "Движение", cancel: true, desc: "Физика перемещения игрока до/после расчёта (getMotion / setMotion / isPre)." },
    { key: "strafe", cb: "onStrafe", cat: "Движение", cancel: false, desc: "Расчёт вектора стрейфа и скорости (getVelocity / setVelocity / getYaw)." },
    { key: "push", cb: "onPush", cat: "Движение", cancel: true, desc: "Отталкивание от игроков, блоков, воды или удочки (getType)." },
    { key: "collision", cb: "onCollision", cat: "Движение", cancel: true, desc: "Столкновение игрока с блоком (getBlock)." },
    { key: "swimming", cb: "onSwimming", cat: "Движение", cancel: true, desc: "Вектор плавания игрока в воде (getVector / setVector)." },
    { key: "firework", cb: "onFirework", cat: "Движение", cancel: false, desc: "Ускорение полёта от фейерверка на элитрах (getVector / setVector)." },
    { key: "mouseRotation", cb: "onMouseRotation", cat: "Ввод", cancel: true, desc: "Сдвиг курсора мыши при повороте камеры (cursorDeltaX / cursorDeltaY)." },
    { key: "cameraPosition", cb: "onCameraPosition", cat: "Рендер", cancel: false, desc: "Подмена 3D-позиции камеры в мире (getPos / setPos)." },
    { key: "entityColor", cb: "onEntityColor", cat: "Рендер", cancel: true, desc: "Изменение цвета отрисовки/подсветки сущностей (getColor / setColor)." },
    { key: "boundingBox", cb: "onBoundingBox", cat: "Бой", cancel: true, desc: "Чтение и изменение хитбокса сущности (box / entity)." },
    { key: "handAnimation", cb: "onHandAnimation", cat: "Рендер", cancel: true, desc: "Анимация взмаха рук и трансформация MatrixStack." },
    { key: "handOffset", cb: "onHandOffset", cat: "Рендер", cancel: true, desc: "Смещение и масштаб предметов в левой/правой руке (matrices / scale)." },
    { key: "swingDuration", cb: "onSwingDuration", cat: "Рендер", cancel: true, desc: "Кастомная длительность анимации взмаха руки (setAnimation)." },
    { key: "hotbarScroll", cb: "onHotbarScroll", cat: "Ввод", cancel: true, desc: "Прокрутка колёсика мыши по хотбару (horizontal / vertical)." },
    { key: "handledScreen", cb: "onHandledScreen", cat: "Интерфейс", cancel: false, desc: "Отрисовка оверлея поверх открытого сундука/аукциона (slotHover, x, y)." },
    { key: "text", cb: "onText", cat: "Клиент", cancel: false, desc: "Глобальная подмена отображаемого текста в клиенте (replaceText / setText)." }
  ],

  recipes: [
    {
      id: "pvp-combat-hud",
      file: "pvp-combat-hud.js",
      category: "PvP",
      title: "PvP Target HUD с бронёй, CPS и окном крита",
      desc: "Перетаскиваемая карточка активной цели с плавной анимацией HP + absorption, статусом критического удара, дистанцией, бронёй и вашим CPS.",
      code: `var lastTargetName = "";
var lastTargetHp = 0;
var lastTargetMax = 20;
var lastTargetArmor = 0;
var lastTargetDist = 0;

var script = {
    name: "CombatTargetHUD",
    description: "Компактная боевая карточка цели с критами, бронёй и CPS",
    author: "Axelotol",
    version: "3.0",
    category: "Combat",
    maxErrors: 0,

    settings: {
        opacity: { type: "int", name: "Прозрачность", value: 232, min: 90, max: 255 },
        showCps: { type: "boolean", name: "Показывать CPS", value: true },
        accent: { type: "color", name: "Акцент шкалы", value: "#D4D4DC" }
    },

    onEnable: function () {
        hud.widget("TargetHUD", 24, 96, 198, 58, function (w, ctx, alpha) {
            var target = combat.target();
            if (target !== null) {
                lastTargetName = combat.targetName();
                lastTargetHp = combat.targetHealth();
                lastTargetMax = Math.max(1, entity.maxHealth(target));
                lastTargetArmor = entity.armor(target);
                lastTargetDist = combat.targetDistance();
            }
            var fade = anim.fade("targetHud", target !== null, 13);
            if (fade < 0.02) return;

            var a = Math.round(Math.min(alpha, cfg.opacity) * fade);
            var x = w.getX(), y = w.getY(), bw = w.getWidth(), bh = w.getHeight();
            var hp = anim.to("targetHp", lastTargetHp, 15);
            var ratio = math.clamp(hp / lastTargetMax, 0, 1);
            var crit = combat.canCrit();

            gfx.glass(x, y, bw, bh, 9, a);
            gfx.hairline(x, y, bw, bh, 9, color.opacity(cfg.accent, fade * 0.45));
            gfx.bold(lastTargetName || "Target", x + 10, y + 8, 6.0, theme.text(a));
            gfx.textRight(lastTargetDist.toFixed(1) + "m  " + (crit ? "CRIT" : "CD"),
                x + bw - 10, y + 8.5, 5.2, crit ? theme.good(a) : theme.textDim(a));

            gfx.meter(x + 10, y + 27, bw - 20, 6, ratio, cfg.accent, a);

            var leftInfo = hp.toFixed(1) + " HP  ·  ARM " + lastTargetArmor;
            gfx.text(leftInfo, x + 10, y + 39, 5.0, theme.textDim(a));
            if (cfg.showCps) {
                gfx.textRight(combat.cps() + " CPS  ·  T:" + me.totems(), x + bw - 10, y + 39, 5.0, theme.textFaint(a));
            }
        });
    }
};`
    },
    {
      id: "armor-totem-guard",
      file: "armor-totem-guard.js",
      category: "PvP",
      title: "Контроль прочности брони и тотемов",
      desc: "Отслеживает все 4 слота брони через container.armorInfo() и остаток тотемов, предупреждает звуком и уникальным алертом при просадке прочности.",
      code: `var lowPieces = [];

var script = {
    name: "ArmorTotemGuard",
    description: "Мониторинг прочности брони и остатка тотемов в бою",
    author: "Axelotol",
    version: "3.0",
    category: "Player",

    settings: {
        minDurability: { type: "int", name: "Порог брони %", value: 25, min: 5, max: 60 },
        minTotems: { type: "int", name: "Минимум тотемов", value: 2, min: 1, max: 8 },
        soundAlert: { type: "boolean", name: "Звуковой сигнал", value: true }
    },

    onEnable: function () {
        tasks.everyTicks(10, function () {
            if (!me.present()) return;
            var armor = container.armorInfo();
            lowPieces = [];
            for (var i = 0; i < armor.length; i++) {
                var piece = armor[i];
                if (piece.empty || piece.maxDamage <= 0) continue;
                var pct = Math.round(piece.durability * 100);
                if (pct <= cfg.minDurability) {
                    lowPieces.push({ slot: piece.armorSlot.toUpperCase(), pct: pct });
                }
            }
            if (lowPieces.length > 0 && tasks.cooldown("armorWarn", 4500)) {
                var summary = lowPieces.map(function (p) { return p.slot + " " + p.pct + "%"; }).join(", ");
                alerts.warnUnique("armor:low", "Броня: " + summary, 3200);
                if (cfg.soundAlert) sound.ping();
            }
            var totems = me.totems();
            if (totems <= cfg.minTotems && tasks.cooldown("totemWarn", 5500)) {
                alerts.warnUnique("totem:low", "Осталось тотемов: " + totems, 3200);
                if (cfg.soundAlert) sound.ping();
            }
        });
    },

    onRender2d: function () {
        if (!me.present() || lowPieces.length === 0) return;
        var text = "LOW ARMOR: " + lowPieces.map(function (p) { return p.slot + " " + p.pct + "%"; }).join(" · ");
        var w = gfx.width(text, 5.4) + 22;
        var x = screen.centerX() - w * 0.5;
        var y = screen.height() - 68;
        gfx.card(x, y, w, 20, 6, 225);
        gfx.hairline(x, y, w, 20, 6, theme.bad(180));
        gfx.bold(text, x + 11, y + 6.5, 5.4, theme.bad(245));
    }
};`
    },
    {
      id: "tactical-esp-3d",
      file: "tactical-esp-3d.js",
      category: "3D ESP",
      title: "Тактический 3D ESP, обзорность и пёрлы",
      desc: "Рисует 3D-боксы врагов (отдельный цвет в прямой видимости и за стеной через worlds.canSeePoint), теги HP, кольцо удара и траекторию эндер-пёрла.",
      code: `var script = {
    name: "TacticalESP",
    description: "3D-подсветка врагов, видимости, кольца удара и траектории пёрла",
    author: "Axelotol",
    version: "3.0",
    category: "Render",

    settings: {
        range: { type: "slider", name: "Радиус ESP", value: 48.0, min: 12.0, max: 120.0 },
        showTags: { type: "boolean", name: "3D-теги HP", value: true },
        showRing: { type: "boolean", name: "Кольцо reach", value: true },
        pearlArc: { type: "boolean", name: "Траектория пёрла к цели", value: true },
        visibleCol: { type: "color", name: "В обзоре", value: "#FFFFFF" },
        hiddenCol: { type: "color", name: "За стеной", value: "#7A7A86" }
    },

    onRender3d: function () {
        if (!me.present()) return;
        var target = combat.target();
        var enemies = combat.enemies(cfg.range);
        for (var i = 0; i < enemies.length; i++) {
            var e = enemies[i];
            var eyes = entity.eyes(e);
            var seen = worlds.canSeePoint(eyes.x, eyes.y, eyes.z);
            var col = e === target ? color.hex("#FFFFFF") : (seen ? cfg.visibleCol : cfg.hiddenCol);
            r3d.entity(e, col, e === target ? 1.8 : 1.25, e === target);
            if (cfg.showTags) {
                var hp = (entity.health(e) + entity.absorption(e)).toFixed(1);
                r3d.tag(entity.name(e) + " " + hp + "HP " + Math.round(entity.dist(e)) + "m", e, 0.35, 0.9, col);
            }
        }
        var pearls = entity.ofType("ender_pearl", 64);
        for (var j = 0; j < pearls.length; j++) {
            var pp = entity.pos(pearls[j]);
            r3d.sphere(pp.x, pp.y, pp.z, 0.35, color.hex("#C7C7CF"));
        }
        if (cfg.pearlArc && target !== null && me.held().indexOf("ender_pearl") >= 0) {
            var shot = predict.pearlAt(target);
            if (shot !== null) {
                var eye = me.eyes();
                var arc = predict.projectile(eye.x, eye.y, eye.z, shot.vx, shot.vy, shot.vz, 0.03, 0.99, shot.ticks);
                r3d.path(arc, color.hex("#E8E8ED"), 1.6);
            }
        }
        if (cfg.showRing) {
            var p = me.pos();
            r3d.ring(p.x, p.y, p.z, combat.reach(), 0.04, color.opacity(cfg.visibleCol, 0.45));
        }
    }
};`
    },
    {
      id: "anarchy-hud",
      file: "anarchy-scoreboard-hud.js",
      category: "HUD",
      title: "Чистый Anarchy / PvP HUD из скорборда и боссбара",
      desc: "Читает строки серверного скорборда и активные боссбары через scoreboard API, объединяя их с TPS/Ping в аккуратном перетаскиваемом виджете.",
      code: `var cachedLines = [];
var cachedBars = [];
var cachedTitle = "";

var script = {
    name: "AnarchyHUD",
    description: "Компактный виджет данных скорборда, боссбаров и сети",
    author: "Axelotol",
    version: "3.0",
    category: "Render",

    settings: {
        maxLines: { type: "int", name: "Макс. строк", value: 7, min: 3, max: 14 },
        showBossbar: { type: "boolean", name: "Показывать боссбар", value: true },
        opacity: { type: "int", name: "Прозрачность", value: 226, min: 90, max: 255 }
    },

    onEnable: function () {
        tasks.everyTicks(5, function () {
            if (!me.present()) return;
            cachedTitle = scoreboard.title();
            var raw = scoreboard.lines();
            cachedLines = [];
            for (var i = 0; i < raw.length && cachedLines.length < cfg.maxLines; i++) {
                if (raw[i] && raw[i].length > 1) cachedLines.push(raw[i]);
            }
            cachedBars = scoreboard.bossBars();
        });

        hud.widget("AnarchyInfo", 16, 16, 188, 128, function (w, ctx, alpha) {
            var a = Math.min(alpha, cfg.opacity);
            var x = w.getX(), y = w.getY(), bw = w.getWidth();
            var barExtra = (cfg.showBossbar && cachedBars.length > 0) ? 26 : 0;
            var bh = 30 + Math.max(1, cachedLines.length) * 12 + barExtra;
            w.setHeight(bh);

            gfx.glass(x, y, bw, bh, 9, a);
            gfx.hairline(x, y, bw, bh, 9, theme.line(a));
            gfx.bold(cachedTitle || net.ip() || "SERVER", x + 10, y + 7.5, 5.6, theme.text(a));
            gfx.textRight(net.tps().toFixed(1) + " TPS · " + net.ping() + "ms", x + bw - 10, y + 8, 4.9, theme.textDim(a));
            gfx.divider(x + 8, y + 21, bw - 16, a);

            var cy = y + 26;
            if (cachedLines.length === 0) {
                gfx.text("Скорборд пуст · Онлайн: " + net.online(), x + 10, cy, 5.1, theme.textFaint(a));
            } else {
                for (var i = 0; i < cachedLines.length; i++) {
                    gfx.text(gfx.clip(cachedLines[i], bw - 20, 5.1), x + 10, cy, 5.1, theme.textDim(a));
                    cy += 12;
                }
            }
            if (cfg.showBossbar && cachedBars.length > 0) {
                var b = cachedBars[0];
                gfx.divider(x + 8, cy + 2, bw - 16, a);
                gfx.text(gfx.clip(b.name, bw - 20, 4.9), x + 10, cy + 6, 4.9, theme.text(a));
                gfx.meter(x + 10, cy + 17, bw - 20, 4, b.percent, color.themeAccent(a), a);
            }
        });
    }
};`
    },
    {
      id: "staff-vanish-radar",
      file: "staff-vanish-radar.js",
      category: "Утилиты",
      title: "Радар стаффа, VanishDetector и Discord Webhook",
      desc: "Сканирует Tab-лист с нормализацией декоративных шрифтов (alerts.normalizeFont), отслеживает модераторов в ванише, рисует HUD и может слать алерты в Discord.",
      code: `var detected = [];
var notifiedMap = {};

var script = {
    name: "StaffRadar",
    description: "Поиск модераторов в табе и ванише с опцией Discord-уведомлений",
    author: "Axelotol",
    version: "3.0",
    category: "Misc",

    settings: {
        keywords: { type: "text", name: "Префиксы (через ,)", value: "moder,admin,helper,curator,st.moder,мл.модер" },
        webhookUrl: { type: "text", name: "Discord Webhook", value: "" },
        soundPing: { type: "boolean", name: "Звук при появлении", value: true }
    },

    commands: {
        staffscan: {
            description: "Вывести найденный персонал в чат",
            run: function () {
                chats.header("StaffRadar (" + detected.length + ")");
                for (var i = 0; i < detected.length; i++) {
                    chats.row(detected[i].name, detected[i].tag);
                }
            }
        }
    },

    onEnable: function () {
        tasks.everyTicks(20, function () {
            if (!me.present()) return;
            var found = [];
            var seen = {};
            var keys = cfg.keywords.toLowerCase().split(",");
            var tabs = net.tabNames();
            for (var i = 0; i < tabs.length; i++) {
                var nick = tabs[i];
                var pref = alerts.normalizeFont(scoreboard.prefixOf(nick));
                var match = alerts.isStaff(nick);
                if (!match) {
                    for (var k = 0; k < keys.length; k++) {
                        var kw = keys[k].trim();
                        if (kw.length > 0 && pref.indexOf(kw) >= 0) { match = true; break; }
                    }
                }
                if (match && !seen[nick]) {
                    seen[nick] = true;
                    found.push({ name: nick, tag: pref || "STAFF", vanish: false });
                }
            }
            var vanished = alerts.vanishedStaff();
            for (var v = 0; v < vanished.length; v++) {
                var vn = vanished[v];
                if (!seen[vn]) {
                    seen[vn] = true;
                    found.push({ name: vn, tag: "VANISH", vanish: true });
                }
            }
            for (var j = 0; j < found.length; j++) {
                var item = found[j];
                if (!notifiedMap[item.name]) {
                    notifiedMap[item.name] = true;
                    alerts.warnUnique("staff:" + item.name, "Стафф: " + item.name + " [" + item.tag + "]", 4000);
                    if (cfg.soundPing) sound.ping();
                    if (cfg.webhookUrl && cfg.webhookUrl.indexOf("https://") === 0) {
                        net.webhook(cfg.webhookUrl, "[StaffRadar] " + item.name + " (" + item.tag + ") на " + net.ip());
                    }
                }
            }
            detected = found;
        });

        hud.widget("StaffRadar", 16, 160, 178, 44, function (w, ctx, alpha) {
            if (detected.length === 0) return;
            var x = w.getX(), y = w.getY(), bw = w.getWidth();
            var bh = 26 + detected.length * 13;
            w.setHeight(bh);
            gfx.card(x, y, bw, bh, 8, alpha);
            gfx.hairline(x, y, bw, bh, 8, theme.warn(Math.round(alpha * 0.7)));
            gfx.bold("STAFF ONLINE (" + detected.length + ")", x + 10, y + 7, 5.4, theme.warn(alpha));
            var cy = y + 22;
            for (var i = 0; i < detected.length; i++) {
                var s = detected[i];
                gfx.text(s.name, x + 10, cy, 5.2, theme.text(alpha));
                gfx.textRight(s.tag, x + bw - 10, cy, 4.8, s.vanish ? theme.bad(alpha) : theme.textDim(alpha));
                cy += 13;
            }
        });
    },

    onGameLeft: function () {
        detected = [];
        notifiedMap = {};
    }
};`
    },
    {
      id: "smart-waypoints",
      file: "smart-waypoints.js",
      category: "Команды",
      title: "Умные 3D-метки + Авто-точка смерти (.wp)",
      desc: "Работает напрямую с нативной базой ways клиента: команды .wp add/del/list/near, автосохранение места смерти на onDeath и 3D-лучи с дистанцией.",
      code: `var script = {
    name: "SmartWaypoints",
    description: "3D-маяки на базе WayRepository и авто-метка смерти",
    author: "Axelotol",
    version: "3.0",
    category: "Misc",

    settings: {
        autoDeath: { type: "boolean", name: "Метка при смерти", value: true },
        maxDist: { type: "slider", name: "Дальность маяков", value: 600.0, min: 50.0, max: 3000.0 },
        beamHeight: { type: "int", name: "Высота луча", value: 48, min: 8, max: 128 },
        beamColor: { type: "color", name: "Цвет маяка", value: "#D4D4DC" }
    },

    commands: {
        wp: {
            description: "Управление метками: .wp add|del|list|near [имя]",
            run: function (args) {
                var sub = args.length > 0 ? args[0].toLowerCase() : "list";
                if (sub === "add") {
                    var name = args.length > 1 ? args[1] : "Point-" + (ways.count() + 1);
                    if (ways.addHere(name)) chats.ok("Метка сохранена: " + name + " (" + alerts.expand("{xyz}") + ")");
                } else if (sub === "del" && args.length > 1) {
                    if (ways.remove(args[1])) chats.ok("Удалена метка: " + args[1]);
                    else chats.warn("Метка не найдена: " + args[1]);
                } else if (sub === "near") {
                    var n = ways.nearest();
                    if (n) chats.info("Ближайшая: " + n.name + " — " + Math.round(n.dist) + "m (" + n.x + " " + n.y + " " + n.z + ")");
                    else chats.warn("На этом сервере нет меток");
                } else {
                    var list = ways.forServer();
                    chats.header("Метки сервера (" + list.length + ")");
                    for (var i = 0; i < list.length; i++) {
                        var w = list[i];
                        chats.row(w.name, w.x + " " + w.y + " " + w.z + " (" + Math.round(w.dist) + "m)");
                    }
                }
            }
        }
    },

    onDeath: function () {
        if (!cfg.autoDeath || !me.present()) return;
        ways.addHere("Death");
        alerts.info("Сохранена точка смерти: " + alerts.expand("{xyz}"), 4000);
    },

    onRender3d: function () {
        if (!me.present()) return;
        var list = ways.forServer();
        for (var i = 0; i < list.length; i++) {
            var w = list[i];
            if (w.dist > cfg.maxDist) continue;
            var cx = w.x + 0.5, cy = w.y, cz = w.z + 0.5;
            r3d.beam(cx, cy, cz, cfg.beamHeight, color.opacity(cfg.beamColor, 0.55));
            r3d.ring(cx, cy, cz, 0.9, 0.08, cfg.beamColor);
            r3d.label(w.name + " [" + Math.round(w.dist) + "m]", cx, cy + 2.4, cz, 1.0, color.hex("#FFFFFF"));
        }
    }
};`
    },
    {
      id: "chest-loot-helper",
      file: "chest-loot-helper.js",
      category: "Утилиты",
      title: "Инспектор сундуков / аукциона и быстрый лут",
      desc: "Использует onHandledScreen + container API: ищет в открытом сундуке или аукционе предметы по словам, лору и чарам, выводит сводку и забирает их по хоткею.",
      code: `var matchedSlots = [];

var script = {
    name: "ChestLootHelper",
    description: "Поиск ценного лута в сундуках и аукционе + быстрый забор",
    author: "Axelotol",
    version: "3.0",
    category: "Misc",

    settings: {
        filterWords: { type: "text", name: "Искать (через ,)", value: "totem,netherite,elytra,enchanted_golden_apple,shulker" },
        minProt: { type: "int", name: "Мин. Защита", value: 4, min: 1, max: 5 },
        lootKey: { type: "text", name: "Клавиша забора", value: "R" }
    },

    onEnable: function () {
        macros.bind(cfg.lootKey || "R", function () {
            if (!container.open() || matchedSlots.length === 0) return;
            var taken = 0;
            for (var i = 0; i < matchedSlots.length; i++) {
                var slotIdx = matchedSlots[i].slot;
                tasks.inTicks(i + 1, (function (s) {
                    return function () { if (container.open()) container.quickMove(s); };
                })(slotIdx));
                taken++;
            }
            chats.ok("Забираю предметов: " + taken);
        });
    },

    onHandledScreen: function (e) {
        if (!container.open()) return;
        var items = container.containerItems();
        var words = cfg.filterWords.toLowerCase().split(",");
        var hits = [];
        for (var i = 0; i < items.length; i++) {
            var it = items[i];
            var ok = false;
            var hay = (it.id + " " + it.name + " " + it.lore.join(" ")).toLowerCase();
            for (var w = 0; w < words.length; w++) {
                var kw = words[w].trim();
                if (kw.length > 0 && hay.indexOf(kw) >= 0) { ok = true; break; }
            }
            if (!ok && it.enchanted && it.enchants) {
                var keys = Object.keys(it.enchants);
                for (var k = 0; k < keys.length; k++) {
                    if (keys[k].indexOf("protection") >= 0 && it.enchants[keys[k]] >= cfg.minProt) { ok = true; break; }
                }
            }
            if (ok) hits.push(it);
        }
        matchedSlots = hits;
        if (hits.length === 0) return;

        var px = e.getX() + e.getBackgroundWidth() + 8;
        var py = e.getY();
        var pw = 172;
        var show = Math.min(8, hits.length);
        var ph = 28 + show * 13;
        gfx.card(px, py, pw, ph, 8, 232);
        gfx.hairline(px, py, pw, ph, 8, theme.line(230));
        gfx.bold("ЦЕННЫЙ ЛУТ (" + hits.length + ")", px + 8, py + 7, 5.2, theme.text(245));
        gfx.textRight("[" + cfg.lootKey + "]", px + pw - 8, py + 7.5, 4.9, theme.good(240));
        for (var j = 0; j < show; j++) {
            var h = hits[j];
            gfx.text(gfx.clip("#" + h.slot + " " + h.name + " x" + h.count, pw - 16, 4.9),
                px + 8, py + 22 + j * 13, 4.9, theme.textDim(240));
        }
    }
};`
    },
    {
      id: "pvp-session-tracker",
      file: "pvp-session-tracker.js",
      category: "PvP",
      title: "Трекер PvP-сессии, K/D, стрик и Auto-GG",
      desc: "Считает удары, киллы, смерти и серию убийств, сохраняет общую статистику в storage, даёт команду .stats и опционально пишет GG в чат с кулдауном.",
      code: `var lastVictim = null;
var lastHitAt = 0;
var sessionKills = 0;
var sessionDeaths = 0;
var streak = 0;
var hits = 0;

var script = {
    name: "PvPSessionStats",
    description: "Статистика PvP-сессии, K/D, стрик и Auto-GG",
    author: "Axelotol",
    version: "3.0",
    category: "Combat",

    settings: {
        autoGg: { type: "boolean", name: "Auto-GG при килле", value: false },
        ggText: { type: "text", name: "Текст GG", value: "gg" },
        showHud: { type: "boolean", name: "Виджет на HUD", value: true }
    },

    commands: {
        stats: {
            description: "Показать статистику PvP",
            run: function () {
                var tk = storage.getInt("totalKills", 0);
                var td = storage.getInt("totalDeaths", 0);
                var kd = td > 0 ? (tk / td).toFixed(2) : tk.toFixed(2);
                chats.header("PvP Статистика");
                chats.row("Сессия K / D", sessionKills + " / " + sessionDeaths + " (стрик " + streak + ")");
                chats.row("Всего K / D", tk + " / " + td + " (K/D " + kd + ")");
                chats.row("Ударов за сессию", hits);
            }
        }
    },

    onEnable: function () {
        tasks.everyTicks(4, function () {
            if (!lastVictim) return;
            if (util.now() - lastHitAt > 12000) { lastVictim = null; return; }
            if (!entity.alive(lastVictim) || entity.health(lastVictim) <= 0) {
                var name = entity.name(lastVictim);
                lastVictim = null;
                sessionKills++;
                streak++;
                storage.inc("totalKills", 1);
                storage.save();
                alerts.kill(name);
                if (cfg.autoGg && cfg.ggText && tasks.cooldown("autogg", 5000)) {
                    chats.say(cfg.ggText);
                }
            }
        });

        hud.widget("PvPStats", 16, 224, 166, 46, function (w, ctx, alpha) {
            if (!cfg.showHud) return;
            var x = w.getX(), y = w.getY(), bw = w.getWidth(), bh = w.getHeight();
            var kd = sessionDeaths > 0 ? (sessionKills / sessionDeaths).toFixed(2) : sessionKills.toFixed(2);
            gfx.glass(x, y, bw, bh, 8, alpha);
            gfx.hairline(x, y, bw, bh, 8, theme.line(alpha));
            gfx.bold("PVP SESSION", x + 10, y + 7, 5.2, theme.text(alpha));
            gfx.textRight("STR " + streak, x + bw - 10, y + 7.5, 5.0, streak > 0 ? theme.good(alpha) : theme.textFaint(alpha));
            gfx.text("K/D " + sessionKills + "/" + sessionDeaths + " (" + kd + ")", x + 10, y + 21, 5.2, theme.textDim(alpha));
            gfx.text("Hits " + hits + "  ·  " + combat.cps() + " CPS", x + 10, y + 33, 4.9, theme.textFaint(alpha));
        });
    },

    onAttack: function (e) {
        var t = combat.target() || combat.crosshair();
        if (t && entity.isPlayer(t) && !combat.isFriend(t)) {
            lastVictim = t;
            lastHitAt = util.now();
            hits++;
        }
    },

    onDeath: function () {
        sessionDeaths++;
        streak = 0;
        storage.inc("totalDeaths", 1);
        storage.save();
    }
};`
    },
    {
      id: "combat-tweaks",
      file: "combat-tweaks.js",
      category: "PvP",
      title: "Твикер взмаха, рук, хотбара и NoPush",
      desc: "Использует низкоуровневые события onSwingDuration, onHandOffset, onPush и onHotbarScroll для тонкой кастомизации рук и анти-отталкивания.",
      code: `var script = {
    name: "CombatTweaks",
    description: "Кастомная скорость взмаха, масштаб рук, NoPush и блок скролла в бою",
    author: "Axelotol",
    version: "3.0",
    category: "Combat",
    maxErrors: 0,

    settings: {
        customSwing: { type: "boolean", name: "Свой взмах", value: true },
        swingSpeed: { type: "slider", name: "Длительность взмаха", value: 11.0, min: 4.0, max: 24.0 },
        handScale: { type: "slider", name: "Масштаб предмета", value: 0.85, min: 0.4, max: 1.4 },
        noPushPlayers: { type: "boolean", name: "NoPush игроки", value: true },
        noPushWater: { type: "boolean", name: "NoPush вода", value: true },
        lockScrollPvp: { type: "boolean", name: "Блок колёсика в бою", value: false }
    },

    onSwingDuration: function (e) {
        if (!cfg.customSwing) return;
        e.setAnimation(cfg.swingSpeed);
        e.cancel();
    },

    onHandOffset: function (e) {
        if (cfg.handScale !== 1.0) {
            e.setScale(cfg.handScale);
        }
    },

    onPush: function (e) {
        var kind = String(e.getType());
        if (cfg.noPushPlayers && kind === "COLLISION") e.cancel();
        if (cfg.noPushWater && kind === "WATER") e.cancel();
    },

    onHotbarScroll: function (e) {
        if (cfg.lockScrollPvp && combat.inCombat()) {
            e.cancel();
        }
    }
};`
    },
    {
      id: "stream-protect",
      file: "stream-protect.js",
      category: "Утилиты",
      title: "Stream Protect — подмена ника, IP и слов (onText)",
      desc: "Перехватывает любой рендерящийся текст через событие onText: мгновенно скрывает ваш ник, адрес сервера и секретные слова во всём чате, Tab и скорборде.",
      code: `var activeShield = true;

var script = {
    name: "StreamProtect",
    description: "Скрытие ника, IP и приватных слов на стриме/записи",
    author: "Axelotol",
    version: "3.0",
    category: "Misc",
    maxErrors: 0,

    settings: {
        fakeNick: { type: "text", name: "Фейк-ник", value: "AxelotolUser" },
        hideServer: { type: "boolean", name: "Скрывать IP сервера", value: true },
        extraWords: { type: "text", name: "Слова для скрытия (,)", value: "" },
        toggleKey: { type: "text", name: "Хоткей режима", value: "F8" }
    },

    onEnable: function () {
        macros.bind(cfg.toggleKey || "F8", function () {
            activeShield = !activeShield;
            alerts.info("StreamProtect: " + (activeShield ? "ВКЛ" : "ВЫКЛ"), 2000);
        });
    },

    onText: function (e) {
        if (!activeShield) return;
        var nick = me.present() ? me.name() : client.username();
        if (nick && nick.length > 0) {
            e.replaceText(nick, cfg.fakeNick || "Player");
        }
        if (cfg.hideServer) {
            var ip = net.ip();
            if (ip && ip.length > 2 && ip !== "singleplayer") {
                e.replaceText(ip, "hidden.server");
            }
        }
        if (cfg.extraWords && cfg.extraWords.length > 0) {
            var parts = cfg.extraWords.split(",");
            for (var i = 0; i < parts.length; i++) {
                var w = parts[i].trim();
                if (w.length > 1) e.replaceText(w, "***");
            }
        }
    },

    onRender2d: function () {
        if (!activeShield) return;
        var label = "STREAM SAFE";
        var w = gfx.width(label, 4.8) + 14;
        gfx.chip(screen.width() - w - 10, 10, w, 16, 5, 200, 0.2);
        gfx.bold(label, screen.width() - w - 3, 14.5, 4.8, theme.textDim(235));
    }
};`
    },
    {
      id: "fall-safety-predict",
      file: "fall-safety-predict.js",
      category: "Движение",
      title: "Физический предикт падения и авто-сейв слот",
      desc: "Использует движок PlayerSimulation (predict.path и predict.willFall): рисует 3D-линию будущей траектории падения, предупреждает заранее и готовит ведро воды.",
      code: `var dangerPath = [];
var dangerActive = false;

var script = {
    name: "FallSafetyPredict",
    description: "Предсказание опасного падения по PlayerSimulation + авто-выбор воды",
    author: "Axelotol",
    version: "3.0",
    category: "Movement",

    settings: {
        lookahead: { type: "int", name: "Тиков вперёд", value: 24, min: 8, max: 60 },
        minFall: { type: "slider", name: "Опасная высота", value: 4.5, min: 3.0, max: 20.0 },
        autoWaterSlot: { type: "boolean", name: "Готовить ведро воды", value: true },
        drawArc: { type: "boolean", name: "3D-траектория падения", value: true }
    },

    onTick: function () {
        if (!me.present() || me.gliding() || me.inWater()) {
            dangerActive = false;
            dangerPath = [];
            return;
        }
        dangerActive = predict.willFall(cfg.lookahead, cfg.minFall);
        if (!dangerActive) {
            dangerPath = [];
            return;
        }
        if (cfg.drawArc) {
            dangerPath = predict.path(cfg.lookahead);
        }
        if (tasks.cooldown("fallAlert", 1800)) {
            alerts.warnUnique("fall:danger", "Опасное падение!", 1600);
            sound.ping();
        }
        if (cfg.autoWaterSlot && !me.onGround() && me.fallDistance() > 2.2) {
            var water = inv.findHotbar("water_bucket");
            if (water < 0) water = inv.findHotbar("wind_charge");
            if (water >= 0 && inv.selected() !== water) {
                inv.select(water);
            }
        }
    },

    onRender3d: function () {
        if (!dangerActive || !cfg.drawArc || dangerPath.length < 2) return;
        var col = color.hex("#F87171");
        r3d.path(dangerPath, col, 2.0);
        var end = dangerPath[dangerPath.length - 1];
        r3d.circle(end.x, end.y + 0.05, end.z, 0.7, 24, col);
    }
};`
    },
    {
      id: "reactive-glsl-hud",
      file: "reactive-glsl-vignette.js",
      category: "Шейдеры",
      title: "Реактивный GLSL-шейдер боя и низкого HP",
      desc: "Полноэкранный GPU-шейдер на базе shader.compile, который плавно пульсирует по краям экрана при низком здоровье, получении удара и в активном бою.",
      code: `var FRAG = [
    "#version 330 core",
    "in vec2 vUv;",
    "out vec4 fragColor;",
    "uniform float uTime;",
    "uniform float uDanger;",
    "uniform float uHit;",
    "void main() {",
    "    vec2 d = vUv - vec2(0.5);",
    "    float dist = length(d) * 1.414;",
    "    float edge = smoothstep(0.42, 1.05, dist);",
    "    float pulse = 0.78 + 0.22 * sin(uTime * 6.5);",
    "    float strength = clamp(uDanger * pulse * 0.42 + uHit * 0.36, 0.0, 0.65) * edge;",
    "    vec3 col = mix(vec3(0.78, 0.78, 0.84), vec3(0.95, 0.22, 0.26), clamp(uDanger + uHit, 0.0, 1.0));",
    "    fragColor = vec4(col, strength);",
    "}"
].join("\\n");

var prog = null;

var script = {
    name: "ReactiveVignette",
    description: "Реактивная GLSL-виньетка при уроне и низком HP",
    author: "Axelotol",
    version: "3.0",
    category: "Render",

    settings: {
        hpThreshold: { type: "slider", name: "Порог HP", value: 10.0, min: 4.0, max: 18.0 },
        intensity: { type: "slider", name: "Интенсивность", value: 1.0, min: 0.2, max: 1.8 }
    },

    onEnable: function () {
        prog = shader.compile(FRAG, "");
    },

    onRender2d: function () {
        if (!me.present() || !prog || !prog.ok()) return;
        var rawDanger = math.clamp((cfg.hpThreshold - me.totalHealth()) / cfg.hpThreshold, 0, 1);
        var danger = anim.to("vigDanger", rawDanger * cfg.intensity, 10);
        var hit = anim.to("vigHit", me.hurtTime() > 0 ? cfg.intensity : 0, 16);
        if (danger < 0.01 && hit < 0.01) return;
        shader.uniform(prog, "uDanger", danger);
        shader.uniform(prog, "uHit", hit);
        shader.fullscreen(prog);
    }
};`
    },
    {
      id: "chat-guard-advanced",
      file: "smart-chat-guard.js",
      category: "Утилиты",
      title: "Умный фильтр чата, анти-спам и триггеры",
      desc: "Блокирует спам и дубликаты в чате, подсвечивает упоминания вашего ника звуком и алертом, и сохраняет счётчик в storage.",
      code: `var hidden = 0;
var lastMsg = "";
var lastAt = 0;

var script = {
    name: "SmartChatGuard",
    description: "Фильтрация спама, анти-дубли и пинг при упоминании ника",
    author: "Axelotol",
    version: "3.0",
    category: "Misc",

    settings: {
        words: { type: "text", name: "Слова фильтра (,)", value: "продам,куплю,казино,реклама,раздача" },
        antiDup: { type: "boolean", name: "Скрывать дубликаты", value: true },
        pingMention: { type: "boolean", name: "Звук на мой ник", value: true }
    },

    commands: {
        chatstats: function () {
            chats.info("SmartChatGuard скрыл сообщений: " + hidden);
        }
    },

    onEnable: function () {
        hidden = storage.getInt("hidden", 0);
    },

    onChatReceive: function (e) {
        var raw = util.strip(String(e.getMessage())).trim();
        var lower = raw.toLowerCase();
        var now = util.now();

        if (cfg.antiDup && lower.length > 6 && lower === lastMsg && now - lastAt < 8000) {
            e.cancel();
            hidden = storage.inc("hidden", 1);
            return;
        }
        lastMsg = lower;
        lastAt = now;

        var words = cfg.words.split(",");
        for (var i = 0; i < words.length; i++) {
            var w = words[i].trim().toLowerCase();
            if (w.length > 0 && lower.indexOf(w) >= 0) {
                e.cancel();
                hidden = storage.inc("hidden", 1);
                return;
            }
        }

        if (cfg.pingMention && me.present()) {
            var my = me.name().toLowerCase();
            if (my.length > 1 && lower.indexOf(my) >= 0 && lower.indexOf("<" + my + ">") < 0) {
                sound.ping();
                alerts.info("Упоминание: " + raw.substring(0, Math.min(48, raw.length)), 3000);
            }
        }
    }
};`
    },
    {
      id: "auto-server-preset",
      file: "auto-server-preset.js",
      category: "Утилиты",
      title: "Авто-профиль, скрипты и бинды под сервер",
      desc: "При входе на сервер автоматически загружает нужный профиль настроек через config.loadProfile(), включает выбранные скрипты через engine и пишет сводку.",
      code: `var appliedServer = "";

var script = {
    name: "AutoServerPreset",
    description: "Автоматическая настройка профиля и скриптов под сервер",
    author: "Axelotol",
    version: "3.0",
    category: "Misc",
    autoEnable: true,

    settings: {
        serverMask: { type: "text", name: "Маска сервера", value: "funtime" },
        profileName: { type: "text", name: "Профиль конфига", value: "pvp" },
        enableScripts: { type: "text", name: "Включить скрипты (,)", value: "CombatTargetHUD,StaffRadar" },
        delayTicks: { type: "int", name: "Задержка (тиков)", value: 25, min: 5, max: 100 }
    },

    onWorldLoad: function () {
        var ip = net.ip().toLowerCase();
        var mask = cfg.serverMask.trim().toLowerCase();
        if (!mask || ip.indexOf(mask) < 0 || appliedServer === ip) return;
        appliedServer = ip;
        tasks.inTicks(cfg.delayTicks, function () {
            if (cfg.profileName && config.loadProfile(cfg.profileName)) {
                alerts.ok("Профиль " + cfg.profileName + " применён", 2600);
            }
            if (cfg.enableScripts) {
                var list = cfg.enableScripts.split(",");
                for (var i = 0; i < list.length; i++) {
                    var name = list[i].trim();
                    if (name.length > 0 && engine.isLoaded(name)) {
                        engine.enableScript(name);
                    }
                }
            }
            chats.info("Сервер " + net.ip() + " готов · Онлайн: " + net.online());
        });
    },

    onGameLeft: function () {
        appliedServer = "";
    }
};`
    }
  ],

  cliCommands: [
    { cmd: ".script list", desc: "Показывает список всех загруженных и выключенных скриптов, статус и ошибки." },
    { cmd: ".script reload [имя]", desc: "Перезагружает все скрипты или один конкретный файл, сохраняя состояние ВКЛ/ВЫКЛ." },
    { cmd: ".script toggle <имя>", desc: "Включает или выключает модуль скрипта прямо из чата." },
    { cmd: ".script eval <код>", desc: "Выполняет произвольное JS-выражение в реальном времени со всеми API (me, combat, ways, container, predict, scoreboard, engine...)." },
    { cmd: ".script profile", desc: "Показывает среднее и пиковое время выполнения самых тяжёлых скриптов (avg / peak ms)." },
    { cmd: ".script commands", desc: "Выводит список всех кастомных чат-команд, зарегистрированных скриптами." },
    { cmd: ".script new <имя> [preset]", desc: "Создаёт скрипт по шаблону (basic, hud, esp3d, pvp, command, shader) в Axelotol/scripts/." },
    { cmd: ".script clearlog", desc: "Очищает консоль скриптов и журнал ошибок." },
    { cmd: ".script info <имя>", desc: "Показывает метаданные, автора, версию, время компиляции, настройки и события." },
    { cmd: ".script errors <имя>", desc: "Печатает последние ошибки компиляции или рантайма скрипта." },
    { cmd: ".script enable <файл>", desc: "Перемещает скрипт из disabled/ обратно в scripts/ и загружает его." },
    { cmd: ".script disable <файл>", desc: "Переносит скрипт в disabled/ и выгружает его." },
    { cmd: ".script events", desc: "Выводит список всех 44 игровых событий и их колбэков." },
    { cmd: ".script docs", desc: "Открывает этот веб-сайт документации прямо в браузере." },
    { cmd: ".script examples / open", desc: "Открывает папку с готовыми примерами или корень Axelotol/scripts/." }
  ],

  faq: [
    {
      q: "Почему лучше использовать me.* и worlds.* вместо прямых обращений к player.*?",
      a: "Объекты player и world ссылаются на нативные классы Minecraft, чьи Java-методы в релизной сборке могут отличаться по маппингам. Обёртки me.*, worlds.*, container.*, scoreboard.*, predict.* гарантированно работают в любом билде и не бросят NullPointerException даже в главном меню."
    },
    {
      q: "Сбросится ли мой скрипт (выключится ли он), когда я сохраню файл в редакторе?",
      a: "Нет. Hot Reload отслеживает изменения в Axelotol/scripts/ и scripts/lib/, точечно перекомпилирует изменённый файл и автоматически восстанавливает состояние ВКЛ/ВЫКЛ. Для автозапуска при старте клиента можно добавить autoEnable: true в манифест script."
    },
    {
      q: "Как работают общие библиотеки через require() и доступ к Java-классам?",
      a: "Положите общий модуль в Axelotol/scripts/lib/helpers.js с module.exports = { ... } и подключите через require('helpers'). Для прямого доступа к любым классам Java/Minecraft/Axelotol без ограничений используйте Java.type('полное.имя.Класса') и Java.from(коллекция)."
    },
    {
      q: "Что происходит, если в скрипте возникла ошибка во время игры?",
      a: "Движок перехватывает исключение, подсвечивает точную строку ошибки в редакторе и пишет лог в .script errors <имя>. По умолчанию автоотключение срабатывает после 25 ошибок рантайма, но вы можете задать свой лимит или отключить его полностью через maxErrors: 0 в манифесте script."
    },
    {
      q: "Утекут ли HUD-виджеты, команды, тик-задачи или GLSL-шейдеры при перезагрузке?",
      a: "Нет. При выключении и выгрузке скрипта движок автоматически останавливает таймеры и tasks, снимает бинды macros, удаляет виджеты HUD, очищает подписки bus и кастомные команды, а также освобождает GPU-программы шейдеров."
    },
    {
      q: "Как получить автодополнение в VS Code?",
      a: "Клиент автоматически поддерживает актуальный файл Axelotol/scripts/axelotol.d.ts. Просто откройте папку Axelotol/scripts в VS Code — TypeScript Language Server сам подхватит типы для всех 46 API, 44 событий, Java.type, console, cfg и манифеста script."
    }
  ]
};
