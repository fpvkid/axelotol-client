package axelotol.cmd.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Command;
import axelotol.cmd.CommandCategory;
import axelotol.cmd.CommandRegister;
import axelotol.modules.impl.pve.Baritone;

@CommandRegister(
        name = "b",
        description = "Управление Baritone (#goto, #mine, #follow, #stop)",
        aliases = {"baritone"},
        category = CommandCategory.MISC,
        usage = {".b goto <x> <y> <z>", ".b mine <block>", ".b follow <player>", ".b stop"}
)
public class BaritoneCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            Baritone baritone = Baritone.getInstance();
            if (baritone != null) baritone.handleCommand("help");
            return 1;
        });
        builder.then(argument("args", StringArgumentType.greedyString()).executes(ctx -> {
            Baritone baritone = Baritone.getInstance();
            if (baritone != null) {
                baritone.handleCommand(StringArgumentType.getString(ctx, "args"));
            }
            return 1;
        }));
    }
}
