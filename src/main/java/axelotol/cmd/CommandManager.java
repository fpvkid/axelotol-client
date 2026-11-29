package axelotol.cmd;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import lombok.Getter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientCommandSource;
import net.minecraft.command.CommandSource;
import net.minecraft.text.Text;
import axelotol.cmd.impl.AutoBrewCommand;
import axelotol.cmd.impl.AutoMineCommand;
import axelotol.cmd.impl.BaritoneCommand;
import axelotol.cmd.impl.BindCommand;
import axelotol.cmd.impl.BlockESPCommand;
import axelotol.cmd.impl.ClearCommand;
import axelotol.cmd.impl.ConfigCommand;
import axelotol.cmd.impl.CoordsCommand;
import axelotol.cmd.impl.FriendCommand;
import axelotol.cmd.impl.GuiDumpCommand;
import axelotol.cmd.impl.HClipCommand;
import axelotol.cmd.impl.LagCommand;
import axelotol.cmd.impl.HelpCommand;
import axelotol.cmd.impl.MacroCommand;
import axelotol.cmd.impl.MemoryCommand;
import axelotol.cmd.impl.PlaceholdersCommand;
import axelotol.cmd.impl.PrefixCommand;
import axelotol.cmd.impl.ScriptCommand;
import axelotol.cmd.impl.SelfDestructCommand;
import axelotol.cmd.impl.StaffCommand;
import axelotol.cmd.impl.StorageCommand;
import axelotol.cmd.impl.ToggleCommand;
import axelotol.cmd.impl.VClipCommand;
import axelotol.cmd.impl.WayCommand;
import axelotol.cmd.impl.WhoCommand;
import axelotol.events.api.EventHandler;
import axelotol.events.api.EventManager;
import axelotol.events.impl.ChatEvent;
import axelotol.util.config.impl.client.ClientConfig;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Getter
public final class CommandManager {

    private static CommandManager instance;

    private final CommandDispatcher<CommandSource> dispatcher = new CommandDispatcher<>();
    private final ClientCommandSource source;
    private final List<Command> commands = new ArrayList<>();
    private String prefix;

    public CommandManager() {
        instance = this;
        this.source = new ClientCommandSource(null, MinecraftClient.getInstance(), null);
        this.prefix = ClientConfig.getInstance().getPrefix();
    }

    public static CommandManager getInstance() {
        return instance;
    }

    public void init() {
        register(
                new HelpCommand(),
                new AutoMineCommand(),
                new BaritoneCommand(),
                new ConfigCommand(),
                new StorageCommand(),
                new ScriptCommand(),
                new FriendCommand(),
                new StaffCommand(),
                new MacroCommand(),
                new BindCommand(),
                new PrefixCommand(),
                new WayCommand(),
                new HClipCommand(),
                new VClipCommand(),
                new BlockESPCommand(),
                new CoordsCommand(),
                new ClearCommand(),
                new ToggleCommand(),
                new WhoCommand(),
                new PlaceholdersCommand(),
                new MemoryCommand(),
                new LagCommand(),
                new GuiDumpCommand(),
                new AutoBrewCommand(),
                new SelfDestructCommand()
        );
        EventManager.register(this);
    }

    public void register(Command... entries) {
        for (Command command : entries) {
            if (command == null || getCommand(command.getName()) != null) {
                continue;
            }
            command.register(dispatcher);
            commands.add(command);
        }
        commands.sort(Comparator.comparing(Command::getName, String.CASE_INSENSITIVE_ORDER));
    }

    public void setPrefix(String value) {
        if (value == null) {
            return;
        }
        String trimmed = value.trim();
        if (!trimmed.isEmpty()) {
            this.prefix = trimmed;
        }
    }

    public Command getCommand(String token) {
        if (token == null) {
            return null;
        }
        for (Command command : commands) {
            if (command.matches(token)) {
                return command;
            }
        }
        return null;
    }

    public Map<CommandCategory, List<Command>> byCategory() {
        Map<CommandCategory, List<Command>> grouped = new LinkedHashMap<>();
        for (CommandCategory category : CommandCategory.values()) {
            List<Command> bucket = new ArrayList<>();
            for (Command command : commands) {
                if (command.getCategory() == category) {
                    bucket.add(command);
                }
            }
            if (!bucket.isEmpty()) {
                grouped.put(category, bucket);
            }
        }
        return grouped;
    }

    public boolean isClientCommandMessage(String message) {
        return message != null && !prefix.isEmpty() && message.startsWith(prefix);
    }

    @EventHandler
    public void onChat(ChatEvent event) {
        if (event.isCancelled()) return;
        String message = event.getMessage();
        if (message == null) {
            return;
        }

        if (axelotol.util.panic.SelfDestructGuard.shouldSuppressChat() || axelotol.util.panic.SelfDestructGuard.isActive()) {
            handlePanicMode(event, message);
            return;
        }

        if (message.startsWith("#")) {
            axelotol.modules.impl.pve.Baritone baritone = axelotol.modules.impl.pve.Baritone.getInstance();
            if (baritone != null && baritone.chatPrefix.isValue()) {
                event.cancel();
                baritone.handleCommand(message.substring(1).trim());
                return;
            }
        }

        if (!message.startsWith(prefix)) {
            return;
        }

        event.cancel();
        String raw = message.substring(prefix.length()).trim();
        if (raw.isEmpty()) {
            Chat.err("Пустая команда");
            Chat.hint("Список команд: " + prefix + "help");
            return;
        }
        execute(raw);
    }

    private void handlePanicMode(ChatEvent event, String message) {
        if (!isClientCommandMessage(message)) {
            return;
        }
        String token = firstToken(message.substring(prefix.length()).trim());
        if (token.equals("selfdestruct") || token.equals("self") || token.equals("panic") || token.equals("unpanic")) {
            event.cancel();
            axelotol.util.panic.SelfDestructController.getInstance().restore();
        }
    }

    public void execute(String rawInput) {
        if (axelotol.util.panic.SelfDestructGuard.isActive()) {
            return;
        }
        if (rawInput == null || rawInput.isBlank()) {
            return;
        }
        String input = Placeholders.apply(rawInput.trim());
        String token = firstToken(input);
        Command command = getCommand(token);

        if (command == null) {
            if (axelotol.modules.module.script.ScriptCommandRegistry.dispatch(token, input)) {
                return;
            }
            Chat.err("Неизвестная команда " + Chat.V + token);
            suggestSimilar(token);
            Chat.hint("Список команд: " + prefix + "help");
            return;
        }

        try {
            ParseResults<CommandSource> parse = dispatcher.parse(input, source);

            if (parse.getReader().canRead()) {
                reportLeftover(command, parse);
                return;
            }
            if (parse.getContext().getNodes().isEmpty() || parse.getContext().getCommand() == null) {
                reportIncomplete(command, parse);
                return;
            }

            long sequence = Chat.messageSequence();
            dispatcher.execute(parse);
            if (Chat.messageSequence() == sequence) {
                Chat.ok("Выполнено: " + Chat.V + prefix + token);
            }
        } catch (CommandSyntaxException exception) {
            reportSyntax(command, input, exception);
        } catch (Exception exception) {
            Chat.err("Сбой команды " + Chat.V + token + Chat.E + ": " + Chat.M + describe(exception));
        }
    }

    private void reportLeftover(Command command, ParseResults<CommandSource> parse) {
        String remaining = parse.getReader().getRemaining().trim();
        String unexpected = remaining.isEmpty() ? remaining : remaining.split("\\s+")[0];
        if (!unexpected.isEmpty()) {
            Chat.err("Не понимаю аргумент " + Chat.V + unexpected);
        } else {
            Chat.err("Не хватает аргументов");
        }
        showOptions(parse);
        showUsage(command);
    }

    private void reportIncomplete(Command command, ParseResults<CommandSource> parse) {
        Chat.err("Команда неполная — нужны аргументы");
        showOptions(parse);
        showUsage(command);
    }

    private void reportSyntax(Command command, String input, CommandSyntaxException exception) {
        String expected = translateExpectation(exception);
        if (expected != null) {
            Chat.err("Ожидается " + Chat.V + expected);
        } else {
            Chat.err("Ошибка в аргументах команды " + Chat.V + command.getName());
        }
        try {
            showOptions(dispatcher.parse(input, source));
        } catch (Exception ignored) {
        }
        showUsage(command);
    }

    private void showUsage(Command command) {
        String[] usage = command.getUsage();
        if (usage.length == 0) {
            Chat.hint("Справка: " + prefix + "help " + command.getName());
            return;
        }
        Chat.hint("Формат: " + prefix + usage[0]);
        if (usage.length > 1) {
            Chat.hint("Все варианты: " + prefix + "help " + command.getName());
        }
    }

    private void showOptions(ParseResults<CommandSource> parse) {
        List<ParsedCommandNode<CommandSource>> nodes = parse.getContext().getNodes();
        if (nodes.isEmpty()) {
            return;
        }
        CommandNode<CommandSource> last = nodes.get(nodes.size() - 1).getNode();
        List<String> options = new ArrayList<>();
        for (CommandNode<CommandSource> child : last.getChildren()) {
            if (child instanceof LiteralCommandNode) {
                options.add(child.getName());
            } else if (child instanceof ArgumentCommandNode) {
                options.add("<" + child.getName() + ">");
            }
        }
        if (!options.isEmpty()) {
            Chat.hint("Далее ожидается: " + String.join(" | ", options));
        }
    }

    private void suggestSimilar(String token) {
        List<String> similar = new ArrayList<>();
        for (Command command : commands) {
            String name = command.getName();
            if (name.startsWith(token) || distance(name, token) <= 2) {
                similar.add(name);
            }
            if (similar.size() >= 3) {
                break;
            }
        }
        if (!similar.isEmpty()) {
            Chat.hint("Возможно: " + String.join(", ", similar));
        }
    }

    private static String translateExpectation(CommandSyntaxException exception) {
        var builtin = CommandSyntaxException.BUILT_IN_EXCEPTIONS;
        var type = exception.getType();
        if (type == builtin.readerExpectedInt() || type == builtin.readerInvalidInt()) {
            return "целое число";
        }
        if (type == builtin.readerExpectedDouble() || type == builtin.readerInvalidDouble()
                || type == builtin.readerExpectedFloat() || type == builtin.readerInvalidFloat()) {
            return "число";
        }
        if (type == builtin.readerExpectedBool() || type == builtin.readerInvalidBool()) {
            return "true или false";
        }
        if (type == builtin.readerExpectedStartOfQuote() || type == builtin.readerExpectedEndOfQuote()) {
            return "строка в кавычках";
        }
        if (type == builtin.readerExpectedSymbol() || type == builtin.dispatcherExpectedArgumentSeparator()) {
            return "пробел между аргументами";
        }
        return null;
    }

    private static String describe(Throwable throwable) {
        String message = throwable.getMessage();
        return message == null || message.isBlank() ? throwable.getClass().getSimpleName() : message;
    }

    public static String firstToken(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String trimmed = input.trim();
        int space = trimmed.indexOf(' ');
        return (space < 0 ? trimmed : trimmed.substring(0, space)).toLowerCase(Locale.ROOT);
    }

    private static int distance(String a, String b) {
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + cost);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[b.length()];
    }

    public void sendMessage(String message) {
        Chat.info(message);
    }

    public void sendSuccess(String message) {
        Chat.ok(message);
    }

    public void sendError(String message) {
        Chat.err(message);
    }

    public void sendRaw(Text text) {
        Chat.sendRaw(text);
    }
}
