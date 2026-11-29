package axelotol.util.media;

import net.minecraft.client.MinecraftClient;
import axelotol.modules.impl.misc.Selfmedia;
import axelotol.screens.clickgui.ClickGui;

public final class SelfmediaCursor {
    private static final CursorVisibility VISIBILITY = new CursorVisibility();
    private static boolean privateCursor;

    private SelfmediaCursor() {}

    public static void update(MinecraftClient client) {
        if (!Selfmedia.enabled() || !SelfmediaRenderer.isRunning()) {
            restore();
            return;
        }
        var screen = client.currentScreen;
        boolean privateGui = ClickGui.INSTANCE.isOverlayOpen()
                || (screen != null && screen.getClass().getName().startsWith("axelotol.screens."));
        privateCursor = VISIBILITY.update(client.getWindow().getHandle(), privateGui && !client.mouse.isCursorLocked());
    }

    public static boolean isPrivateCursor() { return privateCursor; }

    public static void restore() {
        VISIBILITY.restore();
        privateCursor = false;
    }
}
