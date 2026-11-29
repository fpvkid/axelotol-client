package axelotol.modules.impl.player;

import net.minecraft.item.Items;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.TickEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;

@FunctionRegister(
        name = "FastXP",
        category = ModuleCategory.PLAYER,
        description = "Ускоряет броски пузырьков опыта при удержании ПКМ"
)
public class FastXP extends ModuleStructure {

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.currentScreen != null
                || mc.player.isUsingItem() || !mc.options.useKey.isPressed()) {
            return;
        }

        if (mc.player.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE)) {
            mc.itemUseCooldown = 0;
        }
    }
}
