package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.command.CommandSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandRegister;
import axelotol.cmd.arguments.AnyNameArgument;

import java.util.Locale;

@CommandRegister(
        name = "who",
        description = "Информация об игроке",
        aliases = {"info", "stat"},
        category = axelotol.cmd.CommandCategory.SOCIAL,
        usage = {"who", "who <ник>"},
        examples = {"who Notch"}
)
public class WhoCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> { showTarget(); return SINGLE_SUCCESS; });
        builder.then(argument("player", AnyNameArgument.create()).executes(ctx -> {
            String name = ctx.getArgument("player", String.class);
            showByName(name);
            return SINGLE_SUCCESS;
        }));
    }

    private void showTarget() {
        if (mc.player == null) { err("Вы должны быть в игре"); return; }
        if (mc.crosshairTarget == null || mc.crosshairTarget.getType() != HitResult.Type.ENTITY) {
            warn("Цельтесь в игрока или укажите ник"); return;
        }
        if (!(mc.crosshairTarget instanceof EntityHitResult hit)) { warn("В прицеле не игрок"); return; }
        if (!(hit.getEntity() instanceof PlayerEntity p)) { warn("В прицеле не игрок"); return; }
        printPlayer(p, p.getGameProfile().name());
    }

    private void showByName(String name) {
        if (mc.player == null || mc.getNetworkHandler() == null) { err("Не в игре"); return; }
        PlayerEntity entity = null;
        for (PlayerEntity p : mc.player.getEntityWorld().getPlayers()) {
            if (p.getGameProfile().name().equalsIgnoreCase(name)) { entity = p; break; }
        }
        if (entity != null) { printPlayer(entity, name); return; }
        PlayerListEntry tab = mc.getNetworkHandler().getPlayerList().stream()
                .filter(e -> e.getProfile().name().equalsIgnoreCase(name)).findFirst().orElse(null);
        if (tab == null) { warn("Игрок " + Chat.V + name + Chat.W + " не онлайн"); return; }
        send(
                Chat.text("Игрок "), Chat.value(name),
                Chat.muted(" пинг "), Chat.value(tab.getLatency() + "ms")
        );
    }

    private void printPlayer(PlayerEntity p, String name) {
        BlockPos pos = p.getBlockPos();
        double dist = mc.player.getEntityPos().distanceTo(p.getEntityPos());
        Integer ping = ping(name);
        String full = pos.getX() + " " + pos.getY() + " " + pos.getZ();
        send(
                Chat.text("Игрок "), Chat.value(name),
                Chat.muted("  hp "), Chat.value(format(p.getHealth())),
                Chat.muted("  dist "), Chat.value(String.format(Locale.ROOT, "%.1fm", dist)),
                Chat.muted("  ping "), Chat.value(ping == null ? "-" : ping + "ms"),
                Chat.muted("  pos "), Chat.value(full),
                Chat.muted("  "),
                Chat.copy("[xyz]", full, "Скопировать"),
                Chat.muted(" "),
                Chat.copy("[name]", name, "Скопировать ник")
        );
    }

    private static Integer ping(String name) {
        if (mc.getNetworkHandler() == null) return null;
        return mc.getNetworkHandler().getPlayerList().stream()
                .filter(e -> e.getProfile().name().equalsIgnoreCase(name))
                .map(PlayerListEntry::getLatency).findFirst().orElse(null);
    }

    private static String format(double v) { return String.format(Locale.ROOT, "%.1f", v); }
}
