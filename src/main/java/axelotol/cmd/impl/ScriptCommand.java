package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.command.CommandSource;
import axelotol.AxelotolClient;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandCategory;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.arguments.AnyStringArgument;
import axelotol.modules.module.ModuleRepository;
import axelotol.modules.module.ScriptManager;
import axelotol.modules.module.ScriptModule;
import axelotol.modules.module.script.ScriptCommandRegistry;
import axelotol.modules.module.script.ScriptDocs;
import axelotol.modules.module.script.ScriptEvent;
import axelotol.modules.module.script.ScriptProfiler;
import axelotol.util.config.storage.AxelotolPaths;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

@CommandRegister(
        name = "script",
        description = "JS-скрипты клиента",
        aliases = {"scripts", "js"},
        category = CommandCategory.SCRIPT,
        usage = {
                "script list",
                "script reload [имя]",
                "script toggle <имя>",
                "script eval <код>",
                "script profile",
                "script commands",
                "script info <имя>",
                "script errors <имя>",
                "script enable <файл>",
                "script disable <файл>",
                "script new <имя>",
                "script events",
                "script docs",
                "script examples",
                "script open"
        },
        examples = {
                "script new myhud",
                "script toggle hello",
                "script eval me.health() + ' HP'",
                "script reload KillCounter",
                "script docs"
        }
)
public final class ScriptCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            showList();
            return SINGLE_SUCCESS;
        });

        builder.then(literal("list").executes(ctx -> {
            showList();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("reload")
                .executes(ctx -> {
                    ModuleRepository repository = repository();
                    if (repository == null) {
                        err("Репозиторий модулей недоступен");
                        return SINGLE_SUCCESS;
                    }
                    int before = ScriptManager.getInstance().getScripts().size();
                    ScriptManager.getInstance().reloadScripts(repository);
                    List<ScriptModule> scripts = ScriptManager.getInstance().getScripts();
                    long broken = scripts.stream().filter(script -> script.getCompileError() != null).count();
                    ok("Скрипты перезагружены " + Chat.M + "(" + Chat.V + before + Chat.M + " -> " + Chat.V + scripts.size() + Chat.M + ")");
                    if (broken > 0) {
                        warn("С ошибками: " + Chat.V + broken + Chat.W + " — " + Chat.prefixString() + "script list");
                    }
                    return SINGLE_SUCCESS;
                })
                .then(argument("name", AnyStringArgument.create())
                        .suggests(this::suggestScripts)
                        .executes(ctx -> {
                            ModuleRepository repository = repository();
                            if (repository == null) {
                                err("Репозиторий модулей недоступен");
                                return SINGLE_SUCCESS;
                            }
                            String name = str(ctx, "name");
                            if (ScriptManager.getInstance().reloadScript(repository, name)) {
                                ScriptModule mod = ScriptManager.getInstance().find(name);
                                if (mod != null && mod.getCompileError() != null) {
                                    err("Ошибка в " + Chat.V + mod.getName() + Chat.E + ": " + mod.getCompileError());
                                } else {
                                    ok("Скрипт " + Chat.V + name + Chat.G + " перезагружен");
                                }
                            } else {
                                err("Скрипт " + Chat.V + name + Chat.E + " не найден");
                            }
                            return SINGLE_SUCCESS;
                        })));

        builder.then(literal("toggle").then(argument("name", AnyStringArgument.create())
                .suggests(this::suggestScripts)
                .executes(ctx -> {
                    String name = str(ctx, "name");
                    ScriptModule script = ScriptManager.getInstance().find(name);
                    if (script == null) {
                        err("Скрипт " + Chat.V + name + Chat.E + " не найден");
                        return SINGLE_SUCCESS;
                    }
                    if (!script.isScriptEnabled()) {
                        err("Файл скрипта отключён: " + Chat.prefixString() + "script enable " + script.getFileName());
                        return SINGLE_SUCCESS;
                    }
                    script.switchState();
                    ok("Скрипт " + Chat.V + script.getName() + Chat.G + (script.isState() ? " включён" : " выключен"));
                    return SINGLE_SUCCESS;
                })));

        builder.then(literal("eval").then(argument("code", AnyStringArgument.create()).executes(ctx -> {
            String code = str(ctx, "code");
            try {
                String out = ScriptManager.getInstance().evalExpression(code);
                ok(Chat.M + "=> " + Chat.V + out);
            } catch (Exception exception) {
                err("eval: " + exception.getMessage());
            }
            return SINGLE_SUCCESS;
        })));

        builder.then(literal("profile").executes(ctx -> {
            List<ScriptProfiler.Sample> samples = ScriptProfiler.snapshot();
            if (samples.isEmpty()) {
                ok("Нет данных профилировщика — активные скрипты ещё не выполнялись");
                return SINGLE_SUCCESS;
            }
            Chat.header("Профилировщик скриптов", samples.size());
            int shown = 0;
            for (ScriptProfiler.Sample sample : samples) {
                if (shown++ >= 12) break;
                send(
                        Chat.muted(" - "),
                        Chat.accent(sample.name),
                        Chat.muted("  avg "),
                        Chat.value(String.format(Locale.ROOT, "%.3f ms", sample.avgMs)),
                        Chat.muted(" / peak "),
                        Chat.value(String.format(Locale.ROOT, "%.3f ms", sample.peakMs)),
                        Chat.muted(" (" + sample.calls + ")")
                );
            }
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("commands").executes(ctx -> {
            List<ScriptCommandRegistry.Entry> entries = ScriptCommandRegistry.all();
            if (entries.isEmpty()) {
                warn("Скрипты не зарегистрировали ни одной команды");
                return SINGLE_SUCCESS;
            }
            String prefix = Chat.prefixString();
            Chat.header("Команды скриптов", entries.size());
            for (ScriptCommandRegistry.Entry entry : entries) {
                send(
                        Chat.muted(" - "),
                        Chat.accent(prefix + entry.name()),
                        Chat.muted(" [" + entry.owner().getName() + "]"),
                        entry.description().isEmpty() ? Chat.muted("") : Chat.muted(" — "),
                        Chat.text(entry.description())
                );
            }
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("info").then(argument("name", AnyStringArgument.create())
                .suggests(this::suggestScripts)
                .executes(ctx -> {
                    showInfo(str(ctx, "name"));
                    return SINGLE_SUCCESS;
                })));

        builder.then(literal("errors").then(argument("name", AnyStringArgument.create())
                .suggests(this::suggestScripts)
                .executes(ctx -> {
                    showErrors(str(ctx, "name"));
                    return SINGLE_SUCCESS;
                })));

        builder.then(literal("enable").then(argument("file", AnyStringArgument.create())
                .suggests((ctx, sb) -> CommandSource.suggestMatching(ScriptManager.getInstance().disabledFiles(), sb))
                .executes(ctx -> {
                    String file = str(ctx, "file");
                    if (ScriptManager.getInstance().enableFile(file)) {
                        ok("Скрипт " + Chat.V + file + Chat.G + " включён");
                        reloadQuiet();
                    } else {
                        err("Файл " + Chat.V + file + Chat.E + " не найден в disabled/");
                    }
                    return SINGLE_SUCCESS;
                })));

        builder.then(literal("disable").then(argument("file", AnyStringArgument.create())
                .suggests((ctx, sb) -> CommandSource.suggestMatching(ScriptManager.getInstance().enabledFiles(), sb))
                .executes(ctx -> {
                    String file = str(ctx, "file");
                    if (ScriptManager.getInstance().disableFile(file)) {
                        ok("Скрипт " + Chat.V + file + Chat.G + " выключен");
                        reloadQuiet();
                    } else {
                        err("Файл " + Chat.V + file + Chat.E + " не найден");
                    }
                    return SINGLE_SUCCESS;
                })));

        builder.then(literal("new").then(argument("name", AnyStringArgument.create())
                .executes(ctx -> createNew(str(ctx, "name"), "basic"))
                .then(argument("preset", AnyStringArgument.create())
                        .suggests((ctx, sb) -> CommandSource.suggestMatching(List.of("basic", "hud", "esp3d", "pvp", "command", "shader"), sb))
                        .executes(ctx -> createNew(str(ctx, "name"), str(ctx, "preset"))))));

        builder.then(literal("clearlog").executes(ctx -> {
            axelotol.modules.module.script.ScriptConsole.clear();
            axelotol.modules.module.script.ScriptLog.clear();
            ok("Консоль и журнал скриптов очищены");
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("events").executes(ctx -> {
            showEvents();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("docs").executes(ctx -> {
            ScriptDocs.ensure();
            return open(ScriptDocs.entryFile());
        }));

        builder.then(literal("examples").executes(ctx -> {
            ScriptDocs.ensure();
            return open(AxelotolPaths.scriptExamples());
        }));

        builder.then(literal("log").executes(ctx -> {
            List<axelotol.modules.module.script.ScriptLog.Entry> problems =
                    axelotol.modules.module.script.ScriptLog.problems();
            if (problems.isEmpty()) {
                ok("Журнал скриптов чист");
                return SINGLE_SUCCESS;
            }
            Chat.header("Проблемы скриптов", problems.size());
            int shown = 0;
            for (int i = problems.size() - 1; i >= 0 && shown < 12; i--, shown++) {
                axelotol.modules.module.script.ScriptLog.Entry entry = problems.get(i);
                send(
                        Chat.muted(" - "),
                        entry.level() == axelotol.modules.module.script.ScriptLog.Level.ERROR
                                ? Chat.errT("ошибка") : Chat.warnT("внимание"),
                        Chat.muted(": "),
                        Chat.text(entry.message())
                );
            }
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("open").executes(ctx -> open(AxelotolPaths.scripts())));
        builder.then(literal("dir").executes(ctx -> open(AxelotolPaths.scripts())));
    }

    private int createNew(String name, String preset) {
        Path created = ScriptManager.getInstance().createFromTemplate(name, preset);
        if (created == null) {
            err("Не удалось создать — файл уже существует или нет доступа");
            return SINGLE_SUCCESS;
        }
        ok("Создан " + Chat.V + AxelotolPaths.describe(created) + Chat.M + " (" + preset + ")");
        Chat.hint("Правь файл — клиент перезагрузит его автоматически");
        reloadQuiet();
        return SINGLE_SUCCESS;
    }

    private void showList() {
        List<ScriptModule> scripts = ScriptManager.getInstance().getScripts();
        if (scripts.isEmpty()) {
            warn("Скриптов нет");
            Chat.hint("Создать: " + Chat.prefixString() + "script new <имя>");
            Chat.hint("Документация: " + Chat.prefixString() + "script docs");
            return;
        }
        String prefix = Chat.prefixString();
        Chat.header("Скрипты", scripts.size());
        for (ScriptModule script : scripts) {
            boolean broken = script.getCompileError() != null;
            send(
                    Chat.muted(" - "),
                    broken ? Chat.errT(script.getName()) : Chat.accent(script.getName()),
                    Chat.muted("  "),
                    script.isScriptEnabled() ? Chat.okT("файл активен") : Chat.muted("выключен"),
                    Chat.muted("  "),
                    script.isState() ? Chat.okT("работает") : Chat.muted("стоп"),
                    Chat.muted("  "),
                    Chat.value(script.handlerCount() + " событ."),
                    Chat.muted("  "),
                    Chat.suggest("[инфо]", prefix + "script info " + script.getName(), "Подробности")
            );
            if (broken) {
                send(Chat.errT("   ошибка: "), Chat.text(script.getCompileError()));
            }
        }
        Chat.hint("Документация: " + prefix + "script docs | Перезагрузить: " + prefix + "script reload");
    }

    private void showInfo(String name) {
        ScriptModule script = ScriptManager.getInstance().find(name);
        if (script == null) {
            err("Скрипт " + Chat.V + name + Chat.E + " не найден");
            Chat.hint("Список: " + Chat.prefixString() + "script list");
            return;
        }
        Chat.header("Скрипт " + script.getName());
        Chat.row("Файл", script.getFileName());
        Chat.row("Описание", script.getDescription());
        if (!script.getAuthor().isEmpty()) Chat.row("Автор", script.getAuthor());
        if (!script.getVersion().isEmpty()) Chat.row("Версия", script.getVersion());
        Chat.row("Категория", String.valueOf(script.getCategory()));
        Chat.row("Файл активен", script.isScriptEnabled() ? "да" : "нет");
        Chat.row("Модуль включён", script.isState() ? "да" : "нет");
        Chat.row("Компиляция", String.format(Locale.ROOT, "%.2f ms", script.getLoadTimeMs()));
        Chat.row("Настроек", String.valueOf(script.settings().size()));
        Chat.row("Обработчиков", String.valueOf(script.handlerCount()));
        List<String> events = script.boundEvents();
        Chat.row("События", events.isEmpty() ? "нет" : String.join(", ", events));
        Chat.row("Хранилище", AxelotolPaths.describe(script.storage().file()));
        if (script.getCompileError() != null) {
            send(Chat.errT(" ошибка: "), Chat.text(script.getCompileError()));
            Chat.hint("Подробнее: " + Chat.prefixString() + "script errors " + script.getName());
        } else {
            Chat.bullet(Chat.G + "Скрипт скомпилирован без ошибок");
        }
    }

    private void showErrors(String name) {
        ScriptModule script = ScriptManager.getInstance().find(name);
        if (script == null) {
            err("Скрипт " + Chat.V + name + Chat.E + " не найден");
            return;
        }
        List<String> errors = new ArrayList<>(script.getErrors());
        if (errors.isEmpty()) {
            ok("У скрипта " + Chat.V + script.getName() + Chat.G + " ошибок нет");
            return;
        }
        Chat.header("Ошибки " + script.getName(), errors.size());
        for (int i = errors.size() - 1; i >= 0 && i >= errors.size() - 10; i--) {
            send(Chat.muted(" - "), Chat.errT(errors.get(i)));
        }
    }

    private void showEvents() {
        Chat.header("События скриптов", ScriptEvent.values().length);
        for (ScriptEvent event : ScriptEvent.values()) {
            send(
                    Chat.muted(" - "),
                    Chat.accent(event.key()),
                    Chat.muted(" / "),
                    Chat.value(event.callbackName()),
                    Chat.muted(" — "),
                    Chat.text(event.description())
            );
        }
        Chat.hint("Веб-документация: " + Chat.prefixString() + "script docs");
    }

    private int open(Path target) {
        if (AxelotolPaths.open(target)) {
            ok("Открыто: " + Chat.V + AxelotolPaths.describe(target));
        } else {
            err("Не удалось открыть: " + Chat.M + AxelotolPaths.describe(target));
            Chat.row("Путь", target.toString());
        }
        return SINGLE_SUCCESS;
    }

    private void reloadQuiet() {
        ModuleRepository repository = repository();
        if (repository != null) {
            ScriptManager.getInstance().reloadScripts(repository);
        }
    }

    private CompletableFuture<Suggestions> suggestScripts(CommandContext<CommandSource> ctx, SuggestionsBuilder sb) {
        List<String> names = new ArrayList<>();
        for (ScriptModule script : ScriptManager.getInstance().getScripts()) {
            names.add(script.getName());
        }
        return CommandSource.suggestMatching(names, sb);
    }

    private static ModuleRepository repository() {
        AxelotolClient client = AxelotolClient.getInstance();
        if (client == null || client.getCore() == null) {
            return null;
        }
        return client.getCore().getModuleRepository();
    }
}
