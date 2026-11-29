package axelotol.util.client;

import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;

public final class ScreenUtil {

    private ScreenUtil() {}

    public static boolean isVanillaMenu(Screen screen) {
        if (screen == null || screen instanceof ChatScreen) return false;
        if (screen instanceof HandledScreen) return true;
        String cn = screen.getClass().getName();
        if (cn.startsWith("net.minecraft.client.gui.screen.ingame.")) return true;
        if (cn.startsWith("net.minecraft.client.gui.screen.option.")) return true;
        if (cn.contains("OptionsScreen") || cn.contains("GameOptions")) return true;
        return cn.contains("GameMenuScreen");
    }
}
