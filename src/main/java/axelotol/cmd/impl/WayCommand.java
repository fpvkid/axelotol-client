package axelotol.cmd.impl;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.command.CommandSource;
import net.minecraft.util.math.BlockPos;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandManager;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.arguments.AnyStringArgument;
import axelotol.util.repository.way.Way;
import axelotol.util.repository.way.WayRepository;

import java.util.List;
import java.util.Locale;

@CommandRegister(
        name = "way",
        description = "Точки на карте",
        aliases = {"waypoint", "wp"},
        category = axelotol.cmd.CommandCategory.WORLD,
        usage = {
                "way list",
                "way add <имя> [x y z]",
                "way remove <имя>",
                "way clear",
                "way clearall"
        },
        examples = {"way add home {my}", "way add base 100 64 -200"}
)
public class WayCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> { showList(); return SINGLE_SUCCESS; });

        builder.then(literal("add")
                .then(argument("name", AnyStringArgument.create())
                        .executes(ctx -> {
                            return addWay(ctx, null);
                        })
                        .then(argument("x", IntegerArgumentType.integer())
                                .then(argument("y", IntegerArgumentType.integer())
                                        .then(argument("z", IntegerArgumentType.integer()).executes(ctx -> {
                                            BlockPos pos = new BlockPos(
                                                    IntegerArgumentType.getInteger(ctx, "x"),
                                                    IntegerArgumentType.getInteger(ctx, "y"),
                                                    IntegerArgumentType.getInteger(ctx, "z"));
                                            return addWay(ctx, pos);
                                        }))))));

        builder.then(literal("remove")
                .then(argument("name", axelotol.cmd.arguments.WayArgument.create())
                        .executes(ctx -> {
                            String name = ctx.getArgument("name", String.class);
                            WayRepository repo = WayRepository.getInstance();
                            if (!repo.hasWay(name)) { err("Точка " + Chat.V + name + Chat.E + " не найдена"); return SINGLE_SUCCESS; }
                            repo.deleteWayAndSave(name);
                            ok("Точка " + Chat.V + name + Chat.G + " удалена");
                            return SINGLE_SUCCESS;
                        })));

        builder.then(literal("list").executes(ctx -> { showList(); return SINGLE_SUCCESS; }));

        builder.then(literal("clear").executes(ctx -> {
            WayRepository repo = WayRepository.getInstance();
            String server = repo.getCurrentServer();
            List<Way> toRemove = repo.getWayList().stream()
                    .filter(w -> w.server().equalsIgnoreCase(server)).toList();
            for (Way w : toRemove) repo.deleteWay(w.name());
            if (!toRemove.isEmpty()) axelotol.util.config.impl.way.WayConfig.getInstance().save();
            ok("Удалено точек " + Chat.M + "(" + toRemove.size() + ")");
            return SINGLE_SUCCESS;
        }));

        builder.then(literal("clearall").executes(ctx -> {
            int count = WayRepository.getInstance().size();
            WayRepository.getInstance().clearListAndSave();
            ok("Все точки удалены " + Chat.M + "(" + count + ")");
            return SINGLE_SUCCESS;
        }));
    }

    private int addWay(CommandContext<CommandSource> ctx, BlockPos explicit) {
        if (mc.player == null) { err("Вы должны быть в игре"); return SINGLE_SUCCESS; }
        WayRepository repo = WayRepository.getInstance();
        String name = ctx.getArgument("name", String.class);
        BlockPos pos = explicit != null ? explicit : mc.player.getBlockPos();
        String server = repo.getCurrentServer();
        if (server.isEmpty()) { err("Не удалось определить сервер"); return SINGLE_SUCCESS; }
        if (repo.hasWay(name)) { err("Точка " + Chat.V + name + Chat.E + " уже существует"); return SINGLE_SUCCESS; }
        repo.addWayAndSave(name, pos, server);
        ok(Chat.V + name + Chat.G + " -> " + Chat.V + pos.getX() + " " + pos.getY() + " " + pos.getZ());
        return SINGLE_SUCCESS;
    }

    private void showList() {
        if (mc.player == null) { err("Вы должны быть в игре"); return; }
        WayRepository repo = WayRepository.getInstance();
        String server = repo.getCurrentServer();
        List<Way> ways = repo.getWayList().stream()
                .filter(w -> w.server().equalsIgnoreCase(server)).toList();
        if (ways.isEmpty()) { warn("Нет точек для этого сервера"); return; }
        String p = CommandManager.getInstance().getPrefix();
        info("Точки " + Chat.M + "(" + Chat.V + ways.size() + Chat.M + ")");
        for (Way w : ways) {
            BlockPos pos = w.pos();
            double dist = mc.player.getEntityPos().distanceTo(pos.toCenterPos());
            send(
                    Chat.muted(" - "),
                    Chat.value(w.name()),
                    Chat.muted(String.format(Locale.ROOT, " [%d %d %d] (%.0fm) ", pos.getX(), pos.getY(), pos.getZ(), dist)),
                    Chat.run("[x]", p + "way remove " + w.name(), "Удалить"),
                    Chat.muted(" "),
                    Chat.copy("Скопировать", pos.getX() + " " + pos.getY() + " " + pos.getZ(), "Координаты в буфер")
            );
        }
    }
}
