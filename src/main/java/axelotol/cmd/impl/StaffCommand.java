package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandManager;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.arguments.AnyNameArgument;
import axelotol.cmd.arguments.StaffArgument;
import axelotol.util.repository.staff.StaffUtils;

import java.util.List;

@CommandRegister(
        name = "staff",
        description = "Список персонала сервера",
        category = axelotol.cmd.CommandCategory.SOCIAL,
        usage = {
                "staff list",
                "staff add <ник>",
                "staff remove <ник>",
                "staff clear"
        },
        examples = {"staff add Admin"}
)
public class StaffCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> { showList(); return SINGLE_SUCCESS; });

        builder.then(literal("add").then(argument("name", AnyNameArgument.create()).executes(ctx -> {
            String name = ctx.getArgument("name", String.class);
            if (StaffUtils.isStaff(name)) { err(Chat.V + name + Chat.E + " уже в персонале"); return SINGLE_SUCCESS; }
            StaffUtils.addStaffAndSave(name);
            ok(Chat.V + name + Chat.G + " добавлен в персонал");
            return SINGLE_SUCCESS;
        })));

        builder.then(literal("remove").then(argument("name", StaffArgument.create()).executes(ctx -> {
            String name = ctx.getArgument("name", String.class);
            StaffUtils.removeStaffAndSave(name);
            ok(Chat.V + name + Chat.G + " удалён из персонала");
            return SINGLE_SUCCESS;
        })));

        builder.then(literal("list").executes(ctx -> { showList(); return SINGLE_SUCCESS; }));

        builder.then(literal("clear").executes(ctx -> {
            int count = StaffUtils.size();
            StaffUtils.clearAndSave();
            ok("Список очищен " + Chat.M + "(" + count + ")");
            return SINGLE_SUCCESS;
        }));
    }

    private void showList() {
        List<String> staff = StaffUtils.getStaffNames();
        if (staff.isEmpty()) { warn("Список персонала пуст"); return; }
        String p = CommandManager.getInstance().getPrefix();
        info("Персонал " + Chat.M + "(" + Chat.V + staff.size() + Chat.M + ")");
        for (String name : staff) {
            send(
                    Chat.muted(" - "),
                    Chat.value(name),
                    Chat.muted(" "),
                    Chat.run("[x]", p + "staff remove " + name, "Удалить")
            );
        }
    }
}
