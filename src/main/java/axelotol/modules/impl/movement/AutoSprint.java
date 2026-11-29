package axelotol.modules.impl.movement;

import net.minecraft.entity.effect.StatusEffects;
import axelotol.AxelotolClient;
import axelotol.events.api.EventHandler;
import axelotol.events.api.types.Priority;
import axelotol.events.impl.InputEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.util.Instance;

@FunctionRegister(name = "AutoSprint", category = ModuleCategory.MOVEMENT, description = "Автоматически включает спринт при движении")
public class AutoSprint extends ModuleStructure {
    public static AutoSprint getInstance() {
        return Instance.get(AutoSprint.class);
    }
    public AutoSprint() {
        super();
    }

    @EventHandler(Priority.HIGH)
    public void onInput(InputEvent event) {
        if (mc.player == null || event.getInput() == null) return;
        if (sprintBlocked()) return;
        if (mc.player.isSneaking() && !mc.player.isSwimming()) return;
        boolean horizontal = mc.player.horizontalCollision && !mc.player.collidedSoftly;
        boolean forward = event.getInput().forward() && !event.getInput().backward();
        boolean enoughFood = mc.player.getHungerManager().getFoodLevel() > 6 || mc.player.getAbilities().allowFlying;
        boolean canSprint = !horizontal
                && forward
                && mc.player.forwardSpeed > 0.1f
                && enoughFood
                && !mc.player.isUsingItem()
                && !mc.player.isClimbing()
                && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS);
        event.setSprinting(canSprint);
    }

    private boolean sprintBlocked() {
        GuiMove guiMove = GuiMove.getInstance();
        if (guiMove != null && guiMove.isSprintBlocked()) {
            return true;
        }
        AxelotolClient client = AxelotolClient.getInstance();
        return client != null
                && client.getCore() != null
                && client.getCore().getAttackPerpetrator() != null
                && client.getCore().getAttackPerpetrator().getAttackHandler().shouldSuppressAutoSprint();
    }
}