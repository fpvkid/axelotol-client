package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.Placeholders;

import java.util.Map;

@CommandRegister(
        name = "placeholders",
        description = "Список доступных плейсхолдеров",
        aliases = {"ph", "vars"},
        category = axelotol.cmd.CommandCategory.UTIL,
        usage = {"placeholders"}
)
public class PlaceholdersCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            Map<String, String> map = Placeholders.descriptions();
            info("Плейсхолдеры " + Chat.M + "(" + Chat.V + map.size() + Chat.M + ")");
            for (Map.Entry<String, String> e : map.entrySet()) {
                send(
                        Chat.muted(" - "),
                        Chat.value(e.getKey()),
                        Chat.muted(" — "),
                        Chat.text(e.getValue())
                );
            }
            return SINGLE_SUCCESS;
        });
    }
}
