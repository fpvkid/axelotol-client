package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import axelotol.AxelotolClient;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.arguments.ModuleArgument;
import axelotol.modules.module.ModuleRepository;
import axelotol.modules.module.ModuleStructure;

@CommandRegister(
        name = "toggle",
        description = "Включить или выключить модуль",
        aliases = {"t"},
        category = axelotol.cmd.CommandCategory.CONFIG,
        usage = {"toggle <модуль>"},
        examples = {"toggle Esp"}
)
public class ToggleCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.then(argument("module", ModuleArgument.create()).executes(ctx -> {
            String name = ctx.getArgument("module", String.class);
            ModuleStructure module = repo().findByName(name);
            if (module == null) { err("Модуль " + Chat.V + name + Chat.E + " не найден"); return SINGLE_SUCCESS; }
            module.switchState();
            String state = module.isState() ? Chat.G + "включен" : Chat.E + "выключен";
            ok(Chat.V + module.getName() + Chat.G + " " + state);
            return SINGLE_SUCCESS;
        }));
    }

    private static ModuleRepository repo() {
        return AxelotolClient.getInstance().getCore().getModuleRepository();
    }
}
