package axelotol.util.panic;

import axelotol.AxelotolClient;
import axelotol.screens.clickgui.ClickGui;
import axelotol.screens.hud.HudElement;
import axelotol.screens.hud.HudManager;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

public class SelfDestructGuard {

    private static volatile boolean selfDestructActive = false;
    public static volatile net.minecraft.client.util.Icons originalIcons = net.minecraft.client.util.Icons.RELEASE;

    public static void activate() {
        selfDestructActive = true;
    }

    public static void deactivate() {
        selfDestructActive = false;
    }

    public static boolean isActive() {
        return selfDestructActive;
    }

    public static boolean shouldSuppressHud() {
        return selfDestructActive || axelotol.util.media.CaptureContext.isCleanPass();
    }

    public static boolean shouldSuppressClickGui() {
        return selfDestructActive || axelotol.util.media.CaptureContext.isCleanPass();
    }

    public static boolean shouldSuppressChat() {
        return selfDestructActive || axelotol.util.media.CaptureContext.isCleanPass();
    }

    public static void clearGuiTraces() {
        try {
            if (ClickGui.INSTANCE != null) {
                ClickGui.INSTANCE.close();

                Field overlayField = ClickGui.class.getDeclaredField("overlayOpen");
                overlayField.setAccessible(true);
                overlayField.set(ClickGui.INSTANCE, false);

                Field closingField = ClickGui.class.getDeclaredField("closing");
                closingField.setAccessible(true);
                closingField.set(ClickGui.INSTANCE, true);

                Field finalizedField = ClickGui.class.getDeclaredField("finalized");
                finalizedField.setAccessible(true);
                finalizedField.set(ClickGui.INSTANCE, true);
            }
        } catch (Exception ignored) {}
    }

    public static void clearHudTraces() {
        try {
            var core = AxelotolClient.getInstance().getCore();
            if (core == null) return;

            HudManager hudManager = core.getHudManager();
            if (hudManager == null) return;

            Field elementsField = HudManager.class.getDeclaredField("elements");
            elementsField.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<HudElement> elements = (List<HudElement>) elementsField.get(hudManager);

            if (elements != null) {
                for (HudElement element : new ArrayList<>(elements)) {
                    try {
                        if (element instanceof axelotol.screens.hud.AbstractHudElement abs) {
                            abs.stopAnimation();
                        }
                    } catch (Exception ignored) {}
                }
            }

            Field cacheField = HudManager.class.getDeclaredField("enabledElementsCache");
            cacheField.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<HudElement> cache = (List<HudElement>) cacheField.get(hudManager);
            if (cache != null) {
                cache.clear();
            }
        } catch (Exception ignored) {}
    }

}
