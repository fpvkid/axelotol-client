package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandRegister;

@CommandRegister(
        name = "memory",
        description = "Информация о памяти JVM",
        aliases = {"mem", "ram"},
        category = axelotol.cmd.CommandCategory.UTIL,
        usage = {"memory", "memory gc"}
)
public class MemoryCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            showMemory();
            return SINGLE_SUCCESS;
        });

        builder.then(literal("gc").executes(ctx -> {
            runGc();
            return SINGLE_SUCCESS;
        }));
    }

    private void showMemory() {
        Runtime rt = Runtime.getRuntime();
        long max   = rt.maxMemory();
        long total = rt.totalMemory();
        long free  = rt.freeMemory();
        long used  = total - free;

        int pct = (int) (used * 100L / max);
        String bar = buildBar(pct, 20);

        send(
            Chat.text("RAM  "),
            Chat.value(mb(used) + " MB"),
            Chat.muted(" / "),
            Chat.value(mb(max) + " MB"),
            Chat.muted("  "),
            colorBar(pct),
            Chat.muted("  "),
            Chat.literal(bar, barColor(pct)),
            Chat.muted("  "),
            Chat.literal(pct + "%", barColor(pct))
        );

        send(
            Chat.text("Heap "),
            Chat.value(mb(total) + " MB"),
            Chat.muted(" выделено  свободно "),
            Chat.value(mb(free) + " MB")
        );

        send(
            Chat.muted("Для очистки "),
            Chat.run("[.mem gc]", ".mem gc", "Запустить GC")
        );
    }

    private void runGc() {
        Runtime rt = Runtime.getRuntime();
        long before = rt.totalMemory() - rt.freeMemory();
        System.gc();
        long after = rt.totalMemory() - rt.freeMemory();
        long freed = before - after;

        if (freed > 0) {
            ok("GC освободил " + Chat.V + mb(freed) + " MB");
        } else {
            info("GC запущен" + Chat.M + ", память не уменьшилась");
        }
    }

    private static long mb(long bytes) {
        return bytes / (1024 * 1024);
    }

    private static String buildBar(int pct, int width) {
        int filled = (int) Math.round(pct / 100.0 * width);
        filled = Math.max(0, Math.min(width, filled));
        return "█".repeat(filled) + "░".repeat(width - filled);
    }

    private static int barColor(int pct) {
        if (pct >= 85) return Chat.CL_ERR;
        if (pct >= 60) return Chat.CL_WARN;
        return Chat.CL_OK;
    }

    private static net.minecraft.text.MutableText colorBar(int pct) {
        String label;
        int color;
        if (pct >= 85) {
            label = "КРИТИЧНО";
            color = Chat.CL_ERR;
        } else if (pct >= 60) {
            label = "УМЕРЕННО";
            color = Chat.CL_WARN;
        } else {
            label = "НОРМА";
            color = Chat.CL_OK;
        }
        return Chat.literal(label, color);
    }
}
