# axelotol — Community Open Source (Minecraft 1.21.11)

Открытые исходники клиента **axelotol** (версия `4.5.7`) на базе **Fabric** для **Minecraft 1.21.11**.
Проект очищен от систем защиты, обфускации, серверной авторизации, API-ключей, парти-системы и нейросетевой ротации.

---

## Основные технологии и архитектура

### 1. Движок рендера — VulkanMod (форк `VulkanMod-axelotol`)
В отличие от стандартного OpenGL-рендера Minecraft (или Sodium/Iris), клиент работает на базе кастомного форка **VulkanMod** ([libs/VulkanMod-axelotol.jar](libs/VulkanMod-axelotol.jar)):
- **Графический API:** Vulkan (`org.lwjgl:lwjgl-vulkan`, `lwjgl-shaderc`, `lwjgl-spvc`, `lwjgl-vma`).
- **Собственный рендер-пайплайн:** кольцевые буферы (`UboRing`, `VertexRing`), кастомные 2D/3D пайплайны (`Arc2D`, `ArcOutline2D`, `AtmospherePipeline`), предзагрузка и компиляция SPIR-V шейдеров (`VulkanShaders`, `ShaderPreload`).
- **Интеграция через Mixin:** `SwapChainMixin`, `VulkanPassMixin`, `VulkanPipelineStateMixin`, `VulkanRenderRegionMixin` для перехвата проходов рендера и оптимизации (`Optimizer`).
- **Несовместимость:** из-за использования VulkanMod клиент несовместим с `sodium`, `iris` и `nvidium` (указано в `breaks` в `fabric.mod.json`).

### 2. Скрипт-система (Rhino JavaScript)
Клиент включает встроенный движок скриптов на базе **Mozilla Rhino 1.7.15** (`org.mozilla:rhino`):
- Выполнение пользовательских JS-скриптов в реальном времени (`ScriptManager`, `ScriptEngine`, `ScriptModule`).
- Поддержка событий, рендера 2D/3D/HUD, работы с пакетами, инвентарём, ротациями, контейнерами и командами (`.script`).
- Встроенная документация и TypeScript-декларации (`ScriptDts`, `assets/axelotol/script_docs/`).

### 3. Основные модули и возможности
- **Combat:** KillAura, TriggerBot, AutoCrystal, AutoTotem, WebAura, MaceTarget, Backtrack, Criticals, Velocity, AimBot, HitBox и др.
- **Movement:** Speed, Strafe, TargetStrafe, Fly, Jesus, Spider, NoWeb, GuiMove, WindHelper, WindJump, WindPearl и др.
- **Player & Misc:** AutoBrewing, AutoPotion, ChestStealer, ElytraHelper, FreeCam, FreeLook, AutoTpAccept, NameProtect, ServerHelper, ContainerButtons, Simple Voice Chat интеграция и др.
- **Render & Cosmetics:** ClickGui, HUD-редактор, Esp, BlockESP, TargetESP, Skeleton, ViewModel, Trails, Particles, Capes / Accessories / Pets и др.

---

## Требования для сборки и запуска

- **JDK 21** (рекомендуется Eclipse Adoptium / Temurin 21)
- **Minecraft:** `1.21.11`
- **Fabric Loader:** `0.18.4`
- **Fabric API:** `0.141.2+1.21.11`
- **Yarn Mappings:** `1.21.11+build.4`
- **Операционная система:** Windows / Linux / macOS (с поддержкой Vulkan на GPU)

---

## Сборка и запуск

### Клонирование репозитория
```bash
# Open a terminal in the project directory
```

### Сборка JAR-файла
На Windows:
```cmd
gradlew.bat build --no-daemon
```
На Linux / macOS:
```bash
./gradlew build --no-daemon
```
Готовый JAR-файл появится в директории `build/libs/`.

### Проверка компиляции (без упаковки)
```cmd
gradlew.bat compileJava --console=plain --no-daemon
```

### Запуск клиента из среды разработки
```cmd
gradlew.bat runClient --no-daemon
```
Для запуска второго тестового клиента (использует отдельную директорию `run2`):
```cmd
gradlew.bat runClient2 --no-daemon
```

---

## Структура проекта

```text
├── build.gradle              # Конфигурация Gradle / Fabric Loom
├── dev-runtime.gradle        # Изоляция dev-рантайма при запуске клиента
├── gradle.properties         # Версии Minecraft, Fabric Loader, Yarn, зависимостей
├── libs/
│   └── VulkanMod-axelotol.jar  # Встраиваемый форк VulkanMod
└── src/main/
    ├── java/axelotol/
    │   ├── AxelotolClient.java # Точка входа Fabric ClientModInitializer
    │   ├── core/             # Инициализация менеджеров (Core, AccessLevel)
    │   ├── cmd/              # Система чат-команд (.help, .config, .script и др.)
    │   ├── events/           # Шина событий (EventManager)
    │   ├── live/             # Клиентский чат/сокет-утилиты
    │   ├── mixin/            # Mixin-инъекции в Minecraft и VulkanMod
    │   ├── modules/          # Модули и Rhino JS скрипт-система
    │   ├── screens/          # ClickGUI, HUD-элементы и меню
    │   └── util/             # Рендер-пайплайн, конфиги, инвентарь, утилиты
    └── resources/
        ├── fabric.mod.json   # Манифест мода
        ├── mixins.json       # Конфигурация Mixin
        ├── accesswidener     # Access Widener для Minecraft
        └── assets/axelotol/    # Шейдеры, шрифты, текстуры, модели, документация скриптов
```

---

## Лицензия
Проект распространяется с открытым исходным кодом в соответствии с `fabric.mod.json` (`LGPL-3.0`).
