package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandCategory;
import axelotol.cmd.CommandManager;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.Placeholders;
import axelotol.cmd.arguments.AnyStringArgument;

import java.util.List;
import java.util.Map;

@CommandRegister(
        name = "help",
        description = "Справка по командам",
        aliases = {"?", "commands"},
        category = CommandCategory.UTIL,
        usage = {
                "help",
                "help <команда>",
                "help placeholders",
                "help all"
        },
        examples = {
                "help config",
                "help script"
        }
)
public final class HelpCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            showOverview();
            return SINGLE_SUCCESS;
        });

        builder.then(literal("all").executes(ctx -> {
            showAll();
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("placeholders").executes(ctx -> {
            showPlaceholders();
            return SINGLE_SUCCESS;
        }));

        builder.then(argument("command", AnyStringArgument.create())
                .suggests((ctx, sb) -> CommandSource.suggestMatching(
                        CommandManager.getInstance().getCommands().stream().map(Command::getName).toList(), sb))
                .executes(ctx -> {
                    showCommand(str(ctx, "command"));
                    return SINGLE_SUCCESS;
                }));
    }

    private void showOverview() {
        CommandManager manager = CommandManager.getInstance();
        String prefix = manager.getPrefix();
        Map<CommandCategory, List<Command>> grouped = manager.byCategory();

        Chat.header("Команды клиента", manager.getCommands().size());
        for (Map.Entry<CommandCategory, List<Command>> entry : grouped.entrySet()) {
            StringBuilder line = new StringBuilder();
            for (Command command : entry.getValue()) {
                if (line.length() > 0) {
                    line.append(Chat.M).append(", ");
                }
                line.append(Chat.V).append(command.getName());
            }
            Chat.bullet(Chat.A + entry.getKey().title() + Chat.M + " » " + line);
        }
        Chat.hint("Подробно: " + prefix + "help <команда>");
        Chat.hint("Полный список с описаниями: " + prefix + "help all");
        Chat.hint("Плейсхолдеры: " + prefix + "help placeholders");
    }

    private void showAll() {
        CommandManager manager = CommandManager.getInstance();
        String prefix = manager.getPrefix();
        Chat.header("Все команды", manager.getCommands().size());
        for (Map.Entry<CommandCategory, List<Command>> entry : manager.byCategory().entrySet()) {
            Chat.info(Chat.A + entry.getKey().title());
            for (Command command : entry.getValue()) {
                send(
                        Chat.muted("  "),
                        Chat.suggest(prefix + command.getName(), prefix + command.getName() + " ", "Подставить в чат"),
                        Chat.muted(" — "),
                        Chat.text(command.getDescription())
                );
            }
        }
        Chat.hint("Подробно: " + prefix + "help <команда>");
    }

    private void showCommand(String rawName) {
        CommandManager manager = CommandManager.getInstance();
        String prefix = manager.getPrefix();
        String name = rawName == null ? "" : rawName.trim();

        if (name.equalsIgnoreCase("placeholders") || name.equalsIgnoreCase("ph")) {
            showPlaceholders();
            return;
        }

        Command command = manager.getCommand(name);
        if (command == null) {
            err("Команда " + Chat.V + name + Chat.E + " не найдена");
            Chat.hint("Список: " + prefix + "help");
            return;
        }

        Chat.info(Chat.A + command.getName().toUpperCase(java.util.Locale.ROOT)
                + Chat.M + " — " + Chat.T + command.getDescription());
        Chat.row("Категория", command.getCategory().title());
        if (command.getAliases().length > 0) {
            Chat.row("Алиасы", String.join(", ", command.getAliases()));
        }

        String[] usage = command.getUsage();
        if (usage.length == 0) {
            Chat.hint("Синтаксис не описан");
        } else {
            Chat.info(Chat.T + "Синтаксис:");
            for (String line : usage) {
                send(
                        Chat.muted("  "),
                        Chat.suggest(prefix + line, prefix + line, "Подставить в чат")
                );
            }
        }

        String[] examples = command.getExamples();
        if (examples.length > 0) {
            Chat.info(Chat.T + "Примеры:");
            for (String example : examples) {
                send(
                        Chat.muted("  "),
                        Chat.copy(prefix + example, prefix + example, "Скопировать")
                );
            }
        }
    }

    private void showPlaceholders() {
        Map<String, String> placeholders = Placeholders.descriptions();
        Chat.header("Плейсхолдеры", placeholders.size());
        Chat.hint("Подставляются в текст команды перед выполнением");
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            send(
                    Chat.muted(" - "),
                    Chat.accent(entry.getKey()),
                    Chat.muted(" — "),
                    Chat.text(entry.getValue())
            );
        }
        Chat.hint("Пример: " + CommandManager.getInstance().getPrefix() + "way add home {my}");
    }
}
