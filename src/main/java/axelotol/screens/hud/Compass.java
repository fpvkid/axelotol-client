package axelotol.screens.hud;

import net.minecraft.client.gui.DrawContext;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class Compass extends AbstractHudElement {
    private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    private static final float WIDTH = 96f;
    private static final float HEIGHT = 22f;

    public Compass() {
        super("Compass", Anchor.TOP, 0, 18, (int) WIDTH, (int) HEIGHT, true);
        startAnimation();
    }

    @Override
    public void tick() {
        updateVisibility(mc.player != null && mc.world != null);
    }

    @Override
    public String getDisplayName() {
        return "Компас";
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        draw(getX(), getY(), WIDTH, mc.player == null ? 0f : mc.player.getYaw(), alpha);
    }

    public static void draw(float left, float top, float width, float yaw, int alpha) {
        HudKit.plate(left, top, width, HEIGHT, alpha);
        float center = left + width * 0.5f;
        float bearing = heading(yaw);
        String value = Math.round(bearing) % 360 + "°";
        HudKit.centerRow(value, center - 12f, 24f, top + 1f, 9f, HudKit.LABEL, UiTheme.text(alpha));
        HudKit.clipStart(left + 4f, top + 10f, width - 8f, 11f);
        float span = (width - 8f) / 0.8f;
        int first = (int) Math.floor((bearing - span * 0.5f) / 15f) * 15;
        for (int angle = first; angle <= bearing + span * 0.5f; angle += 15) {
            float offset = (angle - bearing) * 0.8f;
            float tickX = center + offset;
            float edge = Math.clamp(((width - 8f) * 0.5f - Math.abs(offset)) / 8f, 0f, 1f);
            int tickAlpha = HudKit.fade(alpha, edge);
            int normalized = Math.floorMod(angle, 360);
            boolean cardinal = normalized % 90 == 0;
            if (normalized % 45 == 0) {
                HudKit.centerRow(POINTS[normalized / 45], tickX - 9f, 18f, top + 12f, 9f,
                        cardinal ? HudKit.META : HudKit.LABEL,
                        cardinal ? UiTheme.text(tickAlpha) : UiTheme.textFaint(tickAlpha));
            } else Ui.fill(tickX, top + 14f, 0.5f, 3f, 0f, UiTheme.textGhost(tickAlpha));
        }
        Ui.fill(center - 0.5f, top + 10f, 1f, 2f, 0f, UiTheme.textFaint(alpha));
        HudKit.clipEnd();
    }

    static float heading(float yaw) {
        float value = (yaw + 180f) % 360f;
        return value < 0f ? value + 360f : value;
    }
}
