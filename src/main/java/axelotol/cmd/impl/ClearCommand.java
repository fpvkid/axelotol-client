package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Command;
import axelotol.cmd.CommandRegister;

@CommandRegister(
        name = "clear",
        description = "Очистить чат",
        aliases = {"cls", "clearchat"},
        category = axelotol.cmd.CommandCategory.UTIL,
        usage = {"clear"}
)
public class ClearCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            if (mc.inGameHud != null && mc.inGameHud.getChatHud() != null) {
                mc.inGameHud.getChatHud().clear(false);
            }
            return SINGLE_SUCCESS;
        });
    }
}
