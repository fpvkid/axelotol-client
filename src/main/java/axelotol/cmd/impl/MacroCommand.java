package axelotol.cmd.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandManager;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.arguments.AnyStringArgument;
import axelotol.cmd.arguments.KeyArgument;
import axelotol.util.repository.macro.Macro;
import axelotol.util.repository.macro.MacroRepository;
import axelotol.util.string.KeyHelper;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@CommandRegister(
        name = "macro",
        description = "Макросы на клавиши",
        aliases = {"macros"},
        category = axelotol.cmd.CommandCategory.UTIL,
        usage = {
                "macro list",
                "macro add <клавиша> <имя> <сообщение>",
                "macro remove <имя>",
                "macro clear"
        },
        examples = {"macro add G gg Хорошая игра"}
)
public class MacroCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> { showList(); return SINGLE_SUCCESS; });

        builder.then(literal("add")
                .then(argument("key", KeyArgument.create())
                        .then(argument("name", AnyStringArgument.create())
                                .then(argument("message", StringArgumentType.greedyString()).executes(ctx -> {
                                    String keyName = ctx.getArgument("key", String.class);
                                    String name = ctx.getArgument("name", String.class);
                                    String message = ctx.getArgument("message", String.class);
                                    int key = KeyHelper.getKeyCode(keyName);
                                    if (MacroRepository.getInstance().hasMacro(name)) {
                                        err("Макрос " + Chat.V + name + Chat.E + " уже существует");
                                        return SINGLE_SUCCESS;
                                    }
                                    MacroRepository.getInstance().addMacroAndSave(name, message, key);
                                    ok("Макрос " + Chat.V + name + Chat.G + " добавлен на " + Chat.V + keyName.toLowerCase());
                                    return SINGLE_SUCCESS;
                                })))));

        builder.then(literal("remove")
                .then(argument("name", AnyStringArgument.create())
                        .suggests(this::suggestMacros)
                        .executes(ctx -> {
                            String name = ctx.getArgument("name", String.class);
                            if (!MacroRepository.getInstance().hasMacro(name)) {
                                err("Макрос " + Chat.V + name + Chat.E + " не найден");
                                return SINGLE_SUCCESS;
                            }
                            MacroRepository.getInstance().deleteMacroAndSave(name);
                            ok("Макрос " + Chat.V + name + Chat.G + " удалён");
                            return SINGLE_SUCCESS;
                        })));

        builder.then(literal("list").executes(ctx -> { showList(); return SINGLE_SUCCESS; }));

        builder.then(literal("clear").executes(ctx -> {
            int count = MacroRepository.getInstance().size();
            MacroRepository.getInstance().clearListAndSave();
            ok("Макросы очищены " + Chat.M + "(" + count + ")");
            return SINGLE_SUCCESS;
        }));
    }

    private void showList() {
        List<Macro> macros = MacroRepository.getInstance().getMacroList();
        if (macros.isEmpty()) { warn("Список макросов пуст"); return; }
        String p = CommandManager.getInstance().getPrefix();
        info("Макросы " + Chat.M + "(" + Chat.V + macros.size() + Chat.M + ")");
        for (Macro macro : macros) {
            String keyName = KeyHelper.getKeyName(macro.key()).toLowerCase();
            send(
                    Chat.muted(" - "),
                    Chat.value(macro.name()),
                    Chat.muted(" [" + keyName + "] -> "),
                    Chat.text(macro.message()),
                    Chat.muted(" "),
                    Chat.run("[x]", p + "macro remove " + macro.name(), "Удалить")
            );
        }
    }

    private CompletableFuture<Suggestions> suggestMacros(CommandContext<CommandSource> ctx, SuggestionsBuilder sb) {
        return CommandSource.suggestMatching(MacroRepository.getInstance().getMacroNames(), sb);
    }
}
