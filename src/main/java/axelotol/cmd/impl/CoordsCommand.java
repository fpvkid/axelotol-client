package axelotol.cmd.impl;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.command.CommandSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import axelotol.cmd.Chat;
import axelotol.cmd.Command;
import axelotol.cmd.CommandRegister;

import java.util.Locale;

@CommandRegister(
        name = "coords",
        description = "Показать координаты",
        aliases = {"pos", "where"},
        category = axelotol.cmd.CommandCategory.WORLD,
        usage = {"coords", "coords target", "coords look"},
        examples = {"coords look"}
)
public class CoordsCommand extends Command {

    @Override
    public void build(LiteralArgumentBuilder<CommandSource> builder) {
        builder.executes(ctx -> { showSelf(); return SINGLE_SUCCESS; });

        builder.then(literal("target").executes(ctx -> { showTarget(); return SINGLE_SUCCESS; }));
        builder.then(literal("look").executes(ctx -> { showLook(); return SINGLE_SUCCESS; }));
    }

    private void showSelf() {
        if (mc.player == null) { err("Вы должны быть в игре"); return; }
        BlockPos pos = mc.player.getBlockPos();
        String full = pos.getX() + " " + pos.getY() + " " + pos.getZ();
        String xz = pos.getX() + " " + pos.getZ();
        send(
                Chat.text("Ваши координаты "),
                Chat.value(full),
                Chat.muted("  "),
                Chat.copy("[xyz]", full, "Скопировать XYZ"),
                Chat.muted(" "),
                Chat.copy("[xz]", xz, "Скопировать XZ"),
                Chat.muted(" "),
                Chat.copy("[~]", "~ ~ ~", "Скопировать relative")
        );
    }

    private void showTarget() {
        if (mc.player == null || mc.crosshairTarget == null) { warn("Никто в прицеле"); return; }
        if (mc.crosshairTarget.getType() != HitResult.Type.ENTITY) { warn("В прицеле не игрок"); return; }
        if (!(mc.crosshairTarget instanceof EntityHitResult hit)) { warn("В прицеле не игрок"); return; }
        if (!(hit.getEntity() instanceof PlayerEntity p)) { warn("В прицеле не игрок"); return; }
        BlockPos pos = p.getBlockPos();
        String full = pos.getX() + " " + pos.getY() + " " + pos.getZ();
        send(
                Chat.text(p.getGameProfile().name() + " "),
                Chat.value(full),
                Chat.muted("  "),
                Chat.copy("[xyz]", full, "Скопировать XYZ")
        );
    }

    private void showLook() {
        if (mc.player == null || mc.crosshairTarget == null) { warn("Не на что смотрите"); return; }
        if (mc.crosshairTarget.getType() != HitResult.Type.BLOCK) { warn("В прицеле не блок"); return; }
        BlockPos pos = ((net.minecraft.util.hit.BlockHitResult) mc.crosshairTarget).getBlockPos();
        double dist = mc.player.getEntityPos().distanceTo(pos.toCenterPos());
        String full = pos.getX() + " " + pos.getY() + " " + pos.getZ();
        send(
                Chat.text("Блок "),
                Chat.value(full),
                Chat.muted(String.format(Locale.ROOT, " (%.1fm) ", dist)),
                Chat.copy("[xyz]", full, "Скопировать")
        );
    }
}
