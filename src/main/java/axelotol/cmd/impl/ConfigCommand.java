package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandCategory;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.arguments.AnyStringArgument;
import axelotol.util.config.ConfigSystem;
import axelotol.util.config.impl.bind.GuiConfig;
import axelotol.util.config.impl.drag.DragConfig;
import axelotol.util.config.module.ModulesConfig;
import axelotol.util.config.profile.ProfileManager;
import axelotol.util.config.storage.AxelotolPaths;
import axelotol.util.config.storage.StorageLog;
import axelotol.util.config.unit.ConfigRegistry;
import axelotol.util.config.unit.ConfigUnit;
import axelotol.util.config.unit.JsonConfigUnit;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

@CommandRegister(
        name = "config",
        description = "Конфигурация и профили настроек",
        aliases = {"cfg", "profile", "profiles", "preset", "dir"},
        category = CommandCategory.CONFIG,
        usage = {
                "config",
                "config list",
                "config save [имя]",
                "config load <имя>",
                "config delete <имя>",
                "config rename <имя> <новое>",
                "config copy <имя> <новое>",
                "config info <имя>",
                "config reload",
                "config reset [all|modules|hud|gui|theme|cosmetics]",
                "config units",
                "config log",
                "config verbose <on|off>",
                "config dir"
        },
        examples = {
                "config save pvp",
                "config load pvp",
                "config reset",
                "config copy pvp pvp-backup"
        }
)
public final class ConfigCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            String input = ctx.getInput();
            if (input != null && (input.equalsIgnoreCase("dir") || input.startsWith("dir "))) {
                openDirectory();
                return SINGLE_SUCCESS;
            }
            showStatus();
            return SINGLE_SUCCESS;
        });

        builder.then(literal("status").executes(ctx -> {
            showStatus();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("list").executes(ctx -> {
            showList();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("save")
                .executes(ctx -> {
                    saveCurrent();
                    return SINGLE_SUCCESS;
                })
                .then(argument("name", AnyStringArgument.create())
                        .suggests(this::suggestProfiles)
                        .executes(ctx -> {
                            saveNamed(ProfileManager.normalize(str(ctx, "name")));
                            return SINGLE_SUCCESS;
                        })));

        builder.then(literal("load").then(argument("name", AnyStringArgument.create())
                .suggests(this::suggestProfiles)
                .executes(ctx -> {
                    load(ProfileManager.normalize(str(ctx, "name")));
                    return SINGLE_SUCCESS;
                })));

        builder.then(literal("delete").then(argument("name", AnyStringArgument.create())
                .suggests(this::suggestProfiles)
                .executes(ctx -> {
                    String name = ProfileManager.normalize(str(ctx, "name"));
                    if (ProfileManager.delete(name)) {
                        ok("Профиль " + Chat.V + name + Chat.G + " удалён");
                    } else {
                        err("Профиль " + Chat.V + name + Chat.E + " не найден");
                    }
                    return SINGLE_SUCCESS;
                })));

        builder.then(literal("rename").then(argument("name", AnyStringArgument.create())
                .suggests(this::suggestProfiles)
                .then(argument("target", AnyStringArgument.create()).executes(ctx -> {
                    String from = ProfileManager.normalize(str(ctx, "name"));
                    String to = ProfileManager.normalize(str(ctx, "target"));
                    if (ProfileManager.rename(from, to)) {
                        ok("Профиль " + Chat.V + from + Chat.G + " → " + Chat.V + to);
                    } else {
                        err("Переименование не удалось — проверь имена");
                    }
                    return SINGLE_SUCCESS;
                }))));

        builder.then(literal("copy").then(argument("name", AnyStringArgument.create())
                .suggests(this::suggestProfiles)
                .then(argument("target", AnyStringArgument.create()).executes(ctx -> {
                    String from = ProfileManager.normalize(str(ctx, "name"));
                    String to = ProfileManager.normalize(str(ctx, "target"));
                    if (ProfileManager.copy(from, to)) {
                        ok("Копия профиля: " + Chat.V + to);
                    } else {
                        err("Копирование не удалось — проверь имена");
                    }
                    return SINGLE_SUCCESS;
                }))));

        builder.then(literal("info").then(argument("name", AnyStringArgument.create())
                .suggests(this::suggestProfiles)
                .executes(ctx -> {
                    showInfo(ProfileManager.normalize(str(ctx, "name")));
                    return SINGLE_SUCCESS;
                })));

        builder.then(literal("reload").executes(ctx -> {
            ConfigSystem system = ConfigSystem.getInstance();
            if (system == null) {
                err("Система конфигурации не готова");
                return SINGLE_SUCCESS;
            }
            system.reload();
            ok("Настройки перечитаны с диска");
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("reset")
                .executes(ctx -> {
                    resetFull();
                    return SINGLE_SUCCESS;
                })
                .then(literal("all").executes(ctx -> {
                    resetFull();
                    return SINGLE_SUCCESS;
                }))
                .then(literal("modules").executes(ctx -> {
                    resetModules();
                    return SINGLE_SUCCESS;
                }))
                .then(literal("hud").executes(ctx -> {
                    resetHud();
                    return SINGLE_SUCCESS;
                }))
                .then(literal("gui").executes(ctx -> {
                    resetGui();
                    return SINGLE_SUCCESS;
                }))
                .then(literal("theme").executes(ctx -> {
                    resetTheme();
                    return SINGLE_SUCCESS;
                }))
                .then(literal("cosmetics").executes(ctx -> {
                    resetCosmetics();
                    return SINGLE_SUCCESS;
                })));

        builder.then(literal("units").executes(ctx -> {
            showUnits();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("verbose")
                .then(literal("on").executes(ctx -> setVerbose(true)))
                .then(literal("off").executes(ctx -> setVerbose(false))));

        builder.then(literal("log").executes(ctx -> {
            showLog();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("dir").executes(ctx -> {
            openDirectory();
            return SINGLE_SUCCESS;
        }));
    }

    private void showStatus() {
        ConfigSystem system = ConfigSystem.getInstance();
        String active = ProfileManager.active();
        String prefix = Chat.prefixString();

        Chat.header("Настройки");
        Chat.row("Профиль", active.isEmpty() ? "не выбран" : active);
        Chat.row("Профилей", String.valueOf(ProfileManager.list().size()));
        Chat.row("Блоков", String.valueOf(ConfigRegistry.units().size()));
        if (system != null) {
            Chat.row("Автосохранение", system.getAutoSaver().isRunning() ? "включено" : "выключено");
            if (system.getAutoSaver().isDirty()) {
                Chat.row("Ожидает записи", "да");
            }
        }
        int problems = StorageLog.problems().size();
        if (problems > 0) {
            Chat.row("Проблем хранилища", String.valueOf(problems));
            Chat.hint("Показать: " + prefix + "config log");
        }
        Chat.hint("Профили: " + prefix + "config list");
    }

    private void showList() {
        List<ProfileManager.ProfileInfo> profiles = ProfileManager.list();
        String prefix = Chat.prefixString();
        if (profiles.isEmpty()) {
            warn("Профилей нет");
            Chat.hint("Создать: " + prefix + "config save <имя>");
            return;
        }

        String active = ProfileManager.active();
        Chat.header("Профили", profiles.size());
        for (ProfileManager.ProfileInfo profile : profiles) {
            boolean current = profile.name().equalsIgnoreCase(active);
            send(
                    Chat.muted(current ? " > " : " - "),
                    Chat.run(profile.name(), prefix + "config load " + profile.name(), "Применить"),
                    Chat.muted("  " + formatSize(profile.size())),
                    Chat.muted("  " + profile.units() + " бл."),
                    Chat.muted("  "),
                    Chat.suggest("[инфо]", prefix + "config info " + profile.name(), "Подробности")
            );
        }
        Chat.hint("Сохранить текущее: " + prefix + "config save <имя>");
    }

    private void saveCurrent() {
        int saved = ConfigRegistry.saveAll();
        String active = ProfileManager.active();
        if (!active.isEmpty() && ProfileManager.save(active)) {
            ok("Сохранено на диск и в профиль " + Chat.V + active);
            return;
        }
        if (saved > 0) {
            ok("Сохранено блоков: " + Chat.V + saved);
            Chat.hint("Отдельный профиль: " + Chat.prefixString() + "config save <имя>");
        } else {
            warn("Нечего сохранять");
        }
    }

    private void saveNamed(String name) {
        boolean existed = ProfileManager.exists(name);
        ConfigRegistry.saveAll();
        if (!ProfileManager.save(name)) {
            err("Не удалось сохранить профиль " + Chat.V + name);
            return;
        }
        if (existed) {
            warn("Профиль " + Chat.V + name + Chat.W + " перезаписан");
        } else {
            ok("Профиль " + Chat.V + name + Chat.G + " создан");
        }
    }

    private void load(String name) {
        if (!ProfileManager.exists(name)) {
            err("Профиль " + Chat.V + name + Chat.E + " не найден");
            Chat.hint("Список: " + Chat.prefixString() + "config list");
            return;
        }
        if (ProfileManager.load(name)) {
            ok("Профиль " + Chat.V + name + Chat.G + " применён");
        } else {
            err("Профиль не применён — смотри " + Chat.prefixString() + "config log");
        }
    }

    private void showInfo(String name) {
        if (!ProfileManager.exists(name)) {
            err("Профиль " + Chat.V + name + Chat.E + " не найден");
            return;
        }
        ProfileManager.ProfileInfo info = ProfileManager.info(name);
        Chat.header("Профиль " + info.name());
        Chat.row("Блоков", String.valueOf(info.units()));
        Chat.row("Размер", formatSize(info.size()));
        Chat.row("Сохранён", formatTime(info.savedAt()));
        Chat.row("Файл", AxelotolPaths.describe(AxelotolPaths.profile(info.name())));
    }

    private void showUnits() {
        List<ConfigUnit> units = ConfigRegistry.units();
        Chat.header("Блоки настроек", units.size());
        for (ConfigUnit unit : units) {
            boolean dirty = unit instanceof JsonConfigUnit json && json.isDirty();
            boolean exists = Files.isRegularFile(unit.file());
            send(
                    Chat.muted(" - "),
                    Chat.accent(unit.id()),
                    Chat.muted(" — "),
                    Chat.text(unit.title()),
                    Chat.muted("  ["),
                    exists ? Chat.okT("файл") : Chat.warnT("нет файла"),
                    Chat.muted(dirty ? " / " : ""),
                    dirty ? Chat.warnT("не сохранён") : Chat.muted(""),
                    Chat.muted("]")
            );
        }
    }

    private int setVerbose(boolean value) {
        axelotol.util.config.impl.client.ClientConfig.getInstance().setVerboseStorage(value);
        axelotol.util.config.impl.client.ClientConfig.getInstance().save();
        StorageLog.setVerbose(value);
        ok("Подробный журнал хранилища: " + Chat.V + (value ? "включён" : "выключен"));
        return SINGLE_SUCCESS;
    }

    private void showLog() {
        List<StorageLog.Entry> problems = StorageLog.problems();
        if (problems.isEmpty()) {
            ok("Журнал чист — ошибок хранилища нет");
            Chat.hint("Ошибки скриптов: " + Chat.prefixString() + "script log");
            return;
        }
        Chat.header("Проблемы хранилища", problems.size());
        int shown = 0;
        for (int i = problems.size() - 1; i >= 0 && shown < 12; i--, shown++) {
            StorageLog.Entry entry = problems.get(i);
            send(
                    Chat.muted(" - "),
                    entry.level() == StorageLog.Level.ERROR ? Chat.errT("ошибка") : Chat.warnT("внимание"),
                    Chat.muted(": "),
                    Chat.text(entry.message())
            );
        }
    }

    private void openDirectory() {
        Path directory = ProfileManager.directory();
        if (AxelotolPaths.open(directory)) {
            ok("Папка профилей открыта");
        } else {
            err("Не удалось открыть папку");
            Chat.row("Путь", directory.toString());
        }
    }

    private void resetFull() {
        ConfigSystem system = ConfigSystem.getInstance();
        if (system == null) {
            err("Система конфигурации не готова");
            return;
        }
        system.reset();
        ok("Все настройки клиента сброшены по умолчанию");
        Chat.hint("Модули, бинды, HUD и параметры возвращены к исходным");
    }

    private void resetModules() {
        ModulesConfig.getInstance().reset();
        ModulesConfig.getInstance().save();
        ok("Модули, бинды и параметры сброшены по умолчанию");
    }

    private void resetHud() {
        DragConfig.getInstance().reset();
        DragConfig.getInstance().save();
        ok("Расположение элементов HUD сброшено по умолчанию");
    }

    private void resetGui() {
        GuiConfig.getInstance().reset();
        GuiConfig.getInstance().save();
        ok("Состояние ClickGUI и избранное сброшены");
    }

    private void resetTheme() {
        axelotol.util.config.impl.theme.ThemeConfig.getInstance().reset();
        axelotol.util.config.impl.theme.ThemeConfig.getInstance().save();
        ok("Тема интерфейса сброшена по умолчанию");
    }

    private void resetCosmetics() {
        axelotol.util.config.impl.cosmetics.CosmeticsConfig.getInstance().reset();
        axelotol.util.config.impl.cosmetics.CosmeticsConfig.getInstance().save();
        ok("Аксессуары и плащи сброшены по умолчанию");
    }

    private CompletableFuture<Suggestions> suggestProfiles(CommandContext<CommandSource> ctx, SuggestionsBuilder sb) {
        return CommandSource.suggestMatching(ProfileManager.names(), sb);
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " Б";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1f КБ", bytes / 1024.0);
        }
        return String.format(Locale.ROOT, "%.1f МБ", bytes / (1024.0 * 1024.0));
    }

    private static String formatTime(long millis) {
        if (millis <= 0) {
            return "-";
        }
        return java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                .withZone(java.time.ZoneId.systemDefault())
                .format(java.time.Instant.ofEpochMilli(millis));
    }
}
