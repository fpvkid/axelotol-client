package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Command;
import axelotol.cmd.CommandCategory;
import axelotol.cmd.CommandRegister;
import axelotol.util.perf.Lag;

import java.util.List;

@CommandRegister(
        name = "lag",
        description = "Профиль кадра: какие части клиента тормозят",
        aliases = {"profile", "prof"},
        category = CommandCategory.UTIL,
        usage = {"lag", "lag on", "lag off", "lag reset"}
)
public final class LagCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            show();
            return SINGLE_SUCCESS;
        });
        builder.then(literal("on").executes(ctx -> {
            Lag.armed = true;
            Lag.reset();
            ok("Профиль кадра включён. Сводка по команде .lag");
            return SINGLE_SUCCESS;
        }));
        builder.then(literal("off").executes(ctx -> {
            Lag.armed = false;
            info("Профиль кадра выключен");
            return SINGLE_SUCCESS;
        }));
        builder.then(literal("reset").executes(ctx -> {
            Lag.reset();
            ok("Окно профиля сброшено");
            return SINGLE_SUCCESS;
        }));
    }

    private void show() {
        info(Lag.armed ? "Профиль кадра включён" : "Профиль кадра выключен");
        List<String> lines = Lag.report();
        for (int i = 0; i < lines.size(); i++) info(lines.get(i));
    }
}
