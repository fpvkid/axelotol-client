package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Command;
import axelotol.cmd.CommandRegister;
import axelotol.util.panic.SelfDestructController;
import axelotol.util.panic.SelfDestructGuard;

@CommandRegister(
        name = "selfdestruct",
        description = "Мгновенно активирует или восстанавливает паник-режим",
        aliases = {"self", "panic", "unpanic"},
        category = axelotol.cmd.CommandCategory.MISC,
        usage = {"selfdestruct"}
)
public class SelfDestructCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            SelfDestructController controller = SelfDestructController.getInstance();
            if (SelfDestructGuard.isActive() || controller.isSelfDestructed()) {
                controller.restore();
            } else {
                controller.executeSelfDestruct();
            }
            return SINGLE_SUCCESS;
        });
    }
}
