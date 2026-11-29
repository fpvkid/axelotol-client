package axelotol.modules.impl.combat;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.item.BowItem;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.SliderSettings;
import axelotol.util.string.PlayerInteractionHelper;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "BowSpammer", category = ModuleCategory.COMBAT, description = "Ускоряет повторное использование лука")
public class BowSpammer extends ModuleStructure {

    final SliderSettings delay = new SliderSettings("Задержка", "Задержка между выстрелами")
            .range(2.2f, 5.0f).setValue(2.5f);

    public BowSpammer() {
        super();
        settings(delay);
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null || mc.getNetworkHandler() == null) return;
        if (!canShoot()) return;

        Hand hand = mc.player.getActiveHand();
        sendShootPackets(hand);
        mc.player.stopUsingItem();
    }
    private boolean canShoot() {
        if (!mc.player.isUsingItem()) return false;
        if (!(mc.player.getActiveItem().getItem() instanceof BowItem)) return false;
        return mc.player.getItemUseTime() >= delay.getValue();
    }
    private void sendShootPackets(Hand hand) {
        mc.getNetworkHandler().sendPacket(new PlayerActionC2SPacket(
                PlayerActionC2SPacket.Action.RELEASE_USE_ITEM,
                BlockPos.ORIGIN,
                Direction.DOWN
        ));
        PlayerInteractionHelper.interactItem(hand);
    }
}
