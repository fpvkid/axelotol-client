package axelotol.screens.hud;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.DrawContext;
import axelotol.modules.impl.render.Hud;
import axelotol.util.render.icon.Icon;
import axelotol.util.ui.Ui;
import axelotol.util.ui.UiTheme;

public final class SessionHud extends AbstractHudElement {
    private static final float WIDTH = 110f;
    private final SessionStats stats = new SessionStats();
    private String elapsed = "00:00:00", traveled = "0 m", speed = "0.0 b/s";
    private long refreshedAt;

    public SessionHud() {
        super("Session", Anchor.BOTTOM_LEFT, 16, 18, (int) WIDTH, 43, true);
        startAnimation();
    }

    @Override
    public void tick() {
        if (mc.player == null || mc.world == null) {
            stats.clear();
            stopAnimation();
            return;
        }
        long now = System.nanoTime() / 1_000_000L;
        stats.update(mc.player.networkHandler, mc.world.getRegistryKey(), mc.player.getX(), mc.player.getZ(), now);
        if (now - refreshedAt >= 250L) {
            elapsed = stats.time(now);
            traveled = stats.distance >= 1000.0 ? String.format(Locale.ROOT, "%.2f km", stats.distance / 1000.0)
                    : Math.round(stats.distance) + " m";
            speed = String.format(Locale.ROOT, "%.1f b/s", stats.speed);
            refreshedAt = now;
        }
        startAnimation();
    }

    @Override
    public String getDisplayName() {
        return "Сессия";
    }

    @Override
    public List<HudSetting> getSettings() {
        Hud hud = Hud.getInstance();
        return hud == null ? List.of() : List.of(new HudSetting("График", hud.sessionGraph::isValue, hud.sessionGraph::setValue));
    }

    @Override
    public void drawDraggable(DrawContext context, int alpha) {
        Hud hud = Hud.getInstance();
        boolean graph = hud == null || hud.sessionGraph.isValue();
        float height = graph ? 43f : 29f;
        size(WIDTH, height);
        float left = getX(), top = getY();
        HudKit.plate(left, top, WIDTH, height, alpha);
        HudKit.head(left, top, WIDTH, Icon.TIMER, "Сессия", elapsed, alpha);
        Ui.divider(left + HudKit.PAD, top + HudKit.HEAD, WIDTH - HudKit.PAD * 2f, alpha);
        float content = left + HudKit.PAD;
        HudKit.row("Пройдено", content, top + 15f, 10f, HudKit.META, UiTheme.textFaint(alpha));
        HudKit.rightRow(traveled, left + WIDTH - HudKit.PAD, top + 15f, 10f, HudKit.TEXT, UiTheme.text(alpha));
        if (!graph) return;
        HudKit.row(speed, content, top + 29f, 10f, HudKit.LABEL, UiTheme.textDim(alpha));
        float chartX = content + 40f;
        float chartWidth = WIDTH - HudKit.PAD * 2f - 40f;
        float ceiling = 8f;
        for (float sample : stats.history) ceiling = Math.max(ceiling, sample);
        float step = chartWidth / stats.history.length;
        for (int index = 0; index < stats.history.length; index++) {
            float barHeight = Math.max(0.5f, stats.sample(index) / ceiling * 10f);
            Ui.fill(chartX + index * step, top + 39f - barHeight, Math.max(0.7f, step - 0.8f), barHeight,
                    0.3f, UiTheme.textFaint(HudKit.fade(alpha, 0.65f)));
        }
    }
}
