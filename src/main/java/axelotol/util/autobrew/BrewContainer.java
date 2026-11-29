package axelotol.util.autobrew;

import net.minecraft.screen.BrewingStandScreenHandler;
import net.minecraft.screen.ScreenHandler;
import axelotol.util.IMinecraft;

public final class BrewContainer implements IMinecraft {

    private static final int PLAYER_PORTION = 36;

    private BrewContainer() {
    }

    public static ScreenHandler active() {
        if (mc.player == null) {
            return null;
        }
        ScreenHandler handler = mc.player.currentScreenHandler;
        return handler == mc.player.playerScreenHandler ? null : handler;
    }

    public static boolean isOpen() {
        return active() != null;
    }

    public static boolean isStand() {
        return active() instanceof BrewingStandScreenHandler;
    }

    public static ScreenHandler chestLike() {
        ScreenHandler handler = active();
        if (handler == null || handler instanceof BrewingStandScreenHandler) {
            return null;
        }
        return slotCount(handler) > 0 ? handler : null;
    }

    public static int slotCount(ScreenHandler handler) {
        if (handler == null) {
            return 0;
        }
        return Math.max(0, handler.slots.size() - PLAYER_PORTION);
    }
}
