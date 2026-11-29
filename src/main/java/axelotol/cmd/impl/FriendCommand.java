package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandManager;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.arguments.AnyNameArgument;
import axelotol.cmd.arguments.FriendArgument;
import axelotol.util.repository.friend.FriendUtils;

import java.util.List;

@CommandRegister(
        name = "friend",
        description = "Список друзей",
        aliases = {"friends"},
        category = axelotol.cmd.CommandCategory.SOCIAL,
        usage = {
                "friend list",
                "friend add <ник>",
                "friend remove <ник>",
                "friend clear"
        },
        examples = {"friend add Notch"}
)
public class FriendCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> { showList(); return SINGLE_SUCCESS; });

        builder.then(literal("add").then(argument("name", AnyNameArgument.create()).executes(ctx -> {
            String name = ctx.getArgument("name", String.class);
            if (FriendUtils.isFriend(name)) { err(Chat.V + name + Chat.E + " уже в друзьях"); return SINGLE_SUCCESS; }
            FriendUtils.addFriendAndSave(name);
            ok(Chat.V + name + Chat.G + " добавлен в друзья");
            return SINGLE_SUCCESS;
        })));

        builder.then(literal("remove").then(argument("name", FriendArgument.create()).executes(ctx -> {
            String name = ctx.getArgument("name", String.class);
            FriendUtils.removeFriendAndSave(name);
            ok(Chat.V + name + Chat.G + " удалён из друзей");
            return SINGLE_SUCCESS;
        })));

        builder.then(literal("list").executes(ctx -> { showList(); return SINGLE_SUCCESS; }));

        builder.then(literal("clear").executes(ctx -> {
            int count = FriendUtils.size();
            FriendUtils.clearAndSave();
            ok("Список очищен " + Chat.M + "(" + count + ")");
            return SINGLE_SUCCESS;
        }));
    }

    private void showList() {
        List<String> friends = FriendUtils.getFriendNames();
        if (friends.isEmpty()) { warn("Список друзей пуст"); return; }
        String p = CommandManager.getInstance().getPrefix();
        info("Друзья " + Chat.M + "(" + Chat.V + friends.size() + Chat.M + ")");
        for (String name : friends) {
            send(
                    Chat.muted(" - "),
                    Chat.value(name),
                    Chat.muted(" "),
                    Chat.run("[x]", p + "friend remove " + name, "Удалить")
            );
        }
    }
}
