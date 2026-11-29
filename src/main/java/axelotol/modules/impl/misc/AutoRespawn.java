package axelotol.modules.impl.misc;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.DeathScreenEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;

@FieldDefaults(level = AccessLevel.PRIVATE)
@FunctionRegister(name = "AutoRespawn", category = ModuleCategory.MISC, description = "Автоматическое возрождение после смерти")
public class AutoRespawn extends ModuleStructure {

    public AutoRespawn() {
        super();
    }

    @EventHandler
    public void onDeathScreen(DeathScreenEvent e) {
        if (mc.player == null || !mc.player.isDead()) return;
        mc.player.requestRespawn();
        mc.setScreen(null);
    }
}
