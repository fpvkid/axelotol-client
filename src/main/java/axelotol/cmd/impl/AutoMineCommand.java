package axelotol.cmd.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.client.MinecraftClient;
import net.minecraft.command.CommandSource;
import net.minecraft.util.math.BlockPos;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandCategory;
import axelotol.cmd.CommandRegister;
import axelotol.modules.impl.pve.AutoMiner;

import java.util.Locale;

@CommandRegister(
        name = "automine",
        description = "Выделение области автошахты для AutoMiner",
        aliases = {"am"},
        category = CommandCategory.MISC,
        usage = {".am pos1 [x y z]", ".am pos2 [x y z]", ".am clear", ".am start", ".am stop", ".am status"}
)
public class AutoMineCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> {
            Chat.info("AutoMiner: .am pos1 | .am pos2 | .am clear | .am start | .am stop | .am status");
            return 1;
        });
        builder.then(argument("args", StringArgumentType.greedyString()).executes(ctx -> {
            handle(StringArgumentType.getString(ctx, "args"));
            return 1;
        }));
    }

    private void handle(String raw) {
        AutoMiner miner = AutoMiner.getInstance();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (miner == null || mc.player == null) return;
        String[] parts = raw.trim().split("\\s+");
        String sub = parts[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "pos1" -> {
                BlockPos pos = parsePosOrSelf(parts, mc.player.getBlockPos());
                if (pos != null) miner.setPos1(pos);
            }
            case "pos2" -> {
                BlockPos pos = parsePosOrSelf(parts, mc.player.getBlockPos());
                if (pos != null) miner.setPos2(pos);
            }
            case "clear", "reset" -> miner.clearRegion();
            case "start" -> {
                miner.setState(true);
                Chat.ok("AutoMiner запущен.");
            }
            case "stop" -> {
                miner.setState(false);
                Chat.info("AutoMiner остановлен.");
            }
            case "status" -> Chat.info("AutoMiner: " + miner.regionSummary());
            default -> Chat.err("Неизвестная подкоманда: " + sub + ". Используй: pos1, pos2, clear, start, stop, status");
        }
    }

    private BlockPos parsePosOrSelf(String[] parts, BlockPos self) {
        if (parts.length < 4) return self;
        try {
            return new BlockPos(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        } catch (NumberFormatException e) {
            Chat.err("Неверные координаты.");
            return null;
        }
    }
}
