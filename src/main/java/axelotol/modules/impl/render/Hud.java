package axelotol.modules.impl.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.setting.Setting;
import axelotol.modules.module.setting.implement.*;
import axelotol.util.Instance;
import axelotol.util.theme.ThemePresets;

import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@FunctionRegister(name = "Hud", category = ModuleCategory.RENDER, description = "Отображает элементы интерфейса клиента", enabledByDefault = true)
public class Hud extends ModuleStructure {
    public static Hud getInstance() {
        return Instance.get(Hud.class);
    }

    public MultiSelectSetting interfaceSettings = new MultiSelectSetting("Элементы", "Настройка элементов интерфейса")
            .value("Watermark",
                    "Coords",
                    "HotKeys",
                    "Hotbar",
                    "Notifications",
                    "Potions",
                    "CoolDowns",
                    "Staff",
                    "FriendOnline",
                    "TargetHud",
                    "Inventory",
                    "MediaPlayer",
                    "StatusBar",
                    "OffHand",
                    "ArmorHud",
                    "Зачарования",
                    "Keystrokes",
                    "Party",
                    "Compass",
                    "Session")
            .selected("Watermark",
                    "Hotbar",
                    "Coords",
                    "HotKeys",
                    "Notifications",
                    "Potions",
                    "CoolDowns",
                    "Staff",
                    "FriendOnline",
                    "TargetHud",
                    "MediaPlayer",
                    "StatusBar",
                    "OffHand",
                    "ArmorHud",
                    "Зачарования",
                    "Keystrokes",
                    "Party");

    public SelectSetting preset = new SelectSetting("Тема", "Готовый стиль GUI и HUD")
            .value(ThemePresets.names())
            .selected(ThemePresets.MICA)
            .visible(() -> false)
            .onChange(() -> {
                axelotol.util.theme.Palette.refresh();
                axelotol.util.config.impl.theme.ThemeConfig config = axelotol.util.config.impl.theme.ThemeConfig.getInstance();
                if (config != null) config.markDirty();
            });
    public BooleanSetting panelBlur = new BooleanSetting("Размытие панелей", "Размытие фона под панелями. Выключи для прироста FPS")
            .setValue(true);
    public ColorSetting accent = new ColorSetting("Акцент", "Основной цвет интерфейса")
            .value(0xFF91B9EC).visible(this::isCustomPreset);
    public ColorSetting accentSoft = new ColorSetting("Акцент 2", "Дополнительный цвет интерфейса")
            .value(0xFFB7CDF0).visible(this::isCustomPreset);
    public ColorSetting surface = new ColorSetting("Фон", "Основной фон интерфейса")
            .value(0xFF1C232D).visible(this::isCustomPreset);
    public ColorSetting surfaceVariant = new ColorSetting("Фон 2", "Вторичный фон интерфейса")
            .value(0xFF293440).visible(this::isCustomPreset);
    public ColorSetting outline = new ColorSetting("Контур", "Цвет контуров")
            .value(0xFF6B7B90).visible(this::isCustomPreset);
    public ColorSetting textPrimary = new ColorSetting("Текст", "Основной цвет текста")
            .value(0xFFF2F5FA).visible(this::isCustomPreset);
    public ColorSetting textMuted = new ColorSetting("Текст 2", "Приглушённый цвет текста")
            .value(0xFFB2BECE).visible(this::isCustomPreset);

    public BooleanSetting holyTntAlert = new BooleanSetting("Динамит Б", "Расстояние и время до взрыва Динамита Б")
            .setValue(true);
    public GroupSetting holyWorldGroup = new GroupSetting("HolyWorld", "Элементы для HolyWorld")
            .setValue(true)
            .settings(holyTntAlert);

    public BooleanSetting wmShowBps = new BooleanSetting("Watermark · Скорость", "Показывать скорость (BPS) в ватермарке")
            .setValue(true).visible(() -> false);
    public BooleanSetting wmShowFps = new BooleanSetting("Watermark · FPS", "Показывать FPS в ватермарке")
            .setValue(true).visible(() -> false);
    public BooleanSetting wmShowTime = new BooleanSetting("Watermark · Время", "Показывать часы в ватермарке")
            .setValue(true).visible(() -> false);
    public BooleanSetting wmShowPing = new BooleanSetting("Watermark · Пинг", "Показывать пинг в ватермарке")
            .setValue(false).visible(() -> false);
    public BooleanSetting showTps = new BooleanSetting("Watermark · TPS", "Показывать TPS в ватермарке")
            .setValue(true).visible(() -> false);
    public BooleanSetting wmShowName = new BooleanSetting("Watermark · Название", "Показывать имя клиента")
            .setValue(true).visible(() -> false);

    public BooleanSetting coordsNether = new BooleanSetting("Coords · Пересчёт", "Строка с координатами другого измерения")
            .setValue(true).visible(() -> false);
    public BooleanSetting coordsFacing = new BooleanSetting("Coords · Направление", "Сторона света и угол взгляда")
            .setValue(true).visible(() -> false);
    public BooleanSetting coordsBiome = new BooleanSetting("Coords · Биом", "Название биома под игроком")
            .setValue(false).visible(() -> false);

    public BooleanSetting thShowOnHover = new BooleanSetting("TargetHud · При наводке", "Отображать цель при наведении прицела")
            .setValue(false).visible(() -> false);
    public BooleanSetting th3dMode = new BooleanSetting("TargetHud · 3d ( тест )", "Отображать TargetHUD в 3D пространстве над целью")
            .setValue(false).visible(() -> false);

    public BooleanSetting netAlerts = new BooleanSetting("StatusBar · Интернет", "Оповещения о потере соединения")
            .setValue(true).visible(() -> false);
    public BooleanSetting effectAlerts = new BooleanSetting("StatusBar · Эффекты", "Оповещения о слёте PvP-эффектов")
            .setValue(true).visible(() -> false);
    public BooleanSetting armorAlerts = new BooleanSetting("StatusBar · Броня", "Оповещения об износе брони")
            .setValue(true).visible(() -> false);
    public BooleanSetting statusSoundAlerts = new BooleanSetting("StatusBar · Звук", "Звук при появлении оповещения")
            .setValue(true).visible(() -> false);
    public BooleanSetting statusDiscord = new BooleanSetting("StatusBar · Discord", "Сообщения из уведомлений Discord в Windows")
            .setValue(true).visible(() -> false);
    public BooleanSetting statusTelegram = new BooleanSetting("StatusBar · Telegram", "Сообщения из уведомлений Telegram в Windows")
            .setValue(true).visible(() -> false);
    public BooleanSetting statusMessageText = new BooleanSetting("StatusBar · Текст сообщений", "Показывать короткий фрагмент сообщения")
            .setValue(true).visible(() -> false);

    public BooleanSetting mediaShowProgress = new BooleanSetting("MediaPlayer · Полоса времени", "Показывать полосу прогресса трека")
            .setValue(true).visible(() -> false);
    public BooleanSetting mediaShowVolume = new BooleanSetting("MediaPlayer · Громкость", "Ползунки громкости при наведении на плеер")
            .setValue(true).visible(() -> false);

    public BooleanSetting offhandShowIcon = new BooleanSetting("OffHand · Иконка", "Отображение иконки предмета")
            .setValue(true).visible(() -> false);
    public BooleanSetting offhandShowCount = new BooleanSetting("OffHand · Количество", "Отображение количества / прочности")
            .setValue(true).visible(() -> false);
    public BooleanSetting offhandShowEmpty = new BooleanSetting("OffHand · Пустая рука", "Отображать пустую руку вне чата")
            .setValue(true).visible(() -> false);

    public SelectSetting armorLayout = new SelectSetting("ArmorHud · Расположение", "Ориентация слотов брони")
            .value("Горизонтально", "Вертикально")
            .visible(() -> false);
    public BooleanSetting armorGlow = new BooleanSetting("ArmorHud · Свечение", "Светящаяся обводка слотов брони")
            .setValue(true).visible(() -> false);
    public BooleanSetting armorPercent = new BooleanSetting("ArmorHud · Проценты", "Прочность в процентах под слотом")
            .setValue(true).visible(() -> false);
    public BooleanSetting armorShowEmpty = new BooleanSetting("ArmorHud · Пустые слоты", "Показывать незаполненные слоты")
            .setValue(true).visible(() -> false);
    public BooleanSetting armorPoints = new BooleanSetting("ArmorHud · Очки брони", "Показывать суммарную защиту")
            .setValue(true).visible(() -> false);

    public BooleanSetting hotbarName = new BooleanSetting("Hotbar · Название", "Название выбранного предмета")
            .setValue(true).visible(() -> false);
    public BooleanSetting hotbarKeys = new BooleanSetting("Hotbar · Клавиши", "Подписи клавиш слотов")
            .setValue(false).visible(() -> false);
    public BooleanSetting keysShowSpace = new BooleanSetting("Keystrokes · Пробел", "Показывать пробел")
            .setValue(true).visible(() -> false);
    public BooleanSetting keysShowSneak = new BooleanSetting("Keystrokes · Shift и Ctrl", "Показывать приседание и спринт")
            .setValue(false).visible(() -> false);

    public BooleanSetting friendDistance = new BooleanSetting("Friends · Дистанция", "Расстояние до друга в списке")
            .setValue(true).visible(() -> false);
    public BooleanSetting sessionGraph = new BooleanSetting("Session · График", "История скорости движения в текущей сессии")
            .setValue(true).visible(() -> false);

    public SelectSetting autoSwapAlert = new SelectSetting("Свап AutoSwap", "Тип оповещения о смене предметов в AutoSwap")
            .value("Вкл", "Выкл")
            .selected("Вкл")
            .visible(() -> false);
    public SelectSetting elytraHelperAlert = new SelectSetting("Свап ElytraHelper", "Тип оповещения о смене предметов в ElytraHelper")
            .value("Вкл", "Выкл")
            .selected("Вкл")
            .visible(() -> false);
    public SelectSetting clickPearlAlert = new SelectSetting("Свап ClickPearl", "Тип оповещения о смене предметов в ClickPearl")
            .value("Вкл", "Выкл")
            .selected("Вкл")
            .visible(() -> false);
    public SelectSetting auraAlert = new SelectSetting("Свап Aura", "Тип оповещения о смене предметов в Aura")
            .value("Вкл", "Выкл")
            .selected("Вкл")
            .visible(() -> false);
    public SelectSetting autoTotemAlert = new SelectSetting("Свап AutoTotem", "Тип оповещения о смене предметов в AutoTotem")
            .value("Вкл", "Выкл")
            .selected("Вкл")
            .visible(() -> false);

    List<Setting> options;
    List<Object> defaults;

    public Hud() {
        super();
        settings(interfaceSettings, preset, panelBlur, accent, accentSoft, surface, surfaceVariant, outline, textPrimary, textMuted, holyWorldGroup);
        options = List.of(wmShowBps, wmShowFps, wmShowTime, wmShowPing, showTps, wmShowName,
                coordsNether, coordsFacing, coordsBiome,
                thShowOnHover, th3dMode, netAlerts, effectAlerts, armorAlerts, statusSoundAlerts,
                statusDiscord, statusTelegram, statusMessageText,
                mediaShowProgress, mediaShowVolume, offhandShowIcon, offhandShowCount, offhandShowEmpty,
                armorLayout, armorGlow, armorPercent, armorShowEmpty, armorPoints,
                keysShowSpace, keysShowSneak, hotbarName, hotbarKeys, friendDistance, sessionGraph,
                autoSwapAlert, elytraHelperAlert, clickPearlAlert, auraAlert, autoTotemAlert);
        settings(options.toArray(Setting[]::new));
        defaults = options.stream().map(Hud::value).toList();
    }

    private static Object value(Setting setting) {
        return setting instanceof BooleanSetting toggle ? (Object) toggle.isValue() : ((SelectSetting) setting).getSelected();
    }

    public void resetOptions() {
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i) instanceof BooleanSetting toggle) toggle.setValue((Boolean) defaults.get(i));
            else ((SelectSetting) options.get(i)).setSelected((String) defaults.get(i));
        }
    }

    public boolean isCustomPreset() {
        return ThemePresets.isCustom(preset.getSelected());
    }

    public ThemePresets.Preset activePreset() {
        return isCustomPreset() ? null : ThemePresets.get(preset.getSelected());
    }

}
