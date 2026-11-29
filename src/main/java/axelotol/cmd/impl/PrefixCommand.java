package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandManager;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.arguments.AnyStringArgument;
import axelotol.util.config.impl.prefix.PrefixConfig;

@CommandRegister(
        name = "prefix",
        description = "Префикс клиентских команд",
        category = axelotol.cmd.CommandCategory.CONFIG,
        usage = {
                "prefix",
                "prefix <символ>"
        },
        examples = {"prefix .", "prefix !"}
)
public class PrefixCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            info("Текущий префикс " + Chat.V + CommandManager.getInstance().getPrefix());
            return SINGLE_SUCCESS;
        });

        builder.then(argument("symbol", AnyStringArgument.create()).executes(ctx -> {
            String symbol = ctx.getArgument("symbol", String.class).trim();
            if (symbol.isEmpty()) {
                err("Префикс пустой");
                return SINGLE_SUCCESS;
            }
            if (symbol.length() > 3) {
                err("Максимум 3 символа");
                return SINGLE_SUCCESS;
            }
            PrefixConfig.getInstance().setPrefixAndSave(symbol);
            ok("Префикс изменён на " + Chat.V + symbol);
            return SINGLE_SUCCESS;
        }));
    }
}
