package axelotol.modules.impl.player;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import axelotol.events.api.EventHandler;
import axelotol.events.impl.PlayerCollisionEvent;
import axelotol.events.impl.PushEvent;
import axelotol.modules.module.FunctionRegister;
import axelotol.modules.module.ModuleStructure;
import axelotol.modules.module.category.ModuleCategory;
import axelotol.modules.module.setting.implement.MultiSelectSetting;

@FunctionRegister(name = "AntiPush", category = ModuleCategory.PLAYER, description = "Отключает нежелательное отталкивание игрока")
public class NoPush extends ModuleStructure {

    MultiSelectSetting ignoreSetting = new MultiSelectSetting("Игнорировать", "")
            .value("Вода", "Блоки", "Коллизию сущностей", "Рыхлый снег", "Ягоды", "Удочки");

    private static NoPush instance;

    public NoPush() {
        super();
        instance = this;
        settings(ignoreSetting);
    }

    public static boolean isEnabled() {
        return instance != null && instance.isState();
    }

    @EventHandler
    public void onPush(PushEvent e) {
        switch (e.getType()) {
            case PushEvent.Type.COLLISION -> e.setCancelled(ignoreSetting.isSelected("Коллизию сущностей"));
            case PushEvent.Type.WATER -> e.setCancelled(ignoreSetting.isSelected("Вода"));
            case PushEvent.Type.BLOCK -> e.setCancelled(ignoreSetting.isSelected("Блоки"));
            case PushEvent.Type.FISHING_ROD -> e.setCancelled(ignoreSetting.isSelected("Удочки"));
        }
    }

    @EventHandler
    public void onPlayerCollision(PlayerCollisionEvent e) {
        Block block = e.getBlock();
        if (block.equals(Blocks.POWDER_SNOW)) e.setCancelled(ignoreSetting.isSelected("Рыхлый снег"));
        else if (block.equals(Blocks.SWEET_BERRY_BUSH)) e.setCancelled(ignoreSetting.isSelected("Ягоды"));
    }
}
