package axelotol.cmd.impl;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandRegister;

import java.util.Locale;

@CommandRegister(
        name = "hclip",
        description = "Горизонтальный телепорт вперёд или назад",
        category = axelotol.cmd.CommandCategory.MOVEMENT,
        usage = {"hclip <дистанция>"},
        examples = {"hclip 5", "hclip -3"}
)
public class HClipCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.then(argument("distance", DoubleArgumentType.doubleArg(-1000.0, 1000.0)).executes(ctx -> {
            clip(DoubleArgumentType.getDouble(ctx, "distance"));
            return SINGLE_SUCCESS;
        }));
    }

    private void clip(double distance) {
        if (mc.player == null) {
            err("Нужно быть в игре");
            return;
        }
        double yaw = Math.toRadians(mc.player.getYaw());
        double x = mc.player.getX() - Math.sin(yaw) * distance;
        double y = mc.player.getY();
        double z = mc.player.getZ() + Math.cos(yaw) * distance;
        move(x, y, z);
        ok("HClip " + Chat.V + format(distance) + Chat.G + " -> " + Chat.V + pos(x, y, z));
    }

    private void move(double x, double y, double z) {
        mc.player.setPos(x, y, z);
        mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
                x, y, z, mc.player.isOnGround(), mc.player.horizontalCollision));
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String pos(double x, double y, double z) {
        return String.format(Locale.ROOT, "%.2f %.2f %.2f", x, y, z);
    }
}
