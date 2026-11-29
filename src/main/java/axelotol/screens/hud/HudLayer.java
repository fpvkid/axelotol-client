package axelotol.screens.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import axelotol.events.api.EventManager;
import axelotol.events.impl.DrawEvent;
import axelotol.modules.impl.render.Hud;
import axelotol.util.IMinecraft;
import axelotol.util.perf.Lag;
import axelotol.util.render.Render2D;

public final class HudLayer implements IMinecraft {

    private static final java.util.Map<Class<?>, Boolean> LOADING = new java.util.IdentityHashMap<>();
    private static final int OVERLAY = Lag.slot("Hud.overlay");

    private HudLayer() {}

    public static void renderOverlay(DrawContext context, float tickDelta, int mouseX, int mouseY, float delta, boolean chatScreen) {
        long span = Lag.tick();
        try {
            Hud hud = Hud.getInstance();
            boolean hudActive = hud != null && hud.isState() && !isVanillaHudHidden();

            boolean ownOverlay = !Render2D.isInOverlayMode();
            if (ownOverlay) Render2D.beginOverlay();

            context.createNewRootLayer();
            context.getMatrices().pushMatrix();
            EventManager.callEvent(new DrawEvent(context, drawEngine, tickDelta));
            context.getMatrices().popMatrix();

            if (hudActive) {
                float scale = Render2D.getScaleMultiplier();
                context.getMatrices().pushMatrix();
                context.getMatrices().scale(scale, scale);
                Drag.renderElements(context, mouseX, mouseY, delta, chatScreen);
                context.getMatrices().popMatrix();
            }
            Render2D.flushBatches();
            if (ownOverlay) Render2D.endOverlay();
        } finally {
            Lag.add(OVERLAY, span);
        }
    }

    public static void renderOverlay(DrawContext context, RenderTickCounter tickCounter, int mouseX, int mouseY, float delta, boolean chatScreen) {
        renderOverlay(context, tickCounter.getTickProgress(false), mouseX, mouseY, delta, chatScreen);
    }

    public static void renderBehindScreen(DrawContext context, float tickDelta, int mouseX, int mouseY, float delta) {
        Hud hud = Hud.getInstance();
        boolean hudActive = hud != null && hud.isState() && !isVanillaHudHidden();

        boolean ownOverlay = !Render2D.isInOverlayMode();
        if (ownOverlay) Render2D.beginOverlay();
        try {
            context.getMatrices().pushMatrix();
            EventManager.callEvent(new DrawEvent(context, drawEngine, tickDelta));
            context.getMatrices().popMatrix();
            if (hudActive) {
                int fx = (int) Math.round(Render2D.toFixedX(mouseX));
                int fy = (int) Math.round(Render2D.toFixedY(mouseY));
                float scale = Render2D.getScaleMultiplier();
                context.getMatrices().pushMatrix();
                context.getMatrices().scale(scale, scale);
                Drag.renderElements(context, fx, fy, delta, false);
                context.getMatrices().popMatrix();
            }
            Render2D.flushBatches();
        } finally {
            if (ownOverlay) Render2D.endOverlay();
        }
    }

    public static boolean isVanillaHudHidden() {
        return mc != null && mc.options != null && mc.options.hudHidden;
    }

    public static boolean shouldRender(MinecraftClient client) {
        if (client.options.hudHidden) return false;
        if (client.world == null || client.player == null) return false;
        if (client.getOverlay() != null) return false;
        return true;
    }

    public static boolean isLoadingScreen(net.minecraft.client.gui.screen.Screen screen) {
        if (screen == null) return false;
        Class<?> type = screen.getClass();
        Boolean hit = LOADING.get(type);
        if (hit != null) return hit;
        String className = type.getSimpleName().toLowerCase();
        boolean value = className.contains("loading")
                || className.contains("connecting")
                || className.contains("downloading")
                || className.contains("generating")
                || className.contains("terrain")
                || className.contains("progress")
                || className.contains("saving");
        LOADING.put(type, value);
        return value;
    }
}
